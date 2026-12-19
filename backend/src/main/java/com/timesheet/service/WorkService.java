package com.timesheet.service;

import com.timesheet.common.ApiException;
import com.timesheet.common.Jsons;
import com.timesheet.domain.AppUser;
import com.timesheet.domain.DailyHourLock;
import com.timesheet.domain.Department;
import com.timesheet.domain.Project;
import com.timesheet.domain.ProjectCodeSequence;
import com.timesheet.domain.ProjectManager;
import com.timesheet.domain.ProjectMember;
import com.timesheet.domain.Timesheet;
import com.timesheet.repo.AppUserRepository;
import com.timesheet.repo.DailyHourLockRepository;
import com.timesheet.repo.DepartmentRepository;
import com.timesheet.repo.ProjectCodeSequenceRepository;
import com.timesheet.repo.ProjectManagerRepository;
import com.timesheet.repo.ProjectMemberRepository;
import com.timesheet.repo.ProjectRepository;
import com.timesheet.repo.TimesheetRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class WorkService {
    private final ProjectRepository projects;
    private final ProjectManagerRepository managers;
    private final ProjectMemberRepository members;
    private final ProjectCodeSequenceRepository sequences;
    private final TimesheetRepository timesheets;
    private final AppUserRepository users;
    private final DepartmentRepository departments;
    private final DailyHourLockRepository locks;
    private final PermissionService permissions;
    private final WorkflowService workflow;
    private final AuditService audit;
    private final EntityManager em;

    public WorkService(ProjectRepository projects, ProjectManagerRepository managers, ProjectMemberRepository members,
                       ProjectCodeSequenceRepository sequences, TimesheetRepository timesheets, AppUserRepository users,
                       DepartmentRepository departments, DailyHourLockRepository locks, PermissionService permissions,
                       WorkflowService workflow, AuditService audit, EntityManager em) {
        this.projects = projects;
        this.managers = managers;
        this.members = members;
        this.sequences = sequences;
        this.timesheets = timesheets;
        this.users = users;
        this.departments = departments;
        this.locks = locks;
        this.permissions = permissions;
        this.workflow = workflow;
        this.audit = audit;
        this.em = em;
    }

    public List<Project> visibleProjects(AppUser actor) {
        return projects.findAll().stream()
                .filter(p -> actor.getTenantId().equals(p.getTenantId()))
                .filter(p -> permissions.projectInScope(actor, p))
                .toList();
    }

    public List<Map<String, Object>> selectable(AppUser actor, Long forUserId) {
        AppUser target = forUserId == null ? actor : users.findById(forUserId).orElseThrow(() -> new ApiException("NOT_FOUND", "被填报人不存在", 404));
        if (forUserId != null && !forUserId.equals(actor.getId())) permissions.assertCan(actor, "timesheet.proxy");
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Project project : projects.findAll()) {
            if (!actor.getTenantId().equals(project.getTenantId()) || !"active".equals(project.getStatus())) continue;
            boolean participates = permissions.isManager(target.getId(), project.getId()) || permissions.isMember(target.getId(), project.getId());
            if (participates && permissions.projectInScope(actor, project)) rows.add(projectView(project));
        }
        return rows;
    }

    @Transactional
    public Project saveProject(AppUser actor, Long id, Map<String, Object> body) {
        permissions.assertCan(actor, id == null ? "project.create" : "project.update");
        String name = str(body.get("name"));
        if (name.isBlank()) throw new ApiException("VALIDATION_FAILED", "项目名称必填", 422);
        Long departmentId = lng(body.get("department_id"));
        List<Long> managerIds = ids(body.get("manager_ids"));
        if (managerIds.isEmpty()) throw new ApiException("VALIDATION_FAILED", "请选择项目负责人", 422);
        for (Long managerId : managerIds) {
            AppUser manager = users.findById(managerId).orElse(null);
            if (manager == null || !actor.getTenantId().equals(manager.getTenantId()) || !"active".equals(manager.getStatus())) {
                throw new ApiException("VALIDATION_FAILED", "项目负责人必须是本租户启用用户", 422);
            }
        }
        if (!permissions.projectWouldStay(actor, departmentId, managerIds)) {
            throw new ApiException("PROJECT_OUT_OF_SCOPE", "项目必须仍落在您的数据范围内", 422);
        }
        LocalDate start = date(body.get("start_date"));
        LocalDate end = date(body.get("end_date"));
        if (start != null && end != null && end.isBefore(start)) {
            throw new ApiException("VALIDATION_FAILED", "结束时间不能早于开始时间", 422);
        }
        Project project = id == null ? new Project() : requireProject(actor, id);
        if (id == null) {
            project.setTenantId(actor.getTenantId());
            project.setCode(nextCode(actor.getTenantId()));
            project.setCreatedBy(actor.getId());
            project.setStatus(body.get("status") == null ? "active" : str(body.get("status")));
        }
        project.setName(name);
        project.setDepartmentId(departmentId);
        project.setStartDate(start);
        project.setEndDate(end);
        if (body.get("status") != null) project.setStatus(str(body.get("status")));
        project.setUpdatedBy(actor.getId());
        projects.save(project);
        replaceManagers(actor.getTenantId(), project.getId(), managerIds);
        List<Long> memberIds = body.get("member_ids") == null ? managerIds : ids(body.get("member_ids"));
        replaceMembers(actor.getTenantId(), project.getId(), union(memberIds, managerIds));
        audit.ok(id == null ? "create" : "update", "project", "project", project.getId());
        return project;
    }

    @Transactional
    public Project setProjectStatus(AppUser actor, Long id, String status, String permission) {
        permissions.assertCan(actor, permission);
        Project project = requireProject(actor, id);
        project.setStatus(status);
        project.setUpdatedBy(actor.getId());
        projects.save(project);
        audit.ok("closed".equals(status) ? "close" : "reopen", "project", "project", project.getId());
        return project;
    }

    @Transactional
    public Project setMembers(AppUser actor, Long id, List<Long> memberIds) {
        permissions.assertCan(actor, "project.manage_members");
        Project project = requireProject(actor, id);
        List<Long> managerIds = managerIds(project.getId());
        replaceMembers(actor.getTenantId(), project.getId(), union(memberIds, managerIds));
        project.setUpdatedBy(actor.getId());
        projects.save(project);
        audit.ok("update", "project", "project", project.getId());
        return project;
    }

    public Project requireProject(AppUser actor, Long id) {
        Project project = projects.findById(id).orElseThrow(() -> new ApiException("NOT_FOUND", "项目不存在", 404));
        if (!actor.getTenantId().equals(project.getTenantId())) throw new ApiException("NOT_FOUND", "项目不存在", 404);
        permissions.assertProject(actor, project);
        return project;
    }

    @Transactional
    public Timesheet saveTimesheet(AppUser actor, Long id, Map<String, Object> body) {
        Long targetId = body.get("user_id") == null ? actor.getId() : lng(body.get("user_id"));
        if (!targetId.equals(actor.getId())) permissions.assertCan(actor, "timesheet.proxy");
        else if (!permissions.can(actor, "timesheet.fill") && !permissions.can(actor, "user.manage")) permissions.assertCan(actor, "timesheet.fill");
        AppUser target = users.findById(targetId).orElseThrow(() -> new ApiException("VALIDATION_FAILED", "填报人不存在", 422));
        if (!actor.getTenantId().equals(target.getTenantId()) || !"active".equals(target.getStatus())) {
            throw new ApiException("VALIDATION_FAILED", "填报人不存在或已停用", 422);
        }
        Long projectId = lng(body.get("project_id"));
        if (projectId == null) throw new ApiException("TIMESHEET_REQUIRED", "工时申报必须关联项目", 422);
        LocalDate workDate = date(body.get("work_date"));
        if (workDate == null || body.get("hours") == null) throw new ApiException("TIMESHEET_REQUIRED", "人员、项目、日期、工时为必填", 422);
        BigDecimal hours = new BigDecimal(body.get("hours").toString()).setScale(1, java.math.RoundingMode.HALF_UP);
        if (hours.compareTo(BigDecimal.ZERO) <= 0 || hours.compareTo(new BigDecimal("24")) > 0) {
            throw new ApiException("TIMESHEET_HOURS_RANGE", "单条工时必须大于 0 且不超过 24 小时", 422);
        }
        boolean allowed = selectable(actor, target.getId()).stream().anyMatch(row -> projectId.equals(row.get("id")));
        if (!allowed) throw new ApiException("PROJECT_NOT_ALLOWED", "只能关联本人参与、进行中且在数据范围内的项目", 422);
        Timesheet sheet = id == null ? new Timesheet() : requireTimesheet(actor, id);
        if (id != null && !List.of("draft", "rejected").contains(sheet.getStatus())) {
            throw new ApiException("INVALID_STATE", "审批中或已通过的记录不能直接修改", 409);
        }
        lockDay(actor.getTenantId(), target.getId(), workDate);
        assertDaily(target.getId(), workDate, hours, id);
        if (id == null) {
            sheet.setTenantId(actor.getTenantId());
            sheet.setStatus("draft");
            sheet.setVersion(1);
            sheet.setCreatedBy(actor.getId());
            sheet.setOverdue(false);
            sheet.setPendingAssignee(false);
        }
        sheet.setUserId(target.getId());
        sheet.setProjectId(projectId);
        sheet.setWorkDate(workDate);
        sheet.setHours(hours);
        sheet.setDescription(body.get("description") == null ? null : str(body.get("description")));
        sheet.setUpdatedBy(actor.getId());
        timesheets.save(sheet);
        audit.ok(id == null ? "create" : "update", "timesheet", "timesheet", sheet.getId());
        return sheet;
    }

    @Transactional
    public Timesheet submit(AppUser actor, Long id) {
        Timesheet sheet = requireTimesheet(actor, id);
        if (!List.of("draft", "rejected").contains(sheet.getStatus())) {
            throw new ApiException("INVALID_STATE", "只有草稿或已驳回的记录可以提交", 409);
        }
        Project project = projects.findById(sheet.getProjectId()).orElseThrow();
        if (!"active".equals(project.getStatus())) throw new ApiException("PROJECT_NOT_ALLOWED", "已关闭的项目不能提交工时", 422);
        return workflow.submit(sheet, actor);
    }

    @Transactional
    public Timesheet changeRequest(AppUser actor, Long id, Map<String, Object> body) {
        Timesheet sheet = requireTimesheet(actor, id);
        if (!sheet.getUserId().equals(actor.getId())) throw new ApiException("FORBIDDEN", "只能由提交人发起修改申请", 403);
        if (!"approved".equals(sheet.getStatus())) throw new ApiException("INVALID_STATE", "只有已通过的记录可以发起修改申请", 409);
        if (str(body.get("reason")).isBlank()) throw new ApiException("VALIDATION_FAILED", "修改原因必填", 422);
        BigDecimal hours = new BigDecimal(String.valueOf(body.getOrDefault("hours", sheet.getHours()))).setScale(1, java.math.RoundingMode.HALF_UP);
        LocalDate workDate = body.get("work_date") == null ? sheet.getWorkDate() : date(body.get("work_date"));
        lockDay(actor.getTenantId(), sheet.getUserId(), workDate);
        assertDaily(sheet.getUserId(), workDate, hours, sheet.getId());
        sheet.setPendingChange(Jsons.write(Map.of(
                "project_id", body.getOrDefault("project_id", sheet.getProjectId()),
                "work_date", workDate.toString(),
                "hours", hours,
                "description", body.getOrDefault("description", sheet.getDescription() == null ? "" : sheet.getDescription()),
                "reason", body.get("reason")
        )));
        timesheets.save(sheet);
        audit.ok("change_request", "timesheet", "timesheet", sheet.getId());
        return workflow.submit(sheet, actor);
    }

    public Timesheet requireTimesheet(AppUser actor, Long id) {
        Timesheet sheet = timesheets.findById(id).orElseThrow(() -> new ApiException("NOT_FOUND", "记录不存在", 404));
        if (!actor.getTenantId().equals(sheet.getTenantId())) throw new ApiException("NOT_FOUND", "记录不存在", 404);
        if (!permissions.canViewTimesheet(actor, sheet)) {
            audit.record("access_denied", "timesheet", "timesheet", id, null, null, "failure", "无权查看", null);
            throw new ApiException("FORBIDDEN", "无权查看该记录", 403);
        }
        return sheet;
    }

    public Map<String, Object> projectView(Project project) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", project.getId());
        map.put("code", project.getCode());
        map.put("name", project.getName());
        map.put("department_id", project.getDepartmentId());
        departments.findById(project.getDepartmentId() == null ? -1 : project.getDepartmentId()).ifPresent(d -> map.put("department_name", d.getName()));
        map.put("start_date", project.getStartDate() == null ? null : project.getStartDate().toString());
        map.put("end_date", project.getEndDate() == null ? null : project.getEndDate().toString());
        map.put("status", project.getStatus());
        map.put("managers", managerIds(project.getId()).stream().map(this::userBrief).toList());
        map.put("members", memberIds(project.getId()).stream().map(this::userBrief).toList());
        map.put("member_count", memberIds(project.getId()).size());
        auditFields(map, project.getCreatedBy(), project.getUpdatedBy(), project.getCreatedAt(), project.getUpdatedAt());
        return map;
    }

    public Map<String, Object> timesheetView(Timesheet sheet) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", sheet.getId());
        map.put("user_id", sheet.getUserId());
        users.findById(sheet.getUserId()).ifPresent(u -> {
            map.put("user_name", u.getName());
            map.put("user_login", u.getLoginName());
        });
        map.put("project_id", sheet.getProjectId());
        projects.findById(sheet.getProjectId()).ifPresent(p -> {
            map.put("project_name", p.getName());
            map.put("project_code", p.getCode());
        });
        map.put("work_date", sheet.getWorkDate() == null ? null : sheet.getWorkDate().toString());
        map.put("hours", sheet.getHours());
        map.put("description", sheet.getDescription());
        map.put("status", sheet.getStatus());
        map.put("is_overdue", Boolean.TRUE.equals(sheet.getOverdue()));
        map.put("pending_assignee", Boolean.TRUE.equals(sheet.getPendingAssignee()));
        map.put("version", sheet.getVersion());
        map.put("submitted_at", sheet.getSubmittedAt());
        map.put("pending_change", sheet.getPendingChange() == null ? null : Jsons.map(sheet.getPendingChange()));
        auditFields(map, sheet.getCreatedBy(), sheet.getUpdatedBy(), sheet.getCreatedAt(), sheet.getUpdatedAt());
        return map;
    }

    public void auditFields(Map<String, Object> map, Long createdBy, Long updatedBy, java.time.Instant createdAt, java.time.Instant updatedAt) {
        map.put("created_by", createdBy);
        map.put("created_by_name", nameOf(createdBy));
        map.put("created_at", createdAt);
        map.put("updated_by", updatedBy == null ? createdBy : updatedBy);
        map.put("updated_by_name", nameOf(updatedBy == null ? createdBy : updatedBy));
        map.put("updated_at", updatedAt == null ? createdAt : updatedAt);
    }

    private String nameOf(Long id) {
        if (id == null) return "系统";
        return users.findById(id).map(u -> (u.getNickname() == null ? u.getName() : u.getNickname()) + " / " + u.getLoginName()).orElse("系统");
    }

    private Map<String, Object> userBrief(Long id) {
        AppUser user = users.findById(id).orElse(null);
        if (user == null) return Map.of("id", id);
        String nick = user.getNickname() == null ? user.getName() : user.getNickname();
        return Map.of("id", user.getId(), "name", user.getName(), "nickname", nick, "login_name", user.getLoginName(), "display", nick + " / " + user.getLoginName());
    }

    private String nextCode(Long tenantId) {
        ProjectCodeSequence seq = sequences.findAll().stream().filter(s -> tenantId.equals(s.getTenantId())).findFirst().orElse(null);
        if (seq == null) {
            seq = new ProjectCodeSequence();
            seq.setTenantId(tenantId);
            seq.setNextValue(1L);
        }
        long value = seq.getNextValue() == null ? 1L : seq.getNextValue();
        seq.setNextValue(value + 1);
        sequences.save(seq);
        return "PRJ-" + String.format("%06d", value);
    }

    private void lockDay(Long tenantId, Long userId, LocalDate date) {
        em.createNativeQuery("select pg_advisory_xact_lock(?1, ?2)")
                .setParameter(1, userId.intValue())
                .setParameter(2, Integer.parseInt(date.toString().replace("-", "")))
                .getSingleResult();
        boolean exists = locks.findAll().stream().anyMatch(l -> tenantId.equals(l.getTenantId()) && userId.equals(l.getUserId()) && date.equals(l.getWorkDate()));
        if (!exists) {
            DailyHourLock lock = new DailyHourLock();
            lock.setTenantId(tenantId);
            lock.setUserId(userId);
            lock.setWorkDate(date);
            locks.save(lock);
        }
    }

    private void assertDaily(Long userId, LocalDate date, BigDecimal hours, Long excludeId) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Timesheet sheet : timesheets.findAll()) {
            if (!userId.equals(sheet.getUserId()) || !date.equals(sheet.getWorkDate())) continue;
            if (excludeId != null && excludeId.equals(sheet.getId())) continue;
            if (List.of("draft", "pending", "approved").contains(sheet.getStatus())) sum = sum.add(sheet.getHours());
        }
        if (sum.add(hours).compareTo(new BigDecimal("24")) > 0) {
            throw new ApiException("TIMESHEET_DAILY_LIMIT", "同一人同一天累计工时不能超过 24 小时", 422);
        }
    }

    private void replaceManagers(Long tenantId, Long projectId, List<Long> ids) {
        managers.findAll().stream().filter(m -> projectId.equals(m.getProjectId())).forEach(managers::delete);
        for (Long userId : ids) {
            ProjectManager row = new ProjectManager();
            row.setTenantId(tenantId);
            row.setProjectId(projectId);
            row.setUserId(userId);
            managers.save(row);
        }
    }

    private void replaceMembers(Long tenantId, Long projectId, List<Long> ids) {
        members.findAll().stream().filter(m -> projectId.equals(m.getProjectId())).forEach(members::delete);
        for (Long userId : ids) {
            ProjectMember row = new ProjectMember();
            row.setTenantId(tenantId);
            row.setProjectId(projectId);
            row.setUserId(userId);
            members.save(row);
        }
    }

    public List<Long> managerIds(Long projectId) {
        return managers.findAll().stream().filter(m -> projectId.equals(m.getProjectId())).map(ProjectManager::getUserId).toList();
    }

    public List<Long> memberIds(Long projectId) {
        return members.findAll().stream().filter(m -> projectId.equals(m.getProjectId())).map(ProjectMember::getUserId).toList();
    }

    private List<Long> union(List<Long> a, List<Long> b) {
        LinkedHashMap<Long, Boolean> map = new LinkedHashMap<>();
        a.forEach(id -> map.put(id, true));
        b.forEach(id -> map.put(id, true));
        return new ArrayList<>(map.keySet());
    }

    private List<Long> ids(Object raw) {
        if (!(raw instanceof List<?> list)) return List.of();
        return list.stream().map(this::lng).filter(v -> v != null).toList();
    }

    private Long lng(Object value) {
        if (value == null || value.toString().isBlank()) return null;
        return Long.valueOf(value.toString());
    }

    private String str(Object value) { return value == null ? "" : value.toString().trim(); }

    private LocalDate date(Object value) {
        if (value == null || value.toString().isBlank()) return null;
        return LocalDate.parse(value.toString().substring(0, 10));
    }
}
