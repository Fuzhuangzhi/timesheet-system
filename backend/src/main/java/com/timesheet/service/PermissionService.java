package com.timesheet.service;

import com.timesheet.common.ApiException;
import com.timesheet.common.Jsons;
import com.timesheet.domain.AppUser;
import com.timesheet.domain.Department;
import com.timesheet.domain.Project;
import com.timesheet.domain.Role;
import com.timesheet.domain.UserRole;
import com.timesheet.repo.AppUserRepository;
import com.timesheet.repo.DepartmentRepository;
import com.timesheet.repo.ProjectManagerRepository;
import com.timesheet.repo.ProjectMemberRepository;
import com.timesheet.repo.ProjectRepository;
import com.timesheet.repo.RoleRepository;
import com.timesheet.repo.UserRoleRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class PermissionService {
    public static final List<String> ALL_PERMISSIONS = List.of(
            "todo.view", "timesheet.fill", "timesheet.proxy", "timesheet.view",
            "approval.handle", "approval.batch", "stats.view", "report.view", "report.config",
            "dashboard.view", "dashboard.config", "user.manage", "department.manage",
            "project.view", "project.create", "project.update", "project.manage_members",
            "project.close", "project.reopen", "role.manage", "flow.manage", "notify.manage",
            "audit.view", "usage.view", "errorlog.view", "monitor.view", "storage.manage",
            "export", "import", "batch"
    );
    public static final List<String> ALL_MENUS = List.of(
            "todos", "timesheets", "my-timesheets", "approvals", "statistics", "reports", "dashboards",
            "users", "projects", "roles", "flows", "notifications", "audit-logs", "usage",
            "error-logs", "monitor", "storage"
    );

    private final UserRoleRepository userRoles;
    private final RoleRepository roles;
    private final DepartmentRepository departments;
    private final ProjectManagerRepository managers;
    private final ProjectMemberRepository members;
    private final ProjectRepository projects;
    private final AppUserRepository users;
    private final AuditService audit;

    public PermissionService(UserRoleRepository userRoles, RoleRepository roles, DepartmentRepository departments,
                             ProjectManagerRepository managers, ProjectMemberRepository members, ProjectRepository projects,
                             AppUserRepository users, AuditService audit) {
        this.userRoles = userRoles;
        this.roles = roles;
        this.departments = departments;
        this.managers = managers;
        this.members = members;
        this.projects = projects;
        this.users = users;
        this.audit = audit;
    }

    public List<Role> activeRoles(AppUser user) {
        List<Role> result = new ArrayList<>();
        for (UserRole link : userRoles.findAll()) {
            if (link.getUserId().equals(user.getId()) && link.getTenantId().equals(user.getTenantId())) {
                roles.findById(link.getRoleId()).ifPresent(role -> {
                    if ("active".equals(role.getStatus())) result.add(role);
                });
            }
        }
        return result;
    }

    public Set<String> permissions(AppUser user) {
        Set<String> set = new HashSet<>();
        for (Role role : activeRoles(user)) set.addAll(Jsons.strings(role.getPermissions()));
        return set;
    }

    public Set<String> menus(AppUser user) {
        Set<String> set = new HashSet<>();
        for (Role role : activeRoles(user)) set.addAll(Jsons.strings(role.getMenus()));
        return set;
    }

    public boolean can(AppUser user, String permission) {
        return permissions(user).contains(permission);
    }

    public void assertCan(AppUser user, String permission) {
        if (!can(user, permission)) {
            audit.record("access_denied", "permission", null, null, null, null, "failure", "无权限：" + permission, null);
            throw new ApiException("PERMISSION_DENIED", "没有权限执行该操作", 403);
        }
    }

    public boolean hasAll(AppUser user) {
        return activeRoles(user).stream().anyMatch(role -> "all".equals(role.getDataScope()));
    }

    public List<Long> departmentIds(AppUser user, Role role) {
        String scope = role.getDataScope();
        if ("department".equals(scope)) {
            return user.getDepartmentId() == null ? List.of() : List.of(user.getDepartmentId());
        }
        if ("department_and_children".equals(scope) && user.getDepartmentId() != null) {
            Department self = departments.findById(user.getDepartmentId()).orElse(null);
            if (self == null) return List.of();
            String prefix = self.getPath() == null ? "/" + self.getId() + "/" : self.getPath();
            return departments.findAll().stream()
                    .filter(d -> d.getTenantId().equals(user.getTenantId()))
                    .filter(d -> d.getId().equals(self.getId()) || (d.getPath() != null && d.getPath().startsWith(prefix)))
                    .map(Department::getId)
                    .toList();
        }
        if ("specified_departments".equals(scope)) return Jsons.longs(role.getDataScopeValues());
        return List.of();
    }

    public boolean canViewUser(AppUser actor, AppUser target) {
        if (target == null || !actor.getTenantId().equals(target.getTenantId())) return false;
        if (hasAll(actor) || actor.getId().equals(target.getId())) return true;
        for (Role role : activeRoles(actor)) {
            if (List.of("department", "department_and_children", "specified_departments").contains(role.getDataScope())) {
                if (target.getDepartmentId() != null && departmentIds(actor, role).contains(target.getDepartmentId())) return true;
            }
            if ("managed_projects".equals(role.getDataScope()) || "self".equals(role.getDataScope())) {
                boolean related = projects.findAll().stream()
                        .filter(project -> actor.getTenantId().equals(project.getTenantId()))
                        .filter(project -> isManager(actor.getId(), project.getId()) || ("self".equals(role.getDataScope()) && isMember(actor.getId(), project.getId())))
                        .anyMatch(project -> isManager(target.getId(), project.getId()) || isMember(target.getId(), project.getId()));
                if (related) return true;
            }
        }
        return false;
    }

    public boolean canViewTimesheet(AppUser actor, com.timesheet.domain.Timesheet sheet) {
        if (!actor.getTenantId().equals(sheet.getTenantId())) return false;
        if (hasAll(actor) || actor.getId().equals(sheet.getUserId())) return true;
        for (Role role : activeRoles(actor)) {
            if ("managed_projects".equals(role.getDataScope()) && isManager(actor.getId(), sheet.getProjectId())) return true;
            if (List.of("department", "department_and_children", "specified_departments").contains(role.getDataScope())) {
                AppUser owner = users.findById(sheet.getUserId()).orElse(null);
                if (owner != null && owner.getDepartmentId() != null && departmentIds(actor, role).contains(owner.getDepartmentId())) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean projectInScope(AppUser actor, Project project) {
        if (!actor.getTenantId().equals(project.getTenantId())) return false;
        if (hasAll(actor)) return true;
        for (Role role : activeRoles(actor)) {
            String scope = role.getDataScope();
            if ("self".equals(scope) && (isManager(actor.getId(), project.getId()) || isMember(actor.getId(), project.getId()))) return true;
            if ("managed_projects".equals(scope) && isManager(actor.getId(), project.getId())) return true;
            if (List.of("department", "department_and_children", "specified_departments").contains(scope)
                    && project.getDepartmentId() != null && departmentIds(actor, role).contains(project.getDepartmentId())) {
                return true;
            }
        }
        return false;
    }

    public boolean projectWouldStay(AppUser actor, Long departmentId, List<Long> managerIds) {
        if (hasAll(actor)) return true;
        for (Role role : activeRoles(actor)) {
            String scope = role.getDataScope();
            if (("self".equals(scope) || "managed_projects".equals(scope)) && managerIds.contains(actor.getId())) return true;
            if (List.of("department", "department_and_children", "specified_departments").contains(scope)
                    && departmentId != null && departmentIds(actor, role).contains(departmentId)) return true;
        }
        return false;
    }

    public boolean isManager(Long userId, Long projectId) {
        return managers.findAll().stream().anyMatch(m -> m.getUserId().equals(userId) && m.getProjectId().equals(projectId));
    }

    public boolean isMember(Long userId, Long projectId) {
        return members.findAll().stream().anyMatch(m -> m.getUserId().equals(userId) && m.getProjectId().equals(projectId));
    }

    public boolean adminCapable(AppUser user) {
        return can(user, "user.manage") && can(user, "role.manage");
    }

    public long adminCount(Long tenantId) {
        return users.findAll().stream()
                .filter(u -> tenantId.equals(u.getTenantId()) && "active".equals(u.getStatus()) && adminCapable(u))
                .count();
    }

    public void assertProject(AppUser actor, Project project) {
        if (!projectInScope(actor, project)) {
            audit.record("access_denied", "project", "project", project.getId(), null, null, "failure", "项目不在数据范围内", null);
            throw new ApiException("PROJECT_OUT_OF_SCOPE", "项目不在当前用户的数据范围内", 403);
        }
    }
}
