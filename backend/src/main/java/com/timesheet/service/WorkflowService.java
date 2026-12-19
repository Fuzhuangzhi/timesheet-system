package com.timesheet.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.timesheet.common.ApiException;
import com.timesheet.domain.ApprovalFlow;
import com.timesheet.domain.ApprovalFlowVersion;
import com.timesheet.domain.ApprovalRecord;
import com.timesheet.domain.ApprovalTask;
import com.timesheet.domain.AppUser;
import com.timesheet.domain.Department;
import com.timesheet.domain.InboxMessage;
import com.timesheet.domain.NotificationChannel;
import com.timesheet.domain.NotificationDelivery;
import com.timesheet.domain.Project;
import com.timesheet.domain.Role;
import com.timesheet.domain.Timesheet;
import com.timesheet.domain.TodoItem;
import com.timesheet.domain.UserRole;
import com.timesheet.repo.ApprovalFlowRepository;
import com.timesheet.repo.ApprovalFlowVersionRepository;
import com.timesheet.repo.ApprovalRecordRepository;
import com.timesheet.repo.ApprovalTaskRepository;
import com.timesheet.repo.AppUserRepository;
import com.timesheet.repo.DepartmentRepository;
import com.timesheet.repo.InboxMessageRepository;
import com.timesheet.repo.NotificationChannelRepository;
import com.timesheet.repo.NotificationPreferenceRepository;
import com.timesheet.domain.NotificationPreference;
import com.timesheet.common.Jsons;
import com.timesheet.repo.NotificationDeliveryRepository;
import com.timesheet.repo.ProjectManagerRepository;
import com.timesheet.repo.ProjectRepository;
import com.timesheet.repo.RoleRepository;
import com.timesheet.repo.TimesheetRepository;
import com.timesheet.repo.TodoItemRepository;
import com.timesheet.repo.UserRoleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class WorkflowService {
    private final ApprovalFlowRepository flows;
    private final ApprovalFlowVersionRepository versions;
    private final ApprovalTaskRepository tasks;
    private final ApprovalRecordRepository records;
    private final TimesheetRepository timesheets;
    private final ProjectRepository projects;
    private final ProjectManagerRepository managers;
    private final AppUserRepository users;
    private final DepartmentRepository departments;
    private final RoleRepository roles;
    private final UserRoleRepository userRoles;
    private final TodoItemRepository todos;
    private final InboxMessageRepository messages;
    private final NotificationChannelRepository channels;
    private final NotificationPreferenceRepository preferences;
    private final NotificationDeliveryRepository deliveries;
    private final PermissionService permissions;
    private final AuditService audit;
    private final ObjectMapper mapper = new ObjectMapper();

    public WorkflowService(ApprovalFlowRepository flows, ApprovalFlowVersionRepository versions, ApprovalTaskRepository tasks,
                           ApprovalRecordRepository records, TimesheetRepository timesheets, ProjectRepository projects,
                           ProjectManagerRepository managers, AppUserRepository users, DepartmentRepository departments,
                           RoleRepository roles, UserRoleRepository userRoles, TodoItemRepository todos,
                           InboxMessageRepository messages, NotificationChannelRepository channels,
                           NotificationPreferenceRepository preferences,
                           NotificationDeliveryRepository deliveries, PermissionService permissions, AuditService audit) {
        this.flows = flows;
        this.versions = versions;
        this.tasks = tasks;
        this.records = records;
        this.timesheets = timesheets;
        this.projects = projects;
        this.managers = managers;
        this.users = users;
        this.departments = departments;
        this.roles = roles;
        this.userRoles = userRoles;
        this.todos = todos;
        this.messages = messages;
        this.channels = channels;
        this.preferences = preferences;
        this.deliveries = deliveries;
        this.permissions = permissions;
        this.audit = audit;
    }

    @Transactional
    public Timesheet submit(Timesheet sheet, AppUser actor) {
        ApprovalFlow flow = matchFlow(sheet);
        if (flow == null) throw new ApiException("FLOW_NOT_FOUND", "没有可用的审批流程", 422);
        ApprovalFlowVersion version = versions.findAll().stream()
                .filter(v -> flow.getId().equals(v.getFlowId()) && flow.getCurrentVersion().equals(v.getVersion()))
                .findFirst().orElseThrow(() -> new ApiException("FLOW_NOT_FOUND", "审批流程版本不存在", 422));
        sheet.setFlowVersionId(version.getId());
        sheet.setSubmittedAt(Instant.now());
        sheet.setOverdue(false);
        sheet.setPendingAssignee(false);
        sheet.setVersion((sheet.getVersion() == null ? 1 : sheet.getVersion()) + 1);
        record(sheet, actor.getId(), "submit", null, "start", null);
        closeTodos(sheet, List.of("rejected_to_revise"));
        JsonNode next = nextNode(version.getDefinition(), "start", sheet);
        if (next == null || "end".equals(next.path("type").asText())) {
            sheet.setStatus("approved");
            sheet.setCurrentNodeId("end");
            timesheets.save(sheet);
            record(sheet, actor.getId(), "approve", "0 级流程，提交后直接通过", "end", null);
            audit.ok("submit", "timesheet", "timesheet", sheet.getId());
            return sheet;
        }
        sheet.setStatus("pending");
        timesheets.save(sheet);
        enterNode(sheet, version.getDefinition(), next, null);
        audit.ok("submit", "timesheet", "timesheet", sheet.getId());
        return timesheets.findById(sheet.getId()).orElse(sheet);
    }

    @Transactional
    public Timesheet approve(Timesheet sheet, AppUser actor, String comment, Integer expectedVersion) {
        assertPending(sheet, expectedVersion);
        if (sheet.getUserId().equals(actor.getId())) throw new ApiException("FORBIDDEN", "不能审批自己提交的工时", 403);
        ApprovalTask task = currentTask(sheet, actor);
        task.setStatus("done");
        tasks.save(task);
        tasks.findAll().stream()
                .filter(t -> sheet.getId().equals(t.getTimesheetId()) && "pending".equals(t.getStatus()))
                .forEach(t -> { t.setStatus("cancelled"); tasks.save(t); });
        record(sheet, actor.getId(), "approve", comment, sheet.getCurrentNodeId(), null);
        closeTodos(sheet, List.of("pending_approval", "approval_overdue", "pending_assignee"));
        ApprovalFlowVersion version = versions.findById(sheet.getFlowVersionId()).orElseThrow();
        JsonNode next = nextNode(version.getDefinition(), sheet.getCurrentNodeId(), sheet);
        if (next == null || "end".equals(next.path("type").asText())) {
            applyPendingChange(sheet);
            sheet.setStatus("approved");
            sheet.setCurrentNodeId("end");
            sheet.setOverdue(false);
            sheet.setPendingAssignee(false);
            sheet.setVersion(sheet.getVersion() + 1);
            timesheets.save(sheet);
            notifyUser(sheet.getUserId(), "approved", "工时已通过", "您提交的工时已审批通过", sheet.getId());
        } else {
            sheet.setVersion(sheet.getVersion() + 1);
            timesheets.save(sheet);
            enterNode(sheet, version.getDefinition(), next, actor);
        }
        audit.record("approve", "approval", "timesheet", sheet.getId(), null, null, "success", comment, null);
        return timesheets.findById(sheet.getId()).orElse(sheet);
    }

    @Transactional
    public Timesheet reject(Timesheet sheet, AppUser actor, String reason, Integer expectedVersion) {
        if (reason == null || reason.isBlank()) throw new ApiException("REJECT_REASON_REQUIRED", "驳回必须填写原因", 422);
        assertPending(sheet, expectedVersion);
        if (sheet.getUserId().equals(actor.getId())) throw new ApiException("FORBIDDEN", "不能审批自己提交的工时", 403);
        ApprovalTask task = currentTask(sheet, actor);
        task.setStatus("done");
        tasks.save(task);
        tasks.findAll().stream()
                .filter(t -> sheet.getId().equals(t.getTimesheetId()) && "pending".equals(t.getStatus()))
                .forEach(t -> { t.setStatus("cancelled"); tasks.save(t); });
        sheet.setStatus("rejected");
        sheet.setPendingChange(null);
        sheet.setOverdue(false);
        sheet.setVersion(sheet.getVersion() + 1);
        timesheets.save(sheet);
        record(sheet, actor.getId(), "reject", reason, sheet.getCurrentNodeId(), null);
        closeTodos(sheet, List.of("pending_approval", "approval_overdue", "pending_assignee"));
        openTodo(sheet, sheet.getUserId(), "rejected_to_revise", false);
        notifyUser(sheet.getUserId(), "rejected", "工时被驳回", "驳回原因：" + reason, sheet.getId());
        audit.record("reject", "approval", "timesheet", sheet.getId(), null, null, "success", reason, null);
        return sheet;
    }

    @Transactional
    public Timesheet withdraw(Timesheet sheet, AppUser actor) {
        if (!sheet.getUserId().equals(actor.getId()) && !permissions.can(actor, "timesheet.proxy")) {
            throw new ApiException("FORBIDDEN", "只能撤回本人的工时", 403);
        }
        if (!"pending".equals(sheet.getStatus())) throw new ApiException("INVALID_STATE", "只有审批中的记录可以撤回", 409);
        tasks.findAll().stream()
                .filter(t -> sheet.getId().equals(t.getTimesheetId()) && "pending".equals(t.getStatus()))
                .forEach(t -> { t.setStatus("cancelled"); tasks.save(t); });
        sheet.setStatus("draft");
        sheet.setCurrentNodeId(null);
        sheet.setPendingChange(null);
        sheet.setOverdue(false);
        sheet.setPendingAssignee(false);
        sheet.setVersion(sheet.getVersion() + 1);
        timesheets.save(sheet);
        record(sheet, actor.getId(), "withdraw", null, null, null);
        closeTodos(sheet, List.of("pending_approval", "approval_overdue", "pending_assignee", "rejected_to_revise"));
        audit.ok("withdraw", "timesheet", "timesheet", sheet.getId());
        return sheet;
    }

    @Transactional
    public int scanOverdue() {
        int count = 0;
        for (ApprovalTask task : tasks.findAll()) {
            if (!"pending".equals(task.getStatus()) || task.getDueAt() == null || task.getDueAt().isAfter(Instant.now())) continue;
            Timesheet sheet = timesheets.findById(task.getTimesheetId()).orElse(null);
            if (sheet == null || !"pending".equals(sheet.getStatus()) || Boolean.TRUE.equals(sheet.getOverdue())) continue;
            sheet.setOverdue(true);
            timesheets.save(sheet);
            if (task.getAssigneeId() != null) {
                openTodo(sheet, task.getAssigneeId(), "approval_overdue", true);
                notifyUser(task.getAssigneeId(), "overdue", "审批超时提醒", "有一条工时审批已超过时限", sheet.getId());
            }
            count++;
        }
        return count;
    }

    public List<String> validateDiagram(String definition) {
        List<String> errors = new ArrayList<>();
        try {
            JsonNode root = mapper.readTree(definition);
            JsonNode nodes = root.path("nodes");
            boolean start = false, end = false;
            for (JsonNode node : nodes) {
                if ("start".equals(node.path("type").asText())) start = true;
                if ("end".equals(node.path("type").asText())) end = true;
                if ("approval".equals(node.path("type").asText()) && node.path("approver_type").asText("").isBlank()) {
                    errors.add("审批节点未设置审批人");
                }
            }
            if (!start) errors.add("缺少开始节点");
            if (!end) errors.add("缺少结束节点");
        } catch (Exception e) {
            errors.add("流程图无法解析");
        }
        return errors;
    }

    public Map<String, Object> previewFlow(AppUser actor, Long projectId) {
        Timesheet probe = new Timesheet();
        probe.setTenantId(actor.getTenantId());
        probe.setUserId(actor.getId());
        if (projectId != null) probe.setProjectId(projectId);
        ApprovalFlow flow = previewMatch(probe, projectId);
        Map<String, Object> out = new LinkedHashMap<>();
        if (flow == null) {
            out.put("nodes", List.of());
            return out;
        }
        ApprovalFlowVersion version = versions.findAll().stream()
                .filter(v -> flow.getId().equals(v.getFlowId()) && flow.getCurrentVersion().equals(v.getVersion()))
                .findFirst().orElse(null);
        out.put("flow_id", flow.getId());
        out.put("name", flow.getName());
        out.put("definition", version == null ? Map.of() : com.timesheet.common.Jsons.map(version.getDefinition()));
        return out;
    }

    private ApprovalFlow previewMatch(Timesheet probe, Long projectId) {
        if (projectId != null) return matchFlow(probe);
        AppUser user = users.findById(probe.getUserId()).orElse(null);
        List<ApprovalFlow> active = flows.findAll().stream()
                .filter(f -> probe.getTenantId().equals(f.getTenantId()) && "active".equals(f.getStatus()))
                .sorted((a, b) -> Integer.compare(rank(a), rank(b)))
                .toList();
        for (ApprovalFlow flow : active) {
            List<Long> ids = com.timesheet.common.Jsons.longs(flow.getScopeIds());
            if ("department".equals(flow.getScopeType()) && user != null && user.getDepartmentId() != null && ids.contains(user.getDepartmentId())) return flow;
            if ("all".equals(flow.getScopeType())) return flow;
        }
        return null;
    }

    private ApprovalFlow matchFlow(Timesheet sheet) {
        Project project = projects.findById(sheet.getProjectId()).orElse(null);
        AppUser user = users.findById(sheet.getUserId()).orElse(null);
        List<ApprovalFlow> active = flows.findAll().stream()
                .filter(f -> sheet.getTenantId().equals(f.getTenantId()) && "active".equals(f.getStatus()))
                .sorted((a, b) -> Integer.compare(rank(a), rank(b)))
                .toList();
        for (ApprovalFlow flow : active) {
            List<Long> ids = com.timesheet.common.Jsons.longs(flow.getScopeIds());
            if ("project".equals(flow.getScopeType()) && ids.contains(sheet.getProjectId())) return flow;
            if ("department".equals(flow.getScopeType()) && project != null && ids.contains(project.getDepartmentId())) return flow;
            if ("department".equals(flow.getScopeType()) && user != null && ids.contains(user.getDepartmentId())) return flow;
            if ("all".equals(flow.getScopeType())) return flow;
        }
        return null;
    }

    private int rank(ApprovalFlow flow) {
        return switch (flow.getScopeType()) {
            case "project" -> 1;
            case "department" -> 2;
            default -> 3;
        };
    }

    private void enterNode(Timesheet sheet, String definition, JsonNode node, AppUser previous) {
        if ("cc".equals(node.path("type").asText())) {
            for (Long userId : resolve(node, sheet)) {
                notifyUser(userId, "cc", "抄送工时", "有一条工时抄送给您", sheet.getId());
            }
            JsonNode after = nextNode(definition, node.path("id").asText(), sheet);
            if (after == null || "end".equals(after.path("type").asText())) {
                applyPendingChange(sheet);
                sheet.setStatus("approved");
                sheet.setCurrentNodeId("end");
                sheet.setOverdue(false);
                sheet.setPendingAssignee(false);
                timesheets.save(sheet);
                record(sheet, null, "approve", "抄送后流程结束，审批通过", "end", null);
                return;
            }
            enterNode(sheet, definition, after, previous);
            return;
        }
        if ("condition".equals(node.path("type").asText())) {
            JsonNode next = nextNode(definition, node.path("id").asText(), sheet);
            if (next == null || "end".equals(next.path("type").asText())) {
                sheet.setStatus("approved");
                sheet.setCurrentNodeId("end");
                timesheets.save(sheet);
                return;
            }
            enterNode(sheet, definition, next, previous);
            return;
        }
        sheet.setCurrentNodeId(node.path("id").asText());
        sheet.setNodeEnteredAt(Instant.now());
        timesheets.save(sheet);
        List<Long> assignees = resolve(node, sheet);
        Set<Long> finalIds = new LinkedHashSet<>();
        boolean transferred = false;
        for (Long assignee : assignees) {
            if (assignee.equals(sheet.getUserId())) {
                transferred = true;
                Long replacement = avoid(sheet, previous);
                if (replacement != null) finalIds.add(replacement);
                record(sheet, sheet.getUserId(), "transfer", "审批人回避，已转交", node.path("id").asText(), assignee);
            } else {
                finalIds.add(assignee);
            }
        }
        int timeout = node.path("timeout_hours").asInt(24);
        if (finalIds.isEmpty()) {
            sheet.setPendingAssignee(true);
            timesheets.save(sheet);
            ApprovalTask task = newTask(sheet, node.path("id").asText(), null, false, timeout);
            tasks.save(task);
            users.findAll().stream()
                    .filter(u -> sheet.getTenantId().equals(u.getTenantId()) && "active".equals(u.getStatus()) && permissions.can(u, "user.manage"))
                    .forEach(u -> openTodo(sheet, u.getId(), "pending_assignee", false));
            return;
        }
        for (Long assignee : finalIds) {
            tasks.save(newTask(sheet, node.path("id").asText(), assignee, transferred, timeout));
            openTodo(sheet, assignee, "pending_approval", false);
            notifyUser(assignee, transferred ? "transferred" : "pending_approval",
                    transferred ? "审批已转交" : "待审批工时", "有一条工时等待您审批", sheet.getId());
        }
    }

    private ApprovalTask newTask(Timesheet sheet, String nodeId, Long assignee, boolean transferred, int timeout) {
        ApprovalTask task = new ApprovalTask();
        task.setTenantId(sheet.getTenantId());
        task.setTimesheetId(sheet.getId());
        task.setNodeId(nodeId);
        task.setAssigneeId(assignee);
        task.setStatus("pending");
        task.setTransferred(transferred);
        task.setDueAt(Instant.now().plusSeconds(timeout * 3600L));
        return task;
    }

    private Long avoid(Timesheet sheet, AppUser previous) {
        if (previous != null && !previous.getId().equals(sheet.getUserId())) return previous.getId();
        return users.findAll().stream()
                .filter(u -> sheet.getTenantId().equals(u.getTenantId()) && "active".equals(u.getStatus()))
                .filter(u -> !u.getId().equals(sheet.getUserId()) && permissions.can(u, "user.manage"))
                .map(AppUser::getId)
                .findFirst().orElse(null);
    }

    private List<Long> resolve(JsonNode node, Timesheet sheet) {
        String type = node.path("approver_type").asText();
        AppUser submitter = users.findById(sheet.getUserId()).orElse(null);
        return switch (type) {
            case "specified_user" -> {
                List<Long> ids = new ArrayList<>();
                if (node.has("approver_ids")) node.get("approver_ids").forEach(n -> ids.add(n.asLong()));
                else if (node.has("approver_id")) ids.add(node.get("approver_id").asLong());
                yield ids;
            }
            case "project_manager" -> managers.findAll().stream()
                    .filter(m -> sheet.getProjectId().equals(m.getProjectId()))
                    .map(m -> m.getUserId()).toList();
            case "department_head" -> departmentHeads(submitter);
            case "specified_role" -> usersWithRole(sheet.getTenantId(), node.path("approver_id").asLong(0), node.path("role_code").asText(null));
            default -> List.of();
        };
    }

    private List<Long> departmentHeads(AppUser submitter) {
        if (submitter == null || submitter.getDepartmentId() == null) return List.of();
        Set<Long> ids = new LinkedHashSet<>();
        Role role = roles.findAll().stream()
                .filter(r -> submitter.getTenantId().equals(r.getTenantId()) && "department_head".equals(r.getCode()))
                .findFirst().orElse(null);
        Long current = submitter.getDepartmentId();
        while (current != null && ids.isEmpty()) {
            Department dept = departments.findById(current).orElse(null);
            if (dept == null) break;
            if (dept.getLeaderId() != null) ids.add(dept.getLeaderId());
            if (role != null) {
                for (UserRole link : userRoles.findAll()) {
                    if (!role.getId().equals(link.getRoleId())) continue;
                    users.findById(link.getUserId()).ifPresent(user -> {
                        if (dept.getId().equals(user.getDepartmentId())) ids.add(user.getId());
                    });
                }
            }
            current = dept.getParentId();
        }
        return new ArrayList<>(ids);
    }

    private List<Long> usersWithRole(Long tenantId, long roleId, String roleCode) {
        Role role = roleId > 0 ? roles.findById(roleId).orElse(null)
                : roles.findAll().stream().filter(r -> tenantId.equals(r.getTenantId()) && roleCode != null && roleCode.equals(r.getCode())).findFirst().orElse(null);
        if (role == null) return List.of();
        return userRoles.findAll().stream().filter(link -> role.getId().equals(link.getRoleId())).map(UserRole::getUserId).toList();
    }

    private JsonNode nextNode(String definition, String from, Timesheet sheet) {
        try {
            JsonNode root = mapper.readTree(definition);
            JsonNode current = null;
            for (JsonNode node : root.path("nodes")) {
                if (from.equals(node.path("id").asText())) current = node;
            }
            if (current != null && "condition".equals(current.path("type").asText())) {
                for (JsonNode branch : current.path("branches")) {
                    if (match(branch, sheet)) return findNode(root, branch.path("to").asText());
                }
                return findNode(root, current.path("default_to").asText());
            }
            for (JsonNode edge : root.path("edges")) {
                if (from.equals(edge.path("from").asText())) return findNode(root, edge.path("to").asText());
            }
            return null;
        } catch (Exception e) {
            throw new ApiException("FLOW_NOT_FOUND", "审批流程无法解析", 422);
        }
    }

    private JsonNode findNode(JsonNode root, String id) {
        for (JsonNode node : root.path("nodes")) {
            if (id.equals(node.path("id").asText())) return node;
        }
        return null;
    }

    private boolean match(JsonNode branch, Timesheet sheet) {
        String field = branch.path("field").asText();
        String op = branch.path("op").asText("=");
        double value = branch.path("value").asDouble();
        double actual = switch (field) {
            case "hours" -> sheet.getHours().doubleValue();
            case "project_id" -> sheet.getProjectId();
            default -> 0;
        };
        return switch (op) {
            case ">" -> actual > value;
            case ">=" -> actual >= value;
            case "<" -> actual < value;
            case "<=" -> actual <= value;
            case "!=" -> actual != value;
            default -> actual == value;
        };
    }

    private ApprovalTask currentTask(Timesheet sheet, AppUser actor) {
        return tasks.findAll().stream()
                .filter(t -> sheet.getId().equals(t.getTimesheetId()) && "pending".equals(t.getStatus()))
                .filter(t -> actor.getId().equals(t.getAssigneeId()) || (t.getAssigneeId() == null && permissions.can(actor, "user.manage")))
                .findFirst()
                .orElseThrow(() -> new ApiException("FORBIDDEN", "当前没有轮到您审批的任务", 403));
    }

    private void assertPending(Timesheet sheet, Integer expectedVersion) {
        if (!"pending".equals(sheet.getStatus())) throw new ApiException("INVALID_STATE", "当前记录不在审批中", 409);
        if (expectedVersion != null && !expectedVersion.equals(sheet.getVersion())) {
            throw new ApiException("CONCURRENT_UPDATE", "记录已被其他人处理，请刷新后重试", 409);
        }
        // self approval blocked in currentTask? Requirement: approver cannot approve own timesheet.
    }

    private void applyPendingChange(Timesheet sheet) {
        if (sheet.getPendingChange() == null || sheet.getPendingChange().isBlank()) return;
        var map = com.timesheet.common.Jsons.map(sheet.getPendingChange());
        if (map.get("project_id") != null) sheet.setProjectId(Long.valueOf(map.get("project_id").toString()));
        if (map.get("work_date") != null) sheet.setWorkDate(java.time.LocalDate.parse(map.get("work_date").toString()));
        if (map.get("hours") != null) sheet.setHours(new java.math.BigDecimal(map.get("hours").toString()));
        if (map.get("description") != null) sheet.setDescription(map.get("description").toString());
        sheet.setPendingChange(null);
    }

    private void record(Timesheet sheet, Long operatorId, String action, String comment, String nodeId, Long from) {
        ApprovalRecord record = new ApprovalRecord();
        record.setTenantId(sheet.getTenantId());
        record.setTimesheetId(sheet.getId());
        record.setOperatorId(operatorId);
        record.setAction(action);
        record.setComment(comment);
        record.setNodeId(nodeId);
        record.setTransferredFrom(from);
        record.setCreatedBy(operatorId);
        record.setUpdatedBy(operatorId);
        records.save(record);
    }

    private void openTodo(Timesheet sheet, Long assigneeId, String type, boolean overdue) {
        boolean exists = todos.findAll().stream().anyMatch(t ->
                assigneeId.equals(t.getAssigneeId()) && type.equals(t.getType()) && sheet.getId().equals(t.getTargetId()) && "open".equals(t.getStatus()));
        if (exists) return;
        TodoItem todo = new TodoItem();
        todo.setTenantId(sheet.getTenantId());
        todo.setAssigneeId(assigneeId);
        todo.setType(type);
        todo.setTargetType("timesheet");
        todo.setTargetId(sheet.getId());
        todo.setStatus("open");
        todo.setOverdue(overdue);
        todos.save(todo);
    }

    private void closeTodos(Timesheet sheet, List<String> types) {
        todos.findAll().stream()
                .filter(t -> sheet.getId().equals(t.getTargetId()) && types.contains(t.getType()) && "open".equals(t.getStatus()))
                .forEach(t -> {
                    t.setStatus("done");
                    t.setClosedAt(Instant.now());
                    todos.save(t);
                });
    }


    private boolean acceptsChannel(Long userId, String channel, String event) {
        List<NotificationPreference> saved = preferences.findAll().stream().filter(p -> userId.equals(p.getUserId())).toList();
        for (NotificationPreference pref : saved) {
            if (channel.equals(pref.getChannel()) && !Boolean.TRUE.equals(pref.getEnabled())) return false;
            if ("_events".equals(pref.getChannel()) && pref.getEvents() != null && !pref.getEvents().isBlank() && !Jsons.strings(pref.getEvents()).contains(event)) return false;
        }
        return true;
    }

    public void notifyUser(Long userId, String event, String title, String content, Long timesheetId) {
        AppUser user = users.findById(userId).orElse(null);
        if (user == null) return;
        InboxMessage message = new InboxMessage();
        message.setTenantId(user.getTenantId());
        message.setUserId(userId);
        message.setEvent(event);
        message.setTitle(title);
        message.setContent(content);
        message.setTimesheetId(timesheetId);
        messages.save(message);
        for (NotificationChannel channel : channels.findAll()) {
            if (!user.getTenantId().equals(channel.getTenantId()) || !Boolean.TRUE.equals(channel.getEnabled())) continue;
            if (!"in_app".equals(channel.getChannel()) && !acceptsChannel(userId, channel.getChannel(), event)) continue;
            NotificationDelivery delivery = new NotificationDelivery();
            delivery.setTenantId(user.getTenantId());
            delivery.setNotificationId(message.getId());
            delivery.setUserId(userId);
            delivery.setEvent(event);
            delivery.setChannel(channel.getChannel());
            delivery.setRetryCount(0);
            delivery.setSentAt(Instant.now());
            if ("in_app".equals(channel.getChannel())) {
                delivery.setStatus("success");
            } else if ("local".equals(channel.getDriver())) {
                delivery.setStatus("simulated");
                delivery.setErrorMessage("本地模拟发送，未连接真实渠道");
            } else if (channel.getConfigEncrypted() == null || channel.getConfigEncrypted().isBlank()) {
                delivery.setStatus("failed");
                delivery.setErrorMessage("未配置客户密钥，未向真实渠道发送");
            } else {
                delivery.setStatus("failed");
                delivery.setErrorMessage("真实渠道发送需在部署环境配置后验证，本次未假装成功");
            }
            deliveries.save(delivery);
        }
    }
}
