package com.timesheet.service;

import com.sun.management.OperatingSystemMXBean;
import com.timesheet.common.ApiException;
import com.timesheet.common.Jsons;
import com.timesheet.domain.AppUser;
import com.timesheet.domain.ApprovalFlow;
import com.timesheet.domain.ApprovalFlowVersion;
import com.timesheet.domain.ApprovalRecord;
import com.timesheet.domain.ApprovalTask;
import com.timesheet.domain.Attachment;
import com.timesheet.domain.AuditLog;
import com.timesheet.domain.Dashboard;
import com.timesheet.domain.Department;
import com.timesheet.domain.ErrorLog;
import com.timesheet.domain.InboxMessage;
import com.timesheet.domain.MonitorSample;
import com.timesheet.domain.NotificationChannel;
import com.timesheet.domain.NotificationDelivery;
import com.timesheet.domain.NotificationPreference;
import com.timesheet.domain.Project;
import com.timesheet.domain.ReportScheme;
import com.timesheet.domain.Role;
import com.timesheet.domain.StorageConfig;
import com.timesheet.domain.StorageType;
import com.timesheet.domain.SystemSetting;
import com.timesheet.domain.Tenant;
import com.timesheet.domain.Timesheet;
import com.timesheet.domain.TodoItem;
import com.timesheet.domain.UserRole;
import com.timesheet.web.RequestStats;
import com.timesheet.repo.AppUserRepository;
import com.timesheet.repo.ApprovalFlowRepository;
import com.timesheet.repo.ApprovalFlowVersionRepository;
import com.timesheet.repo.ApprovalRecordRepository;
import com.timesheet.repo.ApprovalTaskRepository;
import com.timesheet.repo.AttachmentRepository;
import com.timesheet.repo.AuditLogRepository;
import com.timesheet.repo.DashboardRepository;
import com.timesheet.repo.DepartmentRepository;
import com.timesheet.repo.ErrorLogRepository;
import com.timesheet.repo.InboxMessageRepository;
import com.timesheet.repo.MonitorSampleRepository;
import com.timesheet.repo.NotificationChannelRepository;
import com.timesheet.repo.NotificationDeliveryRepository;
import com.timesheet.repo.NotificationPreferenceRepository;
import com.timesheet.repo.ProjectRepository;
import com.timesheet.repo.ReportSchemeRepository;
import com.timesheet.repo.RoleRepository;
import com.timesheet.repo.StorageConfigRepository;
import com.timesheet.repo.StorageTypeRepository;
import com.timesheet.repo.SystemSettingRepository;
import com.timesheet.repo.TenantRepository;
import com.timesheet.repo.TimesheetRepository;
import com.timesheet.repo.TodoItemRepository;
import com.timesheet.repo.UserRoleRepository;
import jakarta.persistence.EntityManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class AdminService {
    private final TenantRepository tenants;
    private final AppUserRepository users;
    private final RoleRepository roles;
    private final UserRoleRepository userRoles;
    private final DepartmentRepository departments;
    private final ProjectRepository projects;
    private final TimesheetRepository timesheets;
    private final ApprovalFlowRepository flows;
    private final ApprovalFlowVersionRepository versions;
    private final ApprovalTaskRepository tasks;
    private final ApprovalRecordRepository records;
    private final TodoItemRepository todos;
    private final InboxMessageRepository messages;
    private final NotificationChannelRepository channels;
    private final NotificationPreferenceRepository preferences;
    private final NotificationDeliveryRepository deliveries;
    private final AuditLogRepository auditLogs;
    private final ErrorLogRepository errorLogs;
    private final MonitorSampleRepository samples;
    private final DashboardRepository dashboards;
    private final ReportSchemeRepository reports;
    private final StorageTypeRepository storageTypes;
    private final StorageConfigRepository storageConfigs;
    private final AttachmentRepository attachments;
    private final SystemSettingRepository settings;
    private final PermissionService permissions;
    private final WorkService work;
    private final WorkflowService workflow;
    private final AuditService audit;
    private final SeedService seed;
    private final PasswordEncoder encoder;
    private final EntityManager em;
    private final RequestStats requestStats;
    private final StorageService storage;
    private final ChannelDispatchService dispatcher;

    public AdminService(TenantRepository tenants, AppUserRepository users, RoleRepository roles, UserRoleRepository userRoles,
                        DepartmentRepository departments, ProjectRepository projects, TimesheetRepository timesheets,
                        ApprovalFlowRepository flows, ApprovalFlowVersionRepository versions, ApprovalTaskRepository tasks,
                        ApprovalRecordRepository records, TodoItemRepository todos, InboxMessageRepository messages,
                        NotificationChannelRepository channels, NotificationPreferenceRepository preferences,
                        NotificationDeliveryRepository deliveries, AuditLogRepository auditLogs, ErrorLogRepository errorLogs,
                        MonitorSampleRepository samples, DashboardRepository dashboards, ReportSchemeRepository reports,
                        StorageTypeRepository storageTypes, StorageConfigRepository storageConfigs, AttachmentRepository attachments,
                        SystemSettingRepository settings, PermissionService permissions, WorkService work, WorkflowService workflow,
                        AuditService audit, SeedService seed, PasswordEncoder encoder, EntityManager em, RequestStats requestStats,
                        StorageService storage, ChannelDispatchService dispatcher) {
        this.tenants = tenants;
        this.users = users;
        this.roles = roles;
        this.userRoles = userRoles;
        this.departments = departments;
        this.projects = projects;
        this.timesheets = timesheets;
        this.flows = flows;
        this.versions = versions;
        this.tasks = tasks;
        this.records = records;
        this.todos = todos;
        this.messages = messages;
        this.channels = channels;
        this.preferences = preferences;
        this.deliveries = deliveries;
        this.auditLogs = auditLogs;
        this.errorLogs = errorLogs;
        this.samples = samples;
        this.dashboards = dashboards;
        this.reports = reports;
        this.storageTypes = storageTypes;
        this.storageConfigs = storageConfigs;
        this.attachments = attachments;
        this.settings = settings;
        this.permissions = permissions;
        this.work = work;
        this.workflow = workflow;
        this.audit = audit;
        this.seed = seed;
        this.encoder = encoder;
        this.em = em;
        this.requestStats = requestStats;
        this.storage = storage;
        this.dispatcher = dispatcher;
    }

    public List<Map<String, Object>> tenants() {
        return tenants.findAll().stream().map(this::tenantView).toList();
    }

    @Transactional
    public Map<String, Object> createTenant(Map<String, Object> body) {
        String code = str(body.get("code"));
        String name = str(body.get("name"));
        if (code.isBlank() || name.isBlank()) throw new ApiException("VALIDATION_FAILED", "租户标识和名称必填", 422);
        boolean exists = tenants.findAll().stream().anyMatch(t -> code.equals(t.getCode()));
        if (exists) throw new ApiException("TENANT_CODE_EXISTS", "租户标识已存在", 409);
        Tenant tenant = seed.seedTenant(code, name, false);
        String adminLogin = str(body.getOrDefault("admin_login", "admin"));
        String adminPassword = str(body.getOrDefault("admin_password", "Admin@123"));
        users.findAll().stream()
                .filter(u -> tenant.getId().equals(u.getTenantId()) && "admin".equals(u.getLoginName()))
                .findFirst()
                .ifPresent(admin -> {
                    admin.setLoginName(adminLogin);
                    admin.setPassword(encoder.encode(adminPassword));
                    admin.setMustChangePassword(true);
                    users.save(admin);
                });
        return tenantView(tenant);
    }

    @Transactional
    public Map<String, Object> updateTenant(Long id, Map<String, Object> body) {
        Tenant tenant = tenants.findById(id).orElseThrow(() -> new ApiException("NOT_FOUND", "租户不存在", 404));
        if (body.get("name") != null) tenant.setName(str(body.get("name")));
        tenants.save(tenant);
        return tenantView(tenant);
    }

    @Transactional
    public Map<String, Object> setTenantStatus(Long id, String status) {
        Tenant tenant = tenants.findById(id).orElseThrow(() -> new ApiException("NOT_FOUND", "租户不存在", 404));
        tenant.setStatus(status);
        tenants.save(tenant);
        return tenantView(tenant);
    }

    public List<Map<String, Object>> users(AppUser actor) {
        permissions.assertCan(actor, "user.manage");
        return users.findAll().stream()
                .filter(u -> actor.getTenantId().equals(u.getTenantId()))
                .map(this::userView)
                .toList();
    }

    @Transactional
    public Map<String, Object> saveUser(AppUser actor, Long id, Map<String, Object> body) {
        permissions.assertCan(actor, "user.manage");
        String login = str(body.get("login_name"));
        if (id == null && login.isBlank()) throw new ApiException("VALIDATION_FAILED", "登录账号必填", 422);
        if (id == null) {
            boolean exists = users.findAll().stream().anyMatch(u -> actor.getTenantId().equals(u.getTenantId()) && login.equals(u.getLoginName()));
            if (exists) throw new ApiException("LOGIN_NAME_EXISTS", "登录账号已存在", 409);
        }
        AppUser user = id == null ? new AppUser() : requireUser(actor, id);
        if (id == null) {
            user.setTenantId(actor.getTenantId());
            user.setLoginName(login);
            user.setPassword(encoder.encode(str(body.getOrDefault("password", "User@1234"))));
            user.setMustChangePassword(true);
            user.setLocked(false);
            user.setFailedLoginCount(0);
            user.setSessionVersion(1);
            user.setStatus("active");
            user.setCreatedBy(actor.getId());
        }
        if (body.get("name") != null) user.setName(str(body.get("name")));
        if (body.get("nickname") != null) user.setNickname(str(body.get("nickname")));
        if (body.get("employee_no") != null) user.setEmployeeNo(str(body.get("employee_no")));
        if (body.get("department_id") != null) user.setDepartmentId(lng(body.get("department_id")));
        if (body.get("phone") != null) user.setPhone(blankToNull(str(body.get("phone"))));
        if (body.get("email") != null) user.setEmail(blankToNull(str(body.get("email"))));
        if (body.get("wechat_openid") != null) user.setWechatOpenid(blankToNull(str(body.get("wechat_openid"))));
        if (body.get("wecom_userid") != null) user.setWecomUserid(blankToNull(str(body.get("wecom_userid"))));
        user.setUpdatedBy(actor.getId());
        users.save(user);
        if (body.get("role_ids") instanceof List<?> roleIds) replaceRoles(actor.getTenantId(), user.getId(), roleIds);
        audit.ok(id == null ? "create" : "update", "user", "user", user.getId());
        return userView(user);
    }

    @Transactional
    public Map<String, Object> setUserStatus(AppUser actor, Long id, String status) {
        permissions.assertCan(actor, "user.manage");
        AppUser user = requireUser(actor, id);
        if ("disabled".equals(status) && permissions.adminCapable(user) && permissions.adminCount(actor.getTenantId()) <= 1) {
            throw new ApiException("LAST_ADMIN_PROTECTED", "不能停用最后一个管理员", 409);
        }
        user.setStatus(status);
        user.setUpdatedBy(actor.getId());
        users.save(user);
        audit.ok(status, "user", "user", user.getId());
        return userView(user);
    }

    @Transactional
    public void resetPassword(AppUser actor, Long id, String password) {
        permissions.assertCan(actor, "user.manage");
        AppUser user = requireUser(actor, id);
        user.setPassword(encoder.encode(password == null || password.isBlank() ? "User@1234" : password));
        user.setMustChangePassword(true);
        user.setSessionVersion((user.getSessionVersion() == null ? 1 : user.getSessionVersion()) + 1);
        users.save(user);
        audit.ok("reset_password", "user", "user", user.getId());
    }

    @Transactional
    public void unlock(AppUser actor, Long id) {
        permissions.assertCan(actor, "user.manage");
        AppUser user = requireUser(actor, id);
        user.setLocked(false);
        user.setFailedLoginCount(0);
        users.save(user);
        audit.ok("unlock", "user", "user", user.getId());
    }

    public List<Map<String, Object>> departments(AppUser actor) {
        return departments.findAll().stream()
                .filter(d -> actor.getTenantId().equals(d.getTenantId()))
                .map(d -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", d.getId());
                    map.put("name", d.getName());
                    map.put("parent_id", d.getParentId());
                    map.put("path", d.getPath());
                    map.put("leader_id", d.getLeaderId());
                    work.auditFields(map, d.getCreatedBy(), d.getUpdatedBy(), d.getCreatedAt(), d.getUpdatedAt());
                    return map;
                }).toList();
    }

    @Transactional
    public Map<String, Object> saveDepartment(AppUser actor, Long id, Map<String, Object> body) {
        permissions.assertCan(actor, "department.manage");
        Department dept = id == null ? new Department() : departments.findById(id)
                .filter(d -> actor.getTenantId().equals(d.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "部门不存在", 404));
        if (id == null) {
            dept.setTenantId(actor.getTenantId());
            dept.setCreatedBy(actor.getId());
        }
        dept.setName(str(body.get("name")));
        dept.setParentId(lng(body.get("parent_id")));
        dept.setLeaderId(lng(body.get("leader_id")));
        dept.setUpdatedBy(actor.getId());
        departments.save(dept);
        Department parent = dept.getParentId() == null ? null : departments.findById(dept.getParentId()).orElse(null);
        dept.setPath((parent == null ? "/" : parent.getPath()) + dept.getId() + "/");
        departments.save(dept);
        audit.ok(id == null ? "create" : "update", "department", "department", dept.getId());
        return Map.of("id", dept.getId(), "name", dept.getName());
    }

    public List<Map<String, Object>> roles(AppUser actor) {
        permissions.assertCan(actor, "role.manage");
        return roles.findAll().stream().filter(r -> actor.getTenantId().equals(r.getTenantId())).map(this::roleView).toList();
    }

    @Transactional
    public Map<String, Object> saveRole(AppUser actor, Long id, Map<String, Object> body) {
        permissions.assertCan(actor, "role.manage");
        Role role = id == null ? new Role() : roles.findById(id)
                .filter(r -> actor.getTenantId().equals(r.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "角色不存在", 404));
        if (id == null) {
            String code = str(body.get("code"));
            boolean exists = roles.findAll().stream().anyMatch(r -> actor.getTenantId().equals(r.getTenantId()) && code.equals(r.getCode()));
            if (exists) throw new ApiException("VALIDATION_FAILED", "角色编码已存在", 422);
            role.setTenantId(actor.getTenantId());
            role.setCode(code);
            role.setBuiltin(false);
            role.setStatus("active");
            role.setCreatedBy(actor.getId());
        }
        if (body.get("name") != null) role.setName(str(body.get("name")));
        if (body.get("data_scope") != null) role.setDataScope(str(body.get("data_scope")));
        if (body.get("data_scope_values") != null) role.setDataScopeValues(Jsons.write(body.get("data_scope_values")));
        if (body.get("permissions") != null) role.setPermissions(Jsons.write(body.get("permissions")));
        if (body.get("menus") != null) role.setMenus(Jsons.write(body.get("menus")));
        role.setUpdatedBy(actor.getId());
        roles.save(role);
        audit.ok(id == null ? "create" : "update", "role", "role", role.getId());
        return roleView(role);
    }

    @Transactional
    public void setRoleStatus(AppUser actor, Long id, String status) {
        permissions.assertCan(actor, "role.manage");
        Role role = roles.findById(id).filter(r -> actor.getTenantId().equals(r.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "角色不存在", 404));
        role.setStatus(status);
        roles.save(role);
    }

    @Transactional
    public void deleteRole(AppUser actor, Long id) {
        permissions.assertCan(actor, "role.manage");
        Role role = roles.findById(id).filter(r -> actor.getTenantId().equals(r.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "角色不存在", 404));
        boolean used = userRoles.findAll().stream().anyMatch(link -> id.equals(link.getRoleId()));
        if (used) throw new ApiException("ROLE_IN_USE", "角色已被用户使用，不能删除", 409);
        roles.delete(role);
    }

    public List<Map<String, Object>> timesheets(AppUser actor, Map<String, String> query) {
        return timesheets.findAll().stream()
                .filter(s -> actor.getTenantId().equals(s.getTenantId()) && permissions.canViewTimesheet(actor, s))
                .filter(s -> match(query.get("status"), s.getStatus()))
                .filter(s -> query.get("user_id") == null || query.get("user_id").equals(String.valueOf(s.getUserId())))
                .filter(s -> query.get("project_id") == null || query.get("project_id").equals(String.valueOf(s.getProjectId())))
                .filter(s -> inDate(s.getWorkDate(), query.get("start_date"), query.get("end_date")))
                .map(work::timesheetView)
                .toList();
    }

    public Map<String, Object> timesheetDetail(AppUser actor, Long id) {
        Timesheet sheet = work.requireTimesheet(actor, id);
        Map<String, Object> map = work.timesheetView(sheet);
        map.put("records", records.findAll().stream()
                .filter(r -> id.equals(r.getTimesheetId()))
                .map(r -> Map.of("action", r.getAction(), "comment", r.getComment() == null ? "" : r.getComment(),
                        "operator_id", r.getOperatorId() == null ? 0 : r.getOperatorId(), "created_at", String.valueOf(r.getCreatedAt())))
                .toList());
        map.put("attachments", attachments.findAll().stream()
                .filter(a -> id.equals(a.getTimesheetId()))
                .map(a -> Map.of("id", a.getId(), "file_name", a.getFileName(), "size_bytes", a.getSizeBytes()))
                .toList());
        return map;
    }

    @Transactional
    public void deleteTimesheet(AppUser actor, Long id) {
        Timesheet sheet = work.requireTimesheet(actor, id);
        if (!"draft".equals(sheet.getStatus())) throw new ApiException("INVALID_STATE", "只能删除草稿", 409);
        timesheets.delete(sheet);
        audit.ok("delete", "timesheet", "timesheet", id);
    }

    public List<Map<String, Object>> pending(AppUser actor) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ApprovalTask task : tasks.findAll()) {
            if (!actor.getTenantId().equals(task.getTenantId()) || !"pending".equals(task.getStatus())) continue;
            if (task.getAssigneeId() != null && !actor.getId().equals(task.getAssigneeId())) continue;
            if (task.getAssigneeId() == null && !permissions.can(actor, "user.manage")) continue;
            Timesheet sheet = timesheets.findById(task.getTimesheetId()).orElse(null);
            if (sheet == null || !"pending".equals(sheet.getStatus())) continue;
            Map<String, Object> view = work.timesheetView(sheet);
            view.put("task_id", task.getId());
            view.put("due_at", task.getDueAt());
            view.put("is_overdue", Boolean.TRUE.equals(sheet.getOverdue()) || (task.getDueAt() != null && Instant.now().isAfter(task.getDueAt())));
            view.put("transferred", Boolean.TRUE.equals(task.getTransferred()));
            putWait(view, sheet.getSubmittedAt() == null ? task.getCreatedAt() : sheet.getSubmittedAt(), task.getDueAt());
            rows.add(view);
        }
        return rows;
    }

    public List<Map<String, Object>> flows(AppUser actor) {
        permissions.assertCan(actor, "flow.manage");
        return flows.findAll().stream().filter(f -> actor.getTenantId().equals(f.getTenantId())).map(this::flowView).toList();
    }

    @Transactional
    public Map<String, Object> saveFlow(AppUser actor, Long id, Map<String, Object> body) {
        permissions.assertCan(actor, "flow.manage");
        ApprovalFlow flow = id == null ? new ApprovalFlow() : flows.findById(id)
                .filter(f -> actor.getTenantId().equals(f.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "审批流程不存在", 404));
        if (id == null) {
            flow.setTenantId(actor.getTenantId());
            flow.setStatus(str(body.getOrDefault("status", "disabled")));
            flow.setCurrentVersion(1);
            flow.setCreatedBy(actor.getId());
        }
        if (body.get("name") != null) flow.setName(str(body.get("name")));
        if (body.get("scope_type") != null) flow.setScopeType(str(body.get("scope_type")));
        if (body.get("scope_ids") != null) flow.setScopeIds(Jsons.write(body.get("scope_ids")));
        if (body.get("priority") != null) flow.setPriority(Integer.valueOf(body.get("priority").toString()));
        flow.setUpdatedBy(actor.getId());
        flows.save(flow);
        if (body.get("definition") != null) {
            String definition = body.get("definition") instanceof String text ? text : Jsons.write(body.get("definition"));
            List<String> errors = workflow.validateDiagram(definition);
            if (!errors.isEmpty()) throw new ApiException("VALIDATION_FAILED", String.join("；", errors), 422);
            int versionNo = id == null ? 1 : (flow.getCurrentVersion() == null ? 1 : flow.getCurrentVersion() + 1);
            flow.setCurrentVersion(versionNo);
            flows.save(flow);
            ApprovalFlowVersion version = new ApprovalFlowVersion();
            version.setTenantId(actor.getTenantId());
            version.setFlowId(flow.getId());
            version.setVersion(versionNo);
            version.setDefinition(definition);
            versions.save(version);
        } else if (id == null) {
            throw new ApiException("VALIDATION_FAILED", "请提供流程图", 422);
        }
        audit.ok(id == null ? "create" : "update", "flow", "approval_flow", flow.getId());
        return flowView(flow);
    }

    @Transactional
    public void setFlowStatus(AppUser actor, Long id, String status) {
        permissions.assertCan(actor, "flow.manage");
        ApprovalFlow flow = flows.findById(id).filter(f -> actor.getTenantId().equals(f.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "审批流程不存在", 404));
        flow.setStatus(status);
        flows.save(flow);
    }

    public Map<String, Object> diagram(AppUser actor, Long id) {
        permissions.assertCan(actor, "flow.manage");
        ApprovalFlow flow = flows.findById(id).filter(f -> actor.getTenantId().equals(f.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "审批流程不存在", 404));
        ApprovalFlowVersion version = versions.findAll().stream()
                .filter(v -> flow.getId().equals(v.getFlowId()) && flow.getCurrentVersion().equals(v.getVersion()))
                .findFirst().orElseThrow(() -> new ApiException("NOT_FOUND", "流程版本不存在", 404));
        return Map.of("flow_id", flow.getId(), "version", version.getVersion(), "definition", Jsons.map(version.getDefinition()));
    }

    public List<Map<String, Object>> todos(AppUser actor, String type) {
        return todos.findAll().stream()
                .filter(t -> actor.getId().equals(t.getAssigneeId()) && "open".equals(t.getStatus()))
                .filter(t -> type == null || type.isBlank() || type.equals(t.getType()))
                .map(t -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", t.getId());
                    map.put("type", t.getType());
                    map.put("target_id", t.getTargetId());
                    map.put("is_overdue", Boolean.TRUE.equals(t.getOverdue()));
                    map.put("created_at", t.getCreatedAt());
                    Instant start = t.getCreatedAt();
                    Instant due = null;
                    Timesheet sheet = timesheets.findById(t.getTargetId()).orElse(null);
                    if (sheet != null) {
                        map.put("timesheet", work.timesheetView(sheet));
                        if (sheet.getSubmittedAt() != null) start = sheet.getSubmittedAt();
                    }
                    for (ApprovalTask task : tasks.findAll()) {
                        if (t.getTargetId() != null && t.getTargetId().equals(task.getTimesheetId()) && "pending".equals(task.getStatus())) {
                            due = task.getDueAt();
                            break;
                        }
                    }
                    putWait(map, start, due);
                    return map;
                }).toList();
    }

    public Map<String, Object> todoCount(AppUser actor) {
        Map<String, Object> counts = new LinkedHashMap<>();
        for (TodoItem todo : todos.findAll()) {
            if (!actor.getId().equals(todo.getAssigneeId()) || !"open".equals(todo.getStatus())) continue;
            counts.put(todo.getType(), ((Number) counts.getOrDefault(todo.getType(), 0)).intValue() + 1);
        }
        return counts;
    }

    public List<Map<String, Object>> statistics(AppUser actor, String group, boolean includePending, String start, String end) {
        return statistics(actor, group, includePending ? "pending" : "approved", start, end, null);
    }

    public List<Map<String, Object>> statistics(AppUser actor, String group, String metricScope, String start, String end, Map<String, Object> filters) {
        permissions.assertCan(actor, "stats.view");
        boolean includePending = "pending".equals(metricScope) || "all".equals(metricScope);
        boolean includeAll = "all".equals(metricScope);
        Map<String, BigDecimal> sums = new LinkedHashMap<>();
        Map<String, String> labels = new LinkedHashMap<>();
        for (Timesheet sheet : timesheets.findAll()) {
            if (!actor.getTenantId().equals(sheet.getTenantId()) || !permissions.canViewTimesheet(actor, sheet)) continue;
            if (!includeAll && !"approved".equals(sheet.getStatus()) && !(includePending && "pending".equals(sheet.getStatus()))) continue;
            if (!inDate(sheet.getWorkDate(), start, end)) continue;
            if (!matchFilter(sheet, filters)) continue;
            String key;
            String label;
            if ("project".equals(group)) {
                key = String.valueOf(sheet.getProjectId());
                label = projects.findById(sheet.getProjectId()).map(Project::getName).orElse(key);
            } else if ("department".equals(group)) {
                AppUser owner = users.findById(sheet.getUserId()).orElse(null);
                key = owner == null || owner.getDepartmentId() == null ? "0" : String.valueOf(owner.getDepartmentId());
                label = owner == null || owner.getDepartmentId() == null ? "未分配"
                        : departments.findById(owner.getDepartmentId()).map(Department::getName).orElse(key);
            } else if ("date".equals(group)) {
                key = String.valueOf(sheet.getWorkDate());
                label = key;
            } else {
                key = String.valueOf(sheet.getUserId());
                label = users.findById(sheet.getUserId()).map(u -> u.getName() + " / " + u.getLoginName()).orElse(key);
            }
            sums.put(key, sums.getOrDefault(key, BigDecimal.ZERO).add(sheet.getHours()));
            labels.put(key, label);
        }
        Map<String, BigDecimal> approved = new LinkedHashMap<>();
        Map<String, BigDecimal> pending = new LinkedHashMap<>();
        for (Timesheet sheet : timesheets.findAll()) {
            if (!actor.getTenantId().equals(sheet.getTenantId()) || !permissions.canViewTimesheet(actor, sheet)) continue;
            if (!inDate(sheet.getWorkDate(), start, end)) continue;
            if (!matchFilter(sheet, filters)) continue;
            String key = statKey(group, sheet);
            if ("approved".equals(sheet.getStatus())) approved.put(key, approved.getOrDefault(key, BigDecimal.ZERO).add(sheet.getHours()));
            if ("pending".equals(sheet.getStatus())) pending.put(key, pending.getOrDefault(key, BigDecimal.ZERO).add(sheet.getHours()));
            labels.putIfAbsent(key, statLabel(group, sheet));
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        labels.forEach((key, label) -> {
            BigDecimal approvedHours = approved.getOrDefault(key, BigDecimal.ZERO);
            BigDecimal pendingHours = pending.getOrDefault(key, BigDecimal.ZERO);
            BigDecimal counted = includeAll ? sums.getOrDefault(key, BigDecimal.ZERO) : includePending ? approvedHours.add(pendingHours) : approvedHours;
            if (counted.compareTo(BigDecimal.ZERO) == 0 && pendingHours.compareTo(BigDecimal.ZERO) == 0) return;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("key", key);
            row.put("label", label);
            row.put("approved_hours", approvedHours);
            row.put("pending_hours", pendingHours);
            row.put("hours", counted);
            rows.add(row);
        });
        return rows;
    }

    private boolean matchFilter(Timesheet sheet, Map<String, Object> filters) {
        if (filters == null || filters.isEmpty()) return true;
        if (filters.get("user_id") != null && !String.valueOf(filters.get("user_id")).equals(String.valueOf(sheet.getUserId()))) return false;
        if (filters.get("project_id") != null && !String.valueOf(filters.get("project_id")).equals(String.valueOf(sheet.getProjectId()))) return false;
        if (filters.get("department_id") != null) {
            AppUser owner = users.findById(sheet.getUserId()).orElse(null);
            if (owner == null || !String.valueOf(filters.get("department_id")).equals(String.valueOf(owner.getDepartmentId()))) return false;
        }
        if (filters.get("status") != null && !String.valueOf(filters.get("status")).equals(sheet.getStatus())) return false;
        return true;
    }

    private String statKey(String group, Timesheet sheet) {
        if ("project".equals(group)) return String.valueOf(sheet.getProjectId());
        if ("date".equals(group)) return String.valueOf(sheet.getWorkDate());
        if ("department".equals(group)) {
            AppUser owner = users.findById(sheet.getUserId()).orElse(null);
            return owner == null || owner.getDepartmentId() == null ? "0" : String.valueOf(owner.getDepartmentId());
        }
        return String.valueOf(sheet.getUserId());
    }

    private String statLabel(String group, Timesheet sheet) {
        if ("project".equals(group)) return projects.findById(sheet.getProjectId()).map(Project::getName).orElse(String.valueOf(sheet.getProjectId()));
        if ("date".equals(group)) return String.valueOf(sheet.getWorkDate());
        if ("department".equals(group)) {
            AppUser owner = users.findById(sheet.getUserId()).orElse(null);
            if (owner == null || owner.getDepartmentId() == null) return "未分配";
            return departments.findById(owner.getDepartmentId()).map(Department::getName).orElse("未分配");
        }
        return users.findById(sheet.getUserId()).map(u -> u.getName() + " / " + u.getLoginName()).orElse(String.valueOf(sheet.getUserId()));
    }

    public List<Map<String, Object>> directory(AppUser actor) {
        return users.findAll().stream()
                .filter(u -> actor.getTenantId().equals(u.getTenantId()) && "active".equals(u.getStatus()))
                .map(u -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", u.getId());
                    map.put("name", u.getName());
                    map.put("nickname", u.getNickname() == null ? u.getName() : u.getNickname());
                    map.put("login_name", u.getLoginName());
                    map.put("department_id", u.getDepartmentId());
                    map.put("display", (u.getNickname() == null ? u.getName() : u.getNickname()) + " / " + u.getLoginName());
                    return map;
                }).toList();
    }

    public List<Map<String, Object>> approvalHistory(AppUser actor) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ApprovalRecord record : records.findAll()) {
            if (!actor.getTenantId().equals(record.getTenantId()) || !actor.getId().equals(record.getOperatorId())) continue;
            if (!List.of("approve", "reject").contains(record.getAction())) continue;
            Timesheet sheet = timesheets.findById(record.getTimesheetId()).orElse(null);
            if (sheet == null) continue;
            Map<String, Object> view = work.timesheetView(sheet);
            view.put("action", record.getAction());
            view.put("comment", record.getComment());
            view.put("acted_at", record.getCreatedAt());
            rows.add(view);
        }
        return rows;
    }

    public List<Map<String, Object>> preferences(AppUser actor) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (NotificationChannel channel : channels.findAll()) {
            if (!actor.getTenantId().equals(channel.getTenantId())) continue;
            NotificationPreference pref = preferences.findAll().stream()
                    .filter(p -> actor.getId().equals(p.getUserId()) && channel.getChannel().equals(p.getChannel()))
                    .findFirst().orElse(null);
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("channel", channel.getChannel());
            map.put("admin_enabled", Boolean.TRUE.equals(channel.getEnabled()));
            map.put("enabled", "in_app".equals(channel.getChannel()) || (pref != null && Boolean.TRUE.equals(pref.getEnabled())));
            map.put("locked", "in_app".equals(channel.getChannel()) || !Boolean.TRUE.equals(channel.getEnabled()));
            rows.add(map);
        }
        return rows;
    }

    @Transactional
    public List<Map<String, Object>> savePreferences(AppUser actor, List<Map<String, Object>> body) {
        for (Map<String, Object> item : body) {
            String channel = str(item.get("channel"));
            if ("in_app".equals(channel)) continue;
            NotificationPreference pref = preferences.findAll().stream()
                    .filter(p -> actor.getId().equals(p.getUserId()) && channel.equals(p.getChannel()))
                    .findFirst().orElseGet(NotificationPreference::new);
            pref.setTenantId(actor.getTenantId());
            pref.setUserId(actor.getId());
            pref.setChannel(channel);
            pref.setEnabled(Boolean.TRUE.equals(item.get("enabled")) || "true".equals(String.valueOf(item.get("enabled"))));
            preferences.save(pref);
        }
        return preferences(actor);
    }

    public List<Map<String, Object>> flowVersions(AppUser actor, Long id) {
        permissions.assertCan(actor, "flow.manage");
        return versions.findAll().stream()
                .filter(v -> actor.getTenantId().equals(v.getTenantId()) && id.equals(v.getFlowId()))
                .map(v -> Map.<String, Object>of("version", v.getVersion(), "created_at", String.valueOf(v.getCreatedAt()), "definition", Jsons.map(v.getDefinition())))
                .toList();
    }

    public List<Map<String, Object>> auditLogs(AppUser actor) {
        permissions.assertCan(actor, "audit.view");
        return auditLogs.findAll().stream()
                .filter(log -> actor.getTenantId().equals(log.getTenantId()))
                .map(this::auditView)
                .toList();
    }

    public byte[] auditExport(AppUser actor) {
        permissions.assertCan(actor, "audit.view");
        StringBuilder csv = new StringBuilder("操作人,模块,动作,结果,时间\n");
        for (AuditLog log : auditLogs.findAll()) {
            if (!actor.getTenantId().equals(log.getTenantId())) continue;
            csv.append(n(log.getOperatorName())).append(',').append(n(log.getModule())).append(',')
                    .append(n(log.getAction())).append(',').append(n(log.getResult())).append(',')
                    .append(log.getCreatedAt()).append('\n');
        }
        audit.ok("export", "audit", "audit_log", null);
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    public Map<String, Object> usage(AppUser actor, String start, String end, String client) {
        permissions.assertCan(actor, "usage.view");
        long logins = 0;
        java.util.Set<Long> people = new java.util.HashSet<>();
        for (AuditLog log : auditLogs.findAll()) {
            if (!actor.getTenantId().equals(log.getTenantId()) || !"login".equals(log.getAction())) continue;
            if (client != null && !client.isBlank() && !client.equals(log.getClient())) continue;
            if (start != null && log.getCreatedAt() != null && log.getCreatedAt().isBefore(LocalDate.parse(start).atStartOfDay(java.time.ZoneId.of("Asia/Shanghai")).toInstant())) continue;
            if (end != null && log.getCreatedAt() != null && log.getCreatedAt().isAfter(LocalDate.parse(end).plusDays(1).atStartOfDay(java.time.ZoneId.of("Asia/Shanghai")).toInstant())) continue;
            logins++;
            if (log.getOperatorId() != null) people.add(log.getOperatorId());
        }
        long enabled = users.findAll().stream().filter(u -> actor.getTenantId().equals(u.getTenantId()) && "active".equals(u.getStatus())).count();
        Map<String, Long> byClient = new LinkedHashMap<>();
        Map<String, java.util.Set<Long>> daily = new LinkedHashMap<>();
        List<Map<String, Object>> recent = new ArrayList<>();
        for (AuditLog log : auditLogs.findAll()) {
            if (!actor.getTenantId().equals(log.getTenantId())) continue;
            if (!"login".equals(log.getAction()) && !"logout".equals(log.getAction())) continue;
            if ("login".equals(log.getAction()) && log.getCreatedAt() != null) {
                String day = log.getCreatedAt().atZone(java.time.ZoneId.of("Asia/Shanghai")).toLocalDate().toString();
                daily.computeIfAbsent(day, k -> new java.util.HashSet<>());
                if (log.getOperatorId() != null) daily.get(day).add(log.getOperatorId());
                byClient.put(log.getClient() == null ? "pc" : log.getClient(), byClient.getOrDefault(log.getClient() == null ? "pc" : log.getClient(), 0L) + 1);
            }
            if (recent.size() < 20) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("operator_name", log.getOperatorName());
                row.put("action", log.getAction());
                row.put("client", log.getClient());
                row.put("result", log.getResult());
                row.put("created_at", log.getCreatedAt());
                recent.add(row);
            }
        }
        List<Map<String, Object>> dailyRows = new ArrayList<>();
        daily.forEach((day, ids) -> dailyRows.add(Map.of("date", day, "user_count", ids.size())));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("login_count", logins);
        result.put("user_count", people.size());
        result.put("enabled_accounts", enabled);
        result.put("by_client", byClient);
        result.put("daily", dailyRows);
        result.put("recent", recent);
        return result;
    }

    public List<Map<String, Object>> errorLogs(AppUser actor) {
        permissions.assertCan(actor, "errorlog.view");
        return errorLogs.findAll().stream()
                .filter(log -> log.getTenantId() == null || actor.getTenantId().equals(log.getTenantId()))
                .map(this::errorLogView)
                .toList();
    }

    public Map<String, Object> errorLogSummary(AppUser actor) {
        permissions.assertCan(actor, "errorlog.view");
        List<ErrorLog> logs = errorLogs.findAll().stream()
                .filter(log -> log.getTenantId() == null || actor.getTenantId().equals(log.getTenantId()))
                .toList();
        long calls = requestStats.calls();
        long errors = logs.size();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("call_count", calls);
        map.put("error_count", errors);
        map.put("error_rate", calls == 0 ? 0 : Math.round(errors * 1000.0 / calls) / 10.0);
        map.put("last_error_at", logs.stream().map(ErrorLog::getCreatedAt).filter(v -> v != null).max(Instant::compareTo).orElse(null));
        return map;
    }

    public Map<String, Object> errorLog(AppUser actor, Long id) {
        permissions.assertCan(actor, "errorlog.view");
        ErrorLog log = errorLogs.findById(id).orElseThrow(() -> new ApiException("NOT_FOUND", "错误日志不存在", 404));
        if (log.getTenantId() != null && !actor.getTenantId().equals(log.getTenantId())) {
            throw new ApiException("NOT_FOUND", "错误日志不存在", 404);
        }
        Map<String, Object> map = errorLogView(log);
        map.put("params", maskParams(log.getParams()));
        map.put("stack", log.getStack());
        return map;
    }

    @Transactional
    public Map<String, Object> monitorCurrent(AppUser actor) {
        permissions.assertCan(actor, "monitor.view");
        MonitorSample sample = sample();
        samples.save(sample);
        return sampleView(sample);
    }

    public List<Map<String, Object>> monitorHistory(AppUser actor) {
        permissions.assertCan(actor, "monitor.view");
        Instant since = Instant.now().minus(Duration.ofHours(1));
        return samples.findAll().stream()
                .filter(sample -> sample.getSampledAt() == null || !sample.getSampledAt().isBefore(since))
                .map(this::sampleView)
                .toList();
    }

    public List<Map<String, Object>> notifications(AppUser actor) {
        return messages.findAll().stream()
                .filter(m -> actor.getId().equals(m.getUserId()))
                .map(m -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("id", m.getId());
                    map.put("title", m.getTitle());
                    map.put("content", m.getContent());
                    map.put("event", m.getEvent());
                    map.put("timesheet_id", m.getTimesheetId());
                    map.put("read_at", m.getReadAt());
                    map.put("created_at", m.getCreatedAt());
                    return map;
                }).toList();
    }

    @Transactional
    public void readNotification(AppUser actor, Long id) {
        InboxMessage message = messages.findById(id).filter(m -> actor.getId().equals(m.getUserId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "消息不存在", 404));
        message.setReadAt(Instant.now());
        messages.save(message);
    }

    public List<Map<String, Object>> channels(AppUser actor) {
        permissions.assertCan(actor, "notify.manage");
        return channels.findAll().stream().filter(c -> actor.getTenantId().equals(c.getTenantId())).map(c -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", c.getId());
            map.put("channel", c.getChannel());
            map.put("enabled", c.getEnabled());
            map.put("driver", c.getDriver());
            map.put("configured", c.getConfigEncrypted() != null && !c.getConfigEncrypted().isBlank());
            map.put("note", "local".equals(c.getDriver()) ? "本地模拟，未连接真实渠道"
                    : (c.getConfigEncrypted() == null || c.getConfigEncrypted().isBlank() ? "真实渠道未配置客户密钥" : "已配置真实渠道"));
            return map;
        }).toList();
    }

    @Transactional
    public void updateChannel(AppUser actor, Long id, Map<String, Object> body) {
        permissions.assertCan(actor, "notify.manage");
        NotificationChannel channel = channels.findById(id).filter(c -> actor.getTenantId().equals(c.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "通知渠道不存在", 404));
        if (body.get("enabled") != null) channel.setEnabled(Boolean.valueOf(body.get("enabled").toString()));
        if (body.get("driver") != null) channel.setDriver(str(body.get("driver")));
        if (body.get("config") != null) channel.setConfigEncrypted(Jsons.write(body.get("config")));
        channels.save(channel);
    }

    public List<Map<String, Object>> deliveries(AppUser actor) {
        permissions.assertCan(actor, "notify.manage");
        return deliveries.findAll().stream().filter(d -> actor.getTenantId().equals(d.getTenantId())).map(d -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", d.getId());
            map.put("channel", d.getChannel());
            map.put("event", d.getEvent());
            map.put("status", d.getStatus());
            map.put("error_message", d.getErrorMessage());
            map.put("retry_count", d.getRetryCount() == null ? 0 : d.getRetryCount());
            map.put("user_id", d.getUserId());
            users.findById(d.getUserId() == null ? -1L : d.getUserId()).ifPresent(user -> {
                map.put("user_name", user.getName());
                map.put("user_login", user.getLoginName());
            });
            map.put("notification_id", d.getNotificationId());
            if (d.getNotificationId() != null) {
                messages.findById(d.getNotificationId()).ifPresent(message -> {
                    map.put("title", message.getTitle());
                    map.put("timesheet_id", message.getTimesheetId());
                });
            }
            map.put("sent_at", d.getSentAt());
            map.put("created_at", d.getCreatedAt());
            return map;
        }).toList();
    }

    public Map<String, Object> deliverySummary(AppUser actor) {
        permissions.assertCan(actor, "notify.manage");
        LocalDate today = LocalDate.now();
        int sent = 0;
        int success = 0;
        int failed = 0;
        for (NotificationDelivery delivery : deliveries.findAll()) {
            if (!actor.getTenantId().equals(delivery.getTenantId())) continue;
            Instant when = delivery.getSentAt() == null ? delivery.getCreatedAt() : delivery.getSentAt();
            if (when == null || !today.equals(when.atZone(java.time.ZoneId.systemDefault()).toLocalDate())) continue;
            sent++;
            if ("failed".equals(delivery.getStatus())) failed++;
            else success++;
        }
        long enabledChannels = channels.findAll().stream()
                .filter(c -> actor.getTenantId().equals(c.getTenantId()) && Boolean.TRUE.equals(c.getEnabled()))
                .count();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("today_sent", sent);
        map.put("today_success", success);
        map.put("today_failed", failed);
        map.put("enabled_channels", enabledChannels);
        return map;
    }

    @Transactional
    public Map<String, Object> retryDeliveries(AppUser actor, List<Long> ids) {
        permissions.assertCan(actor, "notify.manage");
        int retried = 0;
        int skipped = 0;
        if (ids != null) {
            for (Long id : ids) {
                NotificationDelivery delivery = deliveries.findById(id).orElse(null);
                if (delivery == null || !actor.getTenantId().equals(delivery.getTenantId()) || !"failed".equals(delivery.getStatus())) {
                    skipped++;
                    continue;
                }
                retryDelivery(actor, id);
                retried++;
            }
        }
        return Map.of("retried", retried, "skipped", skipped);
    }

    @Transactional
    public Map<String, Object> retryDelivery(AppUser actor, Long id) {
        permissions.assertCan(actor, "notify.manage");
        NotificationDelivery delivery = deliveries.findById(id).filter(d -> actor.getTenantId().equals(d.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "发送记录不存在", 404));
        delivery.setRetryCount((delivery.getRetryCount() == null ? 0 : delivery.getRetryCount()) + 1);
        NotificationChannel channel = channels.findAll().stream()
                .filter(c -> actor.getTenantId().equals(c.getTenantId()) && delivery.getChannel().equals(c.getChannel()))
                .findFirst().orElse(null);
        AppUser target = users.findById(delivery.getUserId()).orElse(null);
        if (channel == null || target == null) {
            delivery.setStatus("failed");
            delivery.setErrorMessage("发送目标不存在");
        } else {
            ChannelDispatchService.Result result = dispatcher.send(channel, target, "通知重试", "请查看系统消息");
            delivery.setStatus(result.status());
            delivery.setErrorMessage(result.error());
        }
        delivery.setSentAt(Instant.now());
        deliveries.save(delivery);
        return Map.of("id", delivery.getId(), "status", delivery.getStatus(), "error_message", delivery.getErrorMessage());
    }

    public List<Map<String, Object>> dashboards(AppUser actor) {
        permissions.assertCan(actor, "dashboard.view");
        return dashboards.findAll().stream().filter(d -> actor.getTenantId().equals(d.getTenantId())).map(this::dashboardView).toList();
    }

    @Transactional
    public Map<String, Object> saveDashboard(AppUser actor, Long id, Map<String, Object> body) {
        permissions.assertCan(actor, id == null ? "dashboard.config" : "dashboard.config");
        Dashboard dashboard = id == null ? new Dashboard() : dashboards.findById(id)
                .filter(d -> actor.getTenantId().equals(d.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "大屏不存在", 404));
        if (id == null) {
            dashboard.setTenantId(actor.getTenantId());
            dashboard.setOwnerId(actor.getId());
            dashboard.setCreatedBy(actor.getId());
        }
        if (body.get("name") != null) dashboard.setName(str(body.get("name")));
        if (body.get("layout") != null) dashboard.setLayout(Jsons.write(body.get("layout")));
        if (body.get("widgets") != null) dashboard.setWidgets(Jsons.write(body.get("widgets")));
        if (body.get("refresh_seconds") != null) dashboard.setRefreshSeconds(Integer.valueOf(body.get("refresh_seconds").toString()));
        if (body.get("published") != null) dashboard.setPublished(Boolean.valueOf(body.get("published").toString()));
        dashboard.setUpdatedBy(actor.getId());
        dashboards.save(dashboard);
        return dashboardView(dashboard);
    }

    public Map<String, Object> dashboardData(AppUser actor, Long id) {
        permissions.assertCan(actor, "dashboard.view");
        Dashboard dashboard = dashboards.findById(id).filter(d -> actor.getTenantId().equals(d.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "大屏不存在", 404));
        Map<String, Object> data = dashboardView(dashboard);
        data.put("by_project", statistics(actor, "project", false, null, null));
        data.put("by_user", statistics(actor, "user", false, null, null));
        data.put("by_department", statistics(actor, "department", false, null, null));
        data.put("by_date", statistics(actor, "date", false, null, null));
        List<Map<String, Object>> overdue = timesheets.findAll().stream()
                .filter(sheet -> actor.getTenantId().equals(sheet.getTenantId()) && permissions.canViewTimesheet(actor, sheet))
                .filter(sheet -> Boolean.TRUE.equals(sheet.getOverdue()) && "pending".equals(sheet.getStatus()))
                .map(work::timesheetView)
                .toList();
        data.put("overdue", overdue);
        Map<String, Integer> status = new LinkedHashMap<>();
        timesheets.findAll().stream()
                .filter(sheet -> actor.getTenantId().equals(sheet.getTenantId()) && permissions.canViewTimesheet(actor, sheet))
                .forEach(sheet -> status.put(sheet.getStatus(), status.getOrDefault(sheet.getStatus(), 0) + 1));
        data.put("status_counts", status);
        data.put("unreported", unreportedUsers(actor, LocalDate.now()));
        java.math.BigDecimal approved = java.math.BigDecimal.ZERO;
        java.math.BigDecimal pending = java.math.BigDecimal.ZERO;
        int approvedCount = 0;
        int pendingCount = 0;
        for (Timesheet sheet : timesheets.findAll()) {
            if (!actor.getTenantId().equals(sheet.getTenantId()) || !permissions.canViewTimesheet(actor, sheet)) continue;
            if ("approved".equals(sheet.getStatus())) {
                approved = approved.add(sheet.getHours());
                approvedCount++;
            } else if ("pending".equals(sheet.getStatus())) {
                pending = pending.add(sheet.getHours());
                pendingCount++;
            }
        }
        data.put("totals", Map.of(
                "approved_hours", approved,
                "pending_hours", pending,
                "approved_count", approvedCount,
                "pending_count", pendingCount
        ));
        return data;
    }

    private List<Map<String, Object>> unreportedUsers(AppUser actor, LocalDate day) {
        Set<Long> reported = new HashSet<>();
        timesheets.findAll().stream()
                .filter(sheet -> actor.getTenantId().equals(sheet.getTenantId()) && day.equals(sheet.getWorkDate()))
                .filter(sheet -> !"draft".equals(sheet.getStatus()))
                .forEach(sheet -> reported.add(sheet.getUserId()));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (AppUser user : users.findAll()) {
            if (!actor.getTenantId().equals(user.getTenantId()) || !"active".equals(user.getStatus())) continue;
            if (!permissions.canViewUser(actor, user) || reported.contains(user.getId())) continue;
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", user.getId());
            map.put("key", String.valueOf(user.getId()));
            map.put("label", user.getName() + " / " + user.getLoginName());
            map.put("user_name", user.getName());
            map.put("login_name", user.getLoginName());
            map.put("department_id", user.getDepartmentId());
            map.put("status", "未申报");
            map.put("hours", 0);
            rows.add(map);
        }
        return rows;
    }

    @Transactional
    public void deleteDashboard(AppUser actor, Long id) {
        permissions.assertCan(actor, "dashboard.config");
        Dashboard dashboard = dashboards.findById(id).filter(d -> actor.getTenantId().equals(d.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "大屏不存在", 404));
        dashboards.delete(dashboard);
    }

    public List<Map<String, Object>> reports(AppUser actor) {
        permissions.assertCan(actor, "report.view");
        return reports.findAll().stream().filter(r -> actor.getTenantId().equals(r.getTenantId())).map(this::reportView).toList();
    }

    @Transactional
    public Map<String, Object> saveReport(AppUser actor, Long id, Map<String, Object> body) {
        permissions.assertCan(actor, "report.config");
        ReportScheme report = id == null ? new ReportScheme() : reports.findById(id)
                .filter(r -> actor.getTenantId().equals(r.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "报表不存在", 404));
        if (id == null) {
            report.setTenantId(actor.getTenantId());
            report.setOwnerId(actor.getId());
            report.setCreatedBy(actor.getId());
        }
        if (body.get("name") != null) report.setName(str(body.get("name")));
        if (body.get("metric_scope") != null) report.setMetricScope(str(body.get("metric_scope")));
        if (body.get("dimensions") != null) report.setDimensions(Jsons.write(body.get("dimensions")));
        if (body.get("fields") != null) report.setFields(Jsons.write(body.get("fields")));
        if (body.get("filters") != null) report.setFilters(Jsons.write(body.get("filters")));
        if (body.get("display_type") != null) report.setDisplayType(str(body.get("display_type")));
        if (body.get("share_scope") != null) report.setShareScope(str(body.get("share_scope")));
        report.setUpdatedBy(actor.getId());
        reports.save(report);
        return reportView(report);
    }

    public Map<String, Object> reportData(AppUser actor, Long id) {
        permissions.assertCan(actor, "report.view");
        ReportScheme report = reports.findById(id).filter(r -> actor.getTenantId().equals(r.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "报表不存在", 404));
        String dimensions = report.getDimensions() == null ? "" : report.getDimensions();
        String group = dimensions.contains("department") ? "department" : dimensions.contains("project") ? "project" : dimensions.contains("date") ? "date" : "user";
        Map<String, Object> filters = report.getFilters() == null ? Map.of() : Jsons.map(report.getFilters());
        String start = filters.get("start_date") == null ? null : String.valueOf(filters.get("start_date"));
        String end = filters.get("end_date") == null ? null : String.valueOf(filters.get("end_date"));
        String metric = report.getMetricScope() == null ? "approved" : report.getMetricScope();
        return Map.of("report", reportView(report), "rows", statistics(actor, group, metric, start, end, filters));
    }

    public List<Map<String, Object>> storageTypes(AppUser actor) {
        permissions.assertCan(actor, "storage.manage");
        return storageTypes.findAll().stream().filter(t -> actor.getTenantId().equals(t.getTenantId())).map(t -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", t.getId());
            map.put("name", t.getName());
            map.put("adapter", t.getAdapter());
            map.put("status", t.getStatus());
            return map;
        }).toList();
    }

    @Transactional
    public Map<String, Object> saveStorageType(AppUser actor, Long id, Map<String, Object> body) {
        permissions.assertCan(actor, "storage.manage");
        StorageType type = id == null ? new StorageType() : storageTypes.findById(id)
                .filter(t -> actor.getTenantId().equals(t.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "存储类型不存在", 404));
        if (id == null) {
            type.setTenantId(actor.getTenantId());
            type.setStatus("active");
            type.setExample(false);
            type.setCreatedBy(actor.getId());
        }
        if (body.get("name") != null) type.setName(str(body.get("name")));
        if (body.get("adapter") != null) type.setAdapter(str(body.get("adapter")));
        type.setParameterSchema(body.get("parameter_schema") == null ? "[]" : Jsons.write(body.get("parameter_schema")));
        type.setUpdatedBy(actor.getId());
        storageTypes.save(type);
        return Map.of("id", type.getId(), "name", type.getName(), "adapter", type.getAdapter());
    }

    public List<Map<String, Object>> storageConfigs(AppUser actor) {
        permissions.assertCan(actor, "storage.manage");
        return storageConfigs.findAll().stream().filter(c -> actor.getTenantId().equals(c.getTenantId())).map(c -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", c.getId());
            map.put("name", c.getName());
            map.put("storage_type_id", c.getStorageTypeId());
            map.put("base_path", c.getBasePath());
            map.put("is_active", c.getActive());
            map.put("status", c.getStatus());
            map.put("has_secret", c.getConfigEncrypted() != null && !c.getConfigEncrypted().isBlank());
            return map;
        }).toList();
    }

    @Transactional
    public Map<String, Object> saveStorageConfig(AppUser actor, Long id, Map<String, Object> body) {
        permissions.assertCan(actor, "storage.manage");
        StorageConfig config = id == null ? new StorageConfig() : storageConfigs.findById(id)
                .filter(c -> actor.getTenantId().equals(c.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "存储配置不存在", 404));
        if (id == null) {
            config.setTenantId(actor.getTenantId());
            config.setStatus("active");
            config.setActive(false);
            config.setCreatedBy(actor.getId());
        }
        if (body.get("name") != null) config.setName(str(body.get("name")));
        if (body.get("storage_type_id") != null) config.setStorageTypeId(lng(body.get("storage_type_id")));
        if (body.get("base_path") != null) config.setBasePath(str(body.get("base_path")));
        if (body.get("config") != null) config.setConfigEncrypted(Jsons.write(body.get("config")));
        config.setUpdatedBy(actor.getId());
        storageConfigs.save(config);
        return Map.of("id", config.getId(), "name", config.getName());
    }

    public Map<String, Object> testStorage(AppUser actor, Map<String, Object> body) {
        permissions.assertCan(actor, "storage.manage");
        Long typeId = lng(body.get("storage_type_id"));
        StorageType type = typeId == null ? null : storageTypes.findById(typeId).orElse(null);
        if (type == null) return Map.of("ok", false, "message", "存储类型不存在");
        StorageConfig probe = new StorageConfig();
        probe.setBasePath(str(body.get("base_path")));
        if (body.get("config") != null) probe.setConfigEncrypted(Jsons.write(body.get("config")));
        else {
            Map<String, Object> cfg = new LinkedHashMap<>();
            if (body.get("endpoint") != null) cfg.put("endpoint", body.get("endpoint"));
            if (body.get("access_key") != null) cfg.put("access_key", body.get("access_key"));
            if (body.get("secret_key") != null) cfg.put("secret_key", body.get("secret_key"));
            if (!cfg.isEmpty()) probe.setConfigEncrypted(Jsons.write(cfg));
        }
        return storage.test(type, probe);
    }

    @Transactional
    public void activateStorage(AppUser actor, Long id) {
        permissions.assertCan(actor, "storage.manage");
        StorageConfig target = storageConfigs.findById(id).filter(c -> actor.getTenantId().equals(c.getTenantId()))
                .orElseThrow(() -> new ApiException("NOT_FOUND", "存储配置不存在", 404));
        storageConfigs.findAll().stream().filter(c -> actor.getTenantId().equals(c.getTenantId())).forEach(c -> {
            c.setActive(c.getId().equals(id));
            storageConfigs.save(c);
        });
        target.setActive(true);
        storageConfigs.save(target);
    }

    public Map<String, Object> attachmentLimits(AppUser actor) {
        SystemSetting setting = settings.findAll().stream()
                .filter(s -> actor.getTenantId().equals(s.getTenantId()) && "attachment_limits".equals(s.getSettingKey()))
                .findFirst().orElse(null);
        if (setting == null) return Map.of("max_size_mb", 20, "max_count", 5);
        return Jsons.map(setting.getValue());
    }

    @Transactional
    public Map<String, Object> saveAttachmentLimits(AppUser actor, Map<String, Object> body) {
        permissions.assertCan(actor, "storage.manage");
        SystemSetting setting = settings.findAll().stream()
                .filter(s -> actor.getTenantId().equals(s.getTenantId()) && "attachment_limits".equals(s.getSettingKey()))
                .findFirst().orElseGet(SystemSetting::new);
        setting.setTenantId(actor.getTenantId());
        setting.setSettingKey("attachment_limits");
        setting.setValue(Jsons.write(body));
        settings.save(setting);
        return attachmentLimits(actor);
    }

    @Transactional
    public Map<String, Object> upload(AppUser actor, Long timesheetId, MultipartFile file) {
        Timesheet sheet = work.requireTimesheet(actor, timesheetId);
        Map<String, Object> limits = attachmentLimits(actor);
        long maxBytes = ((Number) limits.getOrDefault("max_size_mb", 20)).longValue() * 1024 * 1024;
        int maxCount = ((Number) limits.getOrDefault("max_count", 5)).intValue();
        long count = attachments.findAll().stream().filter(a -> timesheetId.equals(a.getTimesheetId())).count();
        if (count >= maxCount) throw new ApiException("ATTACHMENT_LIMIT", "附件数量超过当前限制", 422, limits);
        if (file.getSize() > maxBytes) throw new ApiException("ATTACHMENT_TOO_LARGE", "附件超过大小限制", 413, limits);
        String name = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "";
        Object allowed = limits.get("allowed_extensions");
        if (allowed instanceof List<?> list && !list.isEmpty() && list.stream().noneMatch(item -> ext.equals(String.valueOf(item)))) {
            throw new ApiException("ATTACHMENT_TYPE_NOT_ALLOWED", "附件格式不支持", 422, limits);
        }
        StorageConfig config = storageConfigs.findAll().stream()
                .filter(c -> actor.getTenantId().equals(c.getTenantId()) && Boolean.TRUE.equals(c.getActive()))
                .findFirst().orElseThrow(() -> new ApiException("VALIDATION_FAILED", "尚未配置可用的文件存储", 422));
        StorageType type = storageTypes.findById(config.getStorageTypeId()).orElse(null);
        if (type == null) {
            throw new ApiException("STORAGE_NOT_READY", "当前存储类型不存在", 422);
        }
        try {
            String stored = UUID.randomUUID() + "-" + name.replaceAll("[\\\\/]", "_");
            String path = storage.store(type, config, stored, file.getBytes());
            Attachment attachment = new Attachment();
            attachment.setTenantId(actor.getTenantId());
            attachment.setTimesheetId(sheet.getId());
            attachment.setStorageConfigId(config.getId());
            attachment.setFileName(name);
            attachment.setStoragePath(path);
            attachment.setMimeType(file.getContentType());
            attachment.setSizeBytes(file.getSize());
            attachment.setUploadedBy(actor.getId());
            attachment.setCreatedBy(actor.getId());
            attachments.save(attachment);
            return Map.of("id", attachment.getId(), "file_name", name);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException("INTERNAL_ERROR", "附件保存失败", 500);
        }
    }

    public byte[] readAttachment(AppUser actor, Long id) {
        Attachment attachment = requireAttachment(actor, id);
        StorageConfig config = storageConfigs.findById(attachment.getStorageConfigId()).orElse(null);
        StorageType type = config == null ? null : storageTypes.findById(config.getStorageTypeId()).orElse(null);
        return storage.read(config, type, attachment.getStoragePath());
    }

    public Attachment requireAttachment(AppUser actor, Long id) {
        Attachment attachment = attachments.findById(id).orElseThrow(() -> new ApiException("NOT_FOUND", "附件不存在", 404));
        if (!actor.getTenantId().equals(attachment.getTenantId())) throw new ApiException("NOT_FOUND", "附件不存在", 404);
        work.requireTimesheet(actor, attachment.getTimesheetId());
        return attachment;
    }

    @Transactional
    public void deleteAttachment(AppUser actor, Long id) {
        Attachment attachment = requireAttachment(actor, id);
        attachments.delete(attachment);
    }

    public Map<String, Object> bindings(AppUser actor) {
        return Map.of(
                "phone", actor.getPhone() == null ? "" : actor.getPhone(),
                "wechat_bound", actor.getWechatOpenid() != null,
                "wecom_bound", actor.getWecomUserid() != null
        );
    }

    @Transactional
    public Map<String, Object> saveBindings(AppUser actor, Long userId, Map<String, Object> body) {
        AppUser user = userId == null ? actor : requireUser(actor, userId);
        if (userId != null) permissions.assertCan(actor, "user.manage");
        if (body.get("phone") != null) assertUnique(actor.getTenantId(), user.getId(), "phone", str(body.get("phone")));
        if (body.get("wechat_openid") != null) assertUnique(actor.getTenantId(), user.getId(), "wechat", str(body.get("wechat_openid")));
        if (body.get("wecom_userid") != null) assertUnique(actor.getTenantId(), user.getId(), "wecom", str(body.get("wecom_userid")));
        if (body.get("phone") != null) user.setPhone(blankToNull(str(body.get("phone"))));
        if (body.get("wechat_openid") != null) user.setWechatOpenid(blankToNull(str(body.get("wechat_openid"))));
        if (body.get("wecom_userid") != null) user.setWecomUserid(blankToNull(str(body.get("wecom_userid"))));
        users.save(user);
        return bindings(user);
    }

    public Map<String, Object> page(List<Map<String, Object>> rows, Integer page, Integer size) {
        int p = page == null || page < 1 ? 1 : page;
        int s = size == null || size < 1 ? 20 : Math.min(size, 500);
        int from = Math.min((p - 1) * s, rows.size());
        int to = Math.min(from + s, rows.size());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("data", rows.subList(from, to));
        body.put("meta", Map.of("page", p, "page_size", s, "total", rows.size()));
        return body;
    }

    private void assertUnique(Long tenantId, Long userId, String kind, String value) {
        if (value == null || value.isBlank()) return;
        boolean exists = users.findAll().stream().anyMatch(u -> tenantId.equals(u.getTenantId()) && !userId.equals(u.getId())
                && ("phone".equals(kind) ? value.equals(u.getPhone()) : "wecom".equals(kind) ? value.equals(u.getWecomUserid()) : value.equals(u.getWechatOpenid())));
        if (exists) throw new ApiException("BINDING_EXISTS", "该绑定已被其他用户使用", 409);
    }

    private AppUser requireUser(AppUser actor, Long id) {
        AppUser user = users.findById(id).orElseThrow(() -> new ApiException("NOT_FOUND", "用户不存在", 404));
        if (!actor.getTenantId().equals(user.getTenantId())) throw new ApiException("NOT_FOUND", "用户不存在", 404);
        return user;
    }

    private void replaceRoles(Long tenantId, Long userId, List<?> roleIds) {
        userRoles.findAll().stream().filter(link -> userId.equals(link.getUserId())).forEach(userRoles::delete);
        for (Object raw : roleIds) {
            UserRole link = new UserRole();
            link.setTenantId(tenantId);
            link.setUserId(userId);
            link.setRoleId(Long.valueOf(raw.toString()));
            userRoles.save(link);
        }
    }

    private Map<String, Object> tenantView(Tenant tenant) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", tenant.getId());
        map.put("code", tenant.getCode());
        map.put("name", tenant.getName());
        map.put("status", tenant.getStatus());
        work.auditFields(map, tenant.getCreatedBy(), tenant.getUpdatedBy(), tenant.getCreatedAt(), tenant.getUpdatedAt());
        return map;
    }

    private Map<String, Object> userView(AppUser user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("login_name", user.getLoginName());
        map.put("name", user.getName());
        map.put("nickname", user.getNickname());
        map.put("employee_no", user.getEmployeeNo());
        map.put("department_id", user.getDepartmentId());
        map.put("phone", user.getPhone());
        map.put("email", user.getEmail());
        map.put("wechat_openid", user.getWechatOpenid());
        map.put("wecom_userid", user.getWecomUserid());
        map.put("status", user.getStatus());
        map.put("locked", Boolean.TRUE.equals(user.getLocked()));
        map.put("must_change_password", Boolean.TRUE.equals(user.getMustChangePassword()));
        map.put("phone_bound", user.getPhone() != null && !user.getPhone().isBlank());
        map.put("wechat_bound", user.getWechatOpenid() != null && !user.getWechatOpenid().isBlank());
        map.put("wecom_bound", user.getWecomUserid() != null && !user.getWecomUserid().isBlank());
        map.put("last_login_at", user.getLastLoginAt());
        map.put("role_ids", userRoles.findAll().stream().filter(link -> user.getId().equals(link.getUserId())).map(UserRole::getRoleId).toList());
        work.auditFields(map, user.getCreatedBy(), user.getUpdatedBy(), user.getCreatedAt(), user.getUpdatedAt());
        return map;
    }

    private Map<String, Object> roleView(Role role) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", role.getId());
        map.put("code", role.getCode());
        map.put("name", role.getName());
        map.put("status", role.getStatus());
        map.put("data_scope", role.getDataScope());
        map.put("data_scope_values", Jsons.longs(role.getDataScopeValues()));
        map.put("permissions", Jsons.strings(role.getPermissions()));
        map.put("menus", Jsons.strings(role.getMenus()));
        map.put("builtin", Boolean.TRUE.equals(role.getBuiltin()));
        List<Map<String, Object>> members = new ArrayList<>();
        for (UserRole link : userRoles.findAll()) {
            if (!role.getId().equals(link.getRoleId())) continue;
            users.findById(link.getUserId()).filter(u -> role.getTenantId().equals(u.getTenantId())).ifPresent(u -> {
                Map<String, Object> member = new LinkedHashMap<>();
                member.put("id", u.getId());
                member.put("name", u.getName());
                member.put("login_name", u.getLoginName());
                member.put("nickname", u.getNickname());
                members.add(member);
            });
        }
        map.put("users", members);
        work.auditFields(map, role.getCreatedBy(), role.getUpdatedBy(), role.getCreatedAt(), role.getUpdatedAt());
        return map;
    }

    private Map<String, Object> flowView(ApprovalFlow flow) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", flow.getId());
        map.put("name", flow.getName());
        map.put("scope_type", flow.getScopeType());
        map.put("scope_ids", Jsons.longs(flow.getScopeIds()));
        map.put("status", flow.getStatus());
        map.put("priority", flow.getPriority());
        map.put("current_version", flow.getCurrentVersion());
        work.auditFields(map, flow.getCreatedBy(), flow.getUpdatedBy(), flow.getCreatedAt(), flow.getUpdatedAt());
        return map;
    }

    private Map<String, Object> auditView(AuditLog log) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", log.getId());
        map.put("operator_name", log.getOperatorName());
        map.put("module", log.getModule());
        map.put("action", log.getAction());
        map.put("result", log.getResult());
        map.put("message", log.getMessage());
        map.put("client", log.getClient());
        map.put("created_at", log.getCreatedAt());
        map.put("created_by", log.getOperatorId());
        map.put("created_by_name", log.getOperatorName());
        map.put("updated_by", log.getOperatorId());
        map.put("updated_by_name", log.getOperatorName());
        map.put("updated_at", log.getCreatedAt());
        return map;
    }

    private Map<String, Object> dashboardView(Dashboard dashboard) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", dashboard.getId());
        map.put("name", dashboard.getName());
        map.put("layout", dashboard.getLayout() == null ? Map.of() : Jsons.map(dashboard.getLayout()));
        map.put("widgets", dashboard.getWidgets() == null ? List.of() : Jsons.read(dashboard.getWidgets(), List.class));
        map.put("refresh_seconds", dashboard.getRefreshSeconds());
        map.put("published", Boolean.TRUE.equals(dashboard.getPublished()));
        work.auditFields(map, dashboard.getCreatedBy(), dashboard.getUpdatedBy(), dashboard.getCreatedAt(), dashboard.getUpdatedAt());
        return map;
    }

    private Map<String, Object> reportView(ReportScheme report) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", report.getId());
        map.put("name", report.getName());
        map.put("metric_scope", report.getMetricScope());
        map.put("dimensions", report.getDimensions() == null ? List.of() : Jsons.read(report.getDimensions(), List.class));
        map.put("fields", report.getFields() == null ? List.of() : Jsons.read(report.getFields(), List.class));
        map.put("filters", report.getFilters() == null ? Map.of() : Jsons.map(report.getFilters()));
        map.put("display_type", report.getDisplayType());
        map.put("share_scope", report.getShareScope());
        work.auditFields(map, report.getCreatedBy(), report.getUpdatedBy(), report.getCreatedAt(), report.getUpdatedAt());
        return map;
    }

    private MonitorSample sample() {
        OperatingSystemMXBean os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        MonitorSample sample = new MonitorSample();
        sample.setSampledAt(Instant.now());
        sample.setCpuPercent(Math.max(0, os.getCpuLoad() * 100));
        long total = os.getTotalMemorySize();
        long free = os.getFreeMemorySize();
        sample.setMemoryPercent(total == 0 ? 0 : (total - free) * 100.0 / total);
        File root = new File("/");
        sample.setDiskPercent(root.getTotalSpace() == 0 ? 0 : (root.getTotalSpace() - root.getFreeSpace()) * 100.0 / root.getTotalSpace());
        Number size = (Number) em.createNativeQuery("select pg_database_size(current_database())").getSingleResult();
        Number connections = (Number) em.createNativeQuery("select count(*) from pg_stat_activity").getSingleResult();
        sample.setDbStorageBytes(size.longValue());
        sample.setDbConnections(connections.intValue());
        return sample;
    }

    private Map<String, Object> sampleView(MonitorSample sample) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("sampled_at", sample.getSampledAt());
        map.put("cpu_percent", sample.getCpuPercent());
        map.put("memory_percent", sample.getMemoryPercent());
        map.put("disk_percent", sample.getDiskPercent());
        map.put("db_storage_bytes", sample.getDbStorageBytes());
        map.put("db_connections", sample.getDbConnections());
        map.put("services", serviceStatus());
        return map;
    }

    private List<Map<String, Object>> serviceStatus() {
        List<Map<String, Object>> rows = new ArrayList<>();
        rows.add(serviceRow("Web 服务", "正常", "接口进程正在运行"));
        String dbStatus = "正常";
        String dbNote = "数据库可查询";
        try {
            em.createNativeQuery("select 1").getSingleResult();
        } catch (Exception ex) {
            dbStatus = "异常";
            dbNote = "数据库查询失败";
        }
        rows.add(serviceRow("数据库", dbStatus, dbNote));
        boolean storageOk = storageConfigs.findAll().stream()
                .filter(c -> Boolean.TRUE.equals(c.getActive()))
                .anyMatch(c -> c.getBasePath() != null && Files.isDirectory(Path.of(c.getBasePath())));
        rows.add(serviceRow("附件存储", storageOk ? "正常" : "异常", storageOk ? "当前本地目录可访问" : "当前启用的本地目录不可访问"));
        long failed = deliveries.findAll().stream().filter(d -> "failed".equals(d.getStatus())).count();
        rows.add(serviceRow("通知队列", failed == 0 ? "正常" : "有失败", failed == 0 ? "没有待处理的失败发送" : "失败发送 " + failed + " 条，可在通知设置中重试"));
        rows.add(serviceRow("定时任务", "正常", "审批超时扫描按分钟执行"));
        return rows;
    }

    private Map<String, Object> serviceRow(String name, String status, String note) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", name);
        map.put("status", status);
        map.put("note", note);
        return map;
    }

    private Map<String, Object> errorLogView(ErrorLog log) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", log.getId());
        map.put("request_id", log.getRequestId());
        map.put("method", log.getMethod());
        map.put("path", log.getPath());
        map.put("level", log.getLevel());
        map.put("message", log.getMessage());
        map.put("status_code", log.getStatusCode());
        map.put("user_id", log.getUserId());
        if (log.getUserId() != null) {
            users.findById(log.getUserId()).ifPresent(user -> {
                map.put("user_name", user.getName());
                map.put("user_login", user.getLoginName());
            });
        }
        map.put("client", log.getClient());
        map.put("ip", log.getIp());
        map.put("duration_ms", log.getDurationMs());
        map.put("created_at", log.getCreatedAt());
        return map;
    }

    private String maskParams(String raw) {
        if (raw == null) return null;
        return raw.replaceAll("(?i)(password|token|secret)=([^&]*)", "$1=***");
    }

    private void putWait(Map<String, Object> map, Instant start, Instant due) {
        Instant now = Instant.now();
        long waitMinutes = start == null ? 0 : Math.max(0, Duration.between(start, now).toMinutes());
        map.put("wait_minutes", waitMinutes);
        map.put("wait_text", formatMinutes(waitMinutes));
        if (due != null && now.isAfter(due)) {
            long overdueMinutes = Math.max(0, Duration.between(due, now).toMinutes());
            map.put("overdue_minutes", overdueMinutes);
            map.put("overdue_text", formatMinutes(overdueMinutes));
        } else {
            map.put("overdue_minutes", 0);
            map.put("overdue_text", "");
        }
    }

    private String formatMinutes(long minutes) {
        long hours = minutes / 60;
        long rest = minutes % 60;
        if (hours <= 0) return rest + " 分钟";
        return hours + " 小时 " + rest + " 分钟";
    }

    private boolean match(String expected, String actual) {
        return expected == null || expected.isBlank() || expected.equals(actual);
    }

    private boolean inDate(LocalDate date, String start, String end) {
        if (date == null) return true;
        if (start != null && !start.isBlank() && date.isBefore(LocalDate.parse(start))) return false;
        if (end != null && !end.isBlank() && date.isAfter(LocalDate.parse(end))) return false;
        return true;
    }

    private String str(Object value) { return value == null ? "" : value.toString().trim(); }
    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value; }
    private String n(String value) { return value == null ? "" : value.replace(",", " "); }
    private Long lng(Object value) {
        if (value == null || value.toString().isBlank()) return null;
        return Long.valueOf(value.toString());
    }
}
