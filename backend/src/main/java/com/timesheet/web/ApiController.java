package com.timesheet.web;

import com.timesheet.common.ApiException;
import com.timesheet.common.TenantContext;
import com.timesheet.domain.AppUser;
import com.timesheet.domain.Attachment;
import com.timesheet.domain.Project;
import com.timesheet.domain.Timesheet;
import com.timesheet.security.AuthPrincipal;
import com.timesheet.service.AdminService;
import com.timesheet.service.AuthService;
import com.timesheet.service.ListService;
import com.timesheet.service.PermissionService;
import com.timesheet.service.WorkService;
import com.timesheet.service.WorkflowService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class ApiController {
    private final AuthService auth;
    private final WorkService work;
    private final WorkflowService workflow;
    private final ListService lists;
    private final AdminService admin;
    private final PermissionService permissions;

    public ApiController(AuthService auth, WorkService work, WorkflowService workflow, ListService lists,
                         AdminService admin, PermissionService permissions) {
        this.auth = auth;
        this.work = work;
        this.workflow = workflow;
        this.lists = lists;
        this.admin = admin;
        this.permissions = permissions;
    }

    @PostMapping("/auth/login")
    public Map<String, Object> login(@RequestBody Map<String, Object> body, @RequestHeader(value = "X-Client", defaultValue = "pc") String client) {
        return ok(auth.loginPassword(str(body.get("tenant_code")), str(body.get("login_name")), str(body.get("password")), client));
    }

    @PostMapping("/auth/sms/send")
    public Map<String, Object> smsSend(@RequestBody Map<String, Object> body) {
        return ok(auth.sendSms(str(body.get("tenant_code")), str(body.get("phone")), str(body.getOrDefault("purpose", "login"))));
    }

    @PostMapping("/auth/sms/login")
    public Map<String, Object> smsLogin(@RequestBody Map<String, Object> body, @RequestHeader(value = "X-Client", defaultValue = "pc") String client) {
        return ok(auth.loginSms(str(body.get("tenant_code")), str(body.get("phone")), str(body.get("code")), client));
    }

    @PostMapping("/auth/wechat/qrcode")
    public Map<String, Object> qr(@RequestBody Map<String, Object> body) {
        return ok(auth.createQr(str(body.get("tenant_code"))));
    }

    @PostMapping("/auth/wechat/qrcode/{ticket}/local-confirm")
    public Map<String, Object> confirm(@PathVariable String ticket, @RequestBody Map<String, Object> body) {
        auth.confirmLocalWechat(ticket, str(body.get("openid")));
        return ok(Map.of("status", "confirmed"));
    }

    @GetMapping("/auth/wechat/qrcode/{ticket}")
    public Map<String, Object> poll(@PathVariable String ticket, @RequestHeader(value = "X-Client", defaultValue = "pc") String client) {
        return ok(auth.pollWechat(ticket, client));
    }

    @GetMapping("/auth/wechat/callback")
    public Map<String, Object> wechatCallback(@RequestParam String code, @RequestParam String state) {
        auth.completeWechatCallback(state, code);
        return ok(Map.of("status", "confirmed"));
    }

    @PostMapping("/auth/wecom-login")
    public Map<String, Object> wecom(@RequestBody Map<String, Object> body, @RequestHeader(value = "X-Client", defaultValue = "miniapp") String client) {
        return ok(auth.wecomLogin(str(body.get("tenant_code")), str(body.get("wecom_userid")), client));
    }

    @PostMapping("/auth/password/reset-by-sms")
    public Map<String, Object> reset(@RequestBody Map<String, Object> body) {
        auth.resetPasswordBySms(str(body.get("tenant_code")), str(body.get("phone")), str(body.get("code")),
                str(body.get("new_password")), str(body.get("confirm_password")));
        return ok(Map.of("message", "密码已重置"));
    }

    @PostMapping("/platform/auth/login")
    public Map<String, Object> platformLogin(@RequestBody Map<String, Object> body) {
        return ok(auth.platformLogin(str(body.get("login_name")), str(body.get("password"))));
    }

    @GetMapping("/auth/me")
    public Map<String, Object> me() {
        return ok(auth.profile(user()));
    }

    @PostMapping("/auth/logout")
    public Map<String, Object> logout() {
        auth.logout(user());
        return ok(Map.of("message", "已退出"));
    }

    @PostMapping("/me/password")
    public Map<String, Object> password(@RequestBody Map<String, Object> body) {
        auth.changePassword(user(), str(body.get("old_password")), str(body.get("new_password")), str(body.get("confirm_password")));
        return ok(Map.of("message", "密码已修改，请重新登录"));
    }

    @GetMapping("/me/bindings")
    public Map<String, Object> bindings() {
        return ok(admin.bindings(user()));
    }

    @PutMapping("/me/bindings")
    public Map<String, Object> saveBindings(@RequestBody Map<String, Object> body) {
        return ok(admin.saveBindings(user(), null, body));
    }

    @GetMapping("/platform/tenants")
    public Map<String, Object> tenants() {
        platform();
        return ok(admin.tenants());
    }

    @PostMapping("/platform/tenants")
    public Map<String, Object> createTenant(@RequestBody Map<String, Object> body) {
        platform();
        return ok(admin.createTenant(body));
    }

    @PutMapping("/platform/tenants/{id}")
    public Map<String, Object> updateTenant(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        platform();
        return ok(admin.updateTenant(id, body));
    }

    @PostMapping("/platform/tenants/{id}/disable")
    public Map<String, Object> disableTenant(@PathVariable Long id) {
        platform();
        return ok(admin.setTenantStatus(id, "disabled"));
    }

    @PostMapping("/platform/tenants/{id}/enable")
    public Map<String, Object> enableTenant(@PathVariable Long id) {
        platform();
        return ok(admin.setTenantStatus(id, "active"));
    }

    @GetMapping("/admin/users")
    public Map<String, Object> users(@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer page_size) {
        return page(admin.users(user()), page, page_size);
    }

    @PostMapping("/admin/users")
    public Map<String, Object> createUser(@RequestBody Map<String, Object> body) {
        return ok(admin.saveUser(user(), null, body));
    }

    @PutMapping("/admin/users/{id}")
    public Map<String, Object> updateUser(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ok(admin.saveUser(user(), id, body));
    }

    @PostMapping("/admin/users/{id}/disable")
    public Map<String, Object> disableUser(@PathVariable Long id) {
        return ok(admin.setUserStatus(user(), id, "disabled"));
    }

    @PostMapping("/admin/users/{id}/enable")
    public Map<String, Object> enableUser(@PathVariable Long id) {
        return ok(admin.setUserStatus(user(), id, "active"));
    }

    @PostMapping("/admin/users/{id}/reset-password")
    public Map<String, Object> resetUser(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        admin.resetPassword(user(), id, body == null ? null : str(body.get("password")));
        return ok(Map.of("message", "密码已重置"));
    }

    @PostMapping("/admin/users/{id}/unlock")
    public Map<String, Object> unlock(@PathVariable Long id) {
        admin.unlock(user(), id);
        return ok(Map.of("message", "已解锁"));
    }

    @PutMapping("/admin/users/{id}/bindings")
    public Map<String, Object> adminBindings(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ok(admin.saveBindings(user(), id, body));
    }

    @GetMapping("/departments")
    public Map<String, Object> departments() {
        return ok(admin.departments(user()));
    }

    @PostMapping("/departments")
    public Map<String, Object> createDepartment(@RequestBody Map<String, Object> body) {
        return ok(admin.saveDepartment(user(), null, body));
    }

    @PutMapping("/departments/{id}")
    public Map<String, Object> updateDepartment(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ok(admin.saveDepartment(user(), id, body));
    }

    @GetMapping("/roles")
    public Map<String, Object> roles() {
        return ok(admin.roles(user()));
    }

    @PostMapping("/roles")
    public Map<String, Object> createRole(@RequestBody Map<String, Object> body) {
        return ok(admin.saveRole(user(), null, body));
    }

    @PutMapping("/roles/{id}")
    public Map<String, Object> updateRole(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ok(admin.saveRole(user(), id, body));
    }

    @PostMapping("/roles/{id}/disable")
    public Map<String, Object> disableRole(@PathVariable Long id) {
        admin.setRoleStatus(user(), id, "disabled");
        return ok(Map.of("message", "已停用"));
    }

    @PostMapping("/roles/{id}/enable")
    public Map<String, Object> enableRole(@PathVariable Long id) {
        admin.setRoleStatus(user(), id, "active");
        return ok(Map.of("message", "已启用"));
    }

    @DeleteMapping("/roles/{id}")
    public Map<String, Object> deleteRole(@PathVariable Long id) {
        admin.deleteRole(user(), id);
        return ok(Map.of("message", "已删除"));
    }

    @GetMapping("/directory/users")
    public Map<String, Object> directory() {
        return ok(admin.directory(user()));
    }

    @GetMapping("/permissions")
    public Map<String, Object> permissionCatalog() {
        return ok(PermissionService.ALL_PERMISSIONS);
    }

    @GetMapping("/data-scopes")
    public Map<String, Object> scopes() {
        return ok(List.of("self", "managed_projects", "department", "department_and_children", "specified_departments", "all"));
    }

    @GetMapping("/projects")
    public Map<String, Object> projects(@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer page_size,
                                        @RequestParam(required = false) String keyword, @RequestParam(required = false) String status,
                                        @RequestParam(required = false) Long department_id) {
        AppUser actor = user();
        permissions.assertCan(actor, "project.view");
        List<Map<String, Object>> rows = work.visibleProjects(actor).stream()
                .filter(p -> keyword == null || keyword.isBlank() || p.getName().contains(keyword) || p.getCode().contains(keyword))
                .filter(p -> status == null || status.isBlank() || status.equals(p.getStatus()))
                .filter(p -> department_id == null || department_id.equals(p.getDepartmentId()))
                .map(work::projectView)
                .toList();
        return page(rows, page, page_size);
    }

    @PostMapping("/projects")
    public Map<String, Object> createProject(@RequestBody Map<String, Object> body) {
        body.remove("code");
        return ok(work.projectView(work.saveProject(user(), null, body)));
    }

    @GetMapping("/projects/{id}")
    public Map<String, Object> project(@PathVariable Long id) {
        return ok(work.projectView(work.requireProject(user(), id)));
    }

    @PutMapping("/projects/{id}")
    public Map<String, Object> updateProject(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        body.remove("code");
        return ok(work.projectView(work.saveProject(user(), id, body)));
    }

    @PutMapping("/projects/{id}/members")
    public Map<String, Object> members(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Long> ids = body.get("member_ids") instanceof List<?> list
                ? list.stream().map(v -> Long.valueOf(v.toString())).toList() : List.of();
        return ok(work.projectView(work.setMembers(user(), id, ids)));
    }

    @PostMapping("/projects/{id}/close")
    public Map<String, Object> close(@PathVariable Long id) {
        return ok(work.projectView(work.setProjectStatus(user(), id, "closed", "project.close")));
    }

    @PostMapping("/projects/{id}/reopen")
    public Map<String, Object> reopen(@PathVariable Long id) {
        return ok(work.projectView(work.setProjectStatus(user(), id, "active", "project.reopen")));
    }

    @GetMapping("/timesheets/selectable-projects")
    public Map<String, Object> selectable(@RequestParam(required = false) Long user_id) {
        return ok(work.selectable(user(), user_id));
    }

    @GetMapping("/timesheets")
    public Map<String, Object> timesheets(@RequestParam Map<String, String> query) {
        Integer page = query.get("page") == null ? null : Integer.valueOf(query.get("page"));
        Integer size = query.get("page_size") == null ? null : Integer.valueOf(query.get("page_size"));
        return page(admin.timesheets(user(), query), page, size);
    }

    @PostMapping("/timesheets")
    public Map<String, Object> createTimesheet(@RequestBody Map<String, Object> body) {
        Timesheet sheet = work.saveTimesheet(user(), null, body);
        if (Boolean.TRUE.equals(body.get("submit")) || "true".equals(String.valueOf(body.get("submit")))) {
            sheet = work.submit(user(), sheet.getId());
        }
        return ok(work.timesheetView(sheet));
    }

    @GetMapping("/timesheets/{id}")
    public Map<String, Object> timesheet(@PathVariable Long id) {
        return ok(admin.timesheetDetail(user(), id));
    }

    @PutMapping("/timesheets/{id}")
    public Map<String, Object> updateTimesheet(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ok(work.timesheetView(work.saveTimesheet(user(), id, body)));
    }

    @DeleteMapping("/timesheets/{id}")
    public Map<String, Object> deleteTimesheet(@PathVariable Long id) {
        admin.deleteTimesheet(user(), id);
        return ok(Map.of("message", "已删除"));
    }

    @PostMapping("/timesheets/{id}/submit")
    public Map<String, Object> submit(@PathVariable Long id) {
        return ok(work.timesheetView(work.submit(user(), id)));
    }

    @PostMapping("/timesheets/{id}/withdraw")
    public Map<String, Object> withdraw(@PathVariable Long id) {
        return ok(work.timesheetView(workflow.withdraw(work.requireTimesheet(user(), id), user())));
    }

    @PostMapping("/timesheets/{id}/change-request")
    public Map<String, Object> change(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ok(work.timesheetView(work.changeRequest(user(), id, body)));
    }

    @PostMapping("/timesheets/{id}/attachments")
    public Map<String, Object> upload(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return ok(admin.upload(user(), id, file));
    }

    @GetMapping("/attachments/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long id) throws Exception {
        Attachment attachment = admin.requireAttachment(user(), id);
        byte[] bytes = admin.readAttachment(user(), id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + attachment.getFileName() + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(bytes);
    }

    @DeleteMapping("/attachments/{id}")
    public Map<String, Object> deleteAttachment(@PathVariable Long id) {
        admin.deleteAttachment(user(), id);
        return ok(Map.of("message", "已删除"));
    }

    @GetMapping("/attachments/limits")
    public Map<String, Object> limits() {
        return ok(admin.attachmentLimits(user()));
    }

    @GetMapping("/approvals/pending")
    public Map<String, Object> pending() {
        return ok(admin.pending(user()));
    }

    @GetMapping("/approvals/history")
    public Map<String, Object> approvalHistory() {
        return ok(admin.approvalHistory(user()));
    }

    @PostMapping("/timesheets/week")
    public Map<String, Object> week(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> saved = new java.util.ArrayList<>();
        boolean submit = Boolean.TRUE.equals(body.get("submit")) || "true".equals(String.valueOf(body.get("submit")));
        for (Object raw : ids(body.get("items"))) {
            @SuppressWarnings("unchecked")
            Map<String, Object> item = new LinkedHashMap<>((Map<String, Object>) raw);
            Long id = item.get("id") == null || item.get("id").toString().isBlank() ? null : Long.valueOf(item.get("id").toString());
            Timesheet sheet = work.saveTimesheet(user(), id, item);
            if (submit) sheet = work.submit(user(), sheet.getId());
            saved.add(work.timesheetView(sheet));
        }
        return ok(saved);
    }

    @PostMapping("/approvals/{id}/approve")
    public Map<String, Object> approve(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        Integer version = body == null || body.get("version") == null ? null : Integer.valueOf(body.get("version").toString());
        String comment = body == null ? null : str(body.get("comment"));
        return ok(work.timesheetView(workflow.approve(work.requireTimesheet(user(), id), user(), comment, version)));
    }

    @PostMapping("/approvals/{id}/reject")
    public Map<String, Object> reject(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Integer version = body.get("version") == null ? null : Integer.valueOf(body.get("version").toString());
        return ok(work.timesheetView(workflow.reject(work.requireTimesheet(user(), id), user(), str(body.get("reason")), version)));
    }

    @PostMapping("/approvals/batch-approve")
    public Map<String, Object> batchApprove(@RequestBody Map<String, Object> body) {
        permissions.assertCan(user(), "approval.batch");
        int done = 0;
        for (Object id : ids(body.get("ids"))) {
            workflow.approve(work.requireTimesheet(user(), Long.valueOf(id.toString())), user(), str(body.get("comment")), null);
            done++;
        }
        return ok(Map.of("processed", done));
    }

    @PostMapping("/approvals/batch-reject")
    public Map<String, Object> batchReject(@RequestBody Map<String, Object> body) {
        permissions.assertCan(user(), "approval.batch");
        int done = 0;
        for (Object id : ids(body.get("ids"))) {
            workflow.reject(work.requireTimesheet(user(), Long.valueOf(id.toString())), user(), str(body.get("reason")), null);
            done++;
        }
        return ok(Map.of("processed", done));
    }

    @GetMapping("/approval-flows")
    public Map<String, Object> flows() {
        return ok(admin.flows(user()));
    }

    @PostMapping("/approval-flows")
    public Map<String, Object> createFlow(@RequestBody Map<String, Object> body) {
        return ok(admin.saveFlow(user(), null, body));
    }

    @PutMapping("/approval-flows/{id}")
    public Map<String, Object> updateFlow(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ok(admin.saveFlow(user(), id, body));
    }

    @PostMapping("/approval-flows/{id}/enable")
    public Map<String, Object> enableFlow(@PathVariable Long id) {
        admin.setFlowStatus(user(), id, "active");
        return ok(Map.of("message", "已启用"));
    }

    @PostMapping("/approval-flows/{id}/disable")
    public Map<String, Object> disableFlow(@PathVariable Long id) {
        admin.setFlowStatus(user(), id, "disabled");
        return ok(Map.of("message", "已停用"));
    }

    @GetMapping("/approval-flows/{id}/versions")
    public Map<String, Object> flowVersions(@PathVariable Long id) {
        return ok(admin.flowVersions(user(), id));
    }

    @GetMapping("/me/notification-preferences")
    public Map<String, Object> prefs() {
        return ok(admin.preferences(user()));
    }

    @PutMapping("/me/notification-preferences")
    public Map<String, Object> savePrefs(@RequestBody List<Map<String, Object>> body) {
        return ok(admin.savePreferences(user(), body));
    }

    @GetMapping("/approval-flows/{id}/diagram")
    public Map<String, Object> diagram(@PathVariable Long id) {
        return ok(admin.diagram(user(), id));
    }

    @PutMapping("/approval-flows/{id}/diagram")
    public Map<String, Object> saveDiagram(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        body.put("definition", body.get("definition") == null ? body : body.get("definition"));
        return ok(admin.saveFlow(user(), id, body));
    }

    @PostMapping("/approval-flows/{id}/diagram/validate")
    public Map<String, Object> validate(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object definition = body.get("definition") == null ? body : body.get("definition");
        String text = definition instanceof String raw ? raw : com.timesheet.common.Jsons.write(definition);
        return ok(Map.of("errors", workflow.validateDiagram(text)));
    }

    @GetMapping("/todos")
    public Map<String, Object> todos(@RequestParam(required = false) String type) {
        return ok(admin.todos(user(), type));
    }

    @GetMapping("/todos/count")
    public Map<String, Object> todoCount() {
        return ok(admin.todoCount(user()));
    }

    @GetMapping("/statistics/by-user")
    public Map<String, Object> byUser(@RequestParam(required = false) String start_date, @RequestParam(required = false) String end_date,
                                      @RequestParam(defaultValue = "false") boolean include_pending,
                                      @RequestParam(required = false) String metric_scope, @RequestParam(required = false) Long user_id,
                                      @RequestParam(required = false) Long project_id, @RequestParam(required = false) Long department_id,
                                      @RequestParam(required = false) String status) {
        return ok(statistics("user", start_date, end_date, include_pending, metric_scope, user_id, project_id, department_id, status));
    }

    @GetMapping("/statistics/by-project")
    public Map<String, Object> byProject(@RequestParam(required = false) String start_date, @RequestParam(required = false) String end_date,
                                         @RequestParam(defaultValue = "false") boolean include_pending,
                                         @RequestParam(required = false) String metric_scope, @RequestParam(required = false) Long user_id,
                                         @RequestParam(required = false) Long project_id, @RequestParam(required = false) Long department_id,
                                         @RequestParam(required = false) String status) {
        return ok(statistics("project", start_date, end_date, include_pending, metric_scope, user_id, project_id, department_id, status));
    }

    @GetMapping("/statistics/by-department")
    public Map<String, Object> byDepartment(@RequestParam(required = false) String start_date, @RequestParam(required = false) String end_date,
                                            @RequestParam(defaultValue = "false") boolean include_pending,
                                            @RequestParam(required = false) String metric_scope, @RequestParam(required = false) Long user_id,
                                            @RequestParam(required = false) Long project_id, @RequestParam(required = false) Long department_id,
                                            @RequestParam(required = false) String status) {
        return ok(statistics("department", start_date, end_date, include_pending, metric_scope, user_id, project_id, department_id, status));
    }

    @GetMapping("/statistics/by-date")
    public Map<String, Object> byDate(@RequestParam(required = false) String start_date, @RequestParam(required = false) String end_date,
                                      @RequestParam(defaultValue = "false") boolean include_pending,
                                      @RequestParam(required = false) String metric_scope, @RequestParam(required = false) Long user_id,
                                      @RequestParam(required = false) Long project_id, @RequestParam(required = false) Long department_id,
                                      @RequestParam(required = false) String status) {
        return ok(statistics("date", start_date, end_date, include_pending, metric_scope, user_id, project_id, department_id, status));
    }

    private List<Map<String, Object>> statistics(String group, String start, String end, boolean includePending, String metricScope,
                                                 Long userId, Long projectId, Long departmentId, String status) {
        Map<String, Object> filters = new LinkedHashMap<>();
        if (userId != null) filters.put("user_id", userId);
        if (projectId != null) filters.put("project_id", projectId);
        if (departmentId != null) filters.put("department_id", departmentId);
        if (status != null && !status.isBlank()) filters.put("status", status);
        String metric = metricScope == null || metricScope.isBlank() ? (includePending ? "pending" : "approved") : metricScope;
        return admin.statistics(user(), group, metric, start, end, filters);
    }

    @GetMapping("/audit-logs")
    public Map<String, Object> auditLogs(@RequestParam(required = false) Integer page, @RequestParam(required = false) Integer page_size) {
        return page(admin.auditLogs(user()), page, page_size);
    }

    @GetMapping("/audit-logs/export")
    public ResponseEntity<byte[]> auditExport() {
        return file(admin.auditExport(user()), "audit-logs.csv", "text/csv");
    }

    @GetMapping("/usage-stats")
    public Map<String, Object> usage(@RequestParam(required = false) String start_date, @RequestParam(required = false) String end_date,
                                     @RequestParam(required = false) String client) {
        return ok(admin.usage(user(), start_date, end_date, client));
    }

    @GetMapping("/error-logs")
    public Map<String, Object> errors() {
        return ok(admin.errorLogs(user()));
    }

    @GetMapping("/error-logs/summary")
    public Map<String, Object> errorSummary() {
        return ok(admin.errorLogSummary(user()));
    }

    @GetMapping("/error-logs/{id}")
    public Map<String, Object> error(@PathVariable Long id) {
        return ok(admin.errorLog(user(), id));
    }

    @GetMapping("/monitor/current")
    public Map<String, Object> monitor() {
        return ok(admin.monitorCurrent(user()));
    }

    @GetMapping("/monitor/history")
    public Map<String, Object> history() {
        return ok(admin.monitorHistory(user()));
    }

    @GetMapping("/notifications")
    public Map<String, Object> notifications() {
        return ok(admin.notifications(user()));
    }

    @PostMapping("/notifications/{id}/read")
    public Map<String, Object> read(@PathVariable Long id) {
        admin.readNotification(user(), id);
        return ok(Map.of("message", "已读"));
    }

    @GetMapping("/notification-channels")
    public Map<String, Object> channels() {
        return ok(admin.channels(user()));
    }

    @PutMapping("/notification-channels/{id}")
    public Map<String, Object> updateChannel(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        admin.updateChannel(user(), id, body);
        return ok(Map.of("message", "已保存"));
    }

    @GetMapping("/notification-deliveries")
    public Map<String, Object> deliveries() {
        return ok(admin.deliveries(user()));
    }

    @GetMapping("/notification-deliveries/summary")
    public Map<String, Object> deliverySummary() {
        return ok(admin.deliverySummary(user()));
    }

    @PostMapping("/notification-deliveries/batch-retry")
    public Map<String, Object> batchRetry(@RequestBody Map<String, Object> body) {
        List<Long> ids = new java.util.ArrayList<>();
        Object raw = body.get("ids");
        if (raw instanceof List<?> list) {
            for (Object item : list) if (item != null) ids.add(Long.valueOf(item.toString()));
        }
        return ok(admin.retryDeliveries(user(), ids));
    }

    @PostMapping("/notification-deliveries/{id}/retry")
    public Map<String, Object> retry(@PathVariable Long id) {
        return ok(admin.retryDelivery(user(), id));
    }

    @GetMapping("/dashboards")
    public Map<String, Object> dashboards() {
        return ok(admin.dashboards(user()));
    }

    @PostMapping("/dashboards")
    public Map<String, Object> createDashboard(@RequestBody Map<String, Object> body) {
        return ok(admin.saveDashboard(user(), null, body));
    }

    @PutMapping("/dashboards/{id}")
    public Map<String, Object> updateDashboard(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ok(admin.saveDashboard(user(), id, body));
    }

    @GetMapping("/dashboards/{id}/data")
    public Map<String, Object> dashboardData(@PathVariable Long id) {
        return ok(admin.dashboardData(user(), id));
    }

    @DeleteMapping("/dashboards/{id}")
    public Map<String, Object> deleteDashboard(@PathVariable Long id) {
        admin.deleteDashboard(user(), id);
        return ok(Map.of("message", "已删除"));
    }

    @GetMapping("/reports")
    public Map<String, Object> reports() {
        return ok(admin.reports(user()));
    }

    @PostMapping("/reports")
    public Map<String, Object> createReport(@RequestBody Map<String, Object> body) {
        return ok(admin.saveReport(user(), null, body));
    }

    @PutMapping("/reports/{id}")
    public Map<String, Object> updateReport(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ok(admin.saveReport(user(), id, body));
    }

    @GetMapping("/reports/{id}/data")
    public Map<String, Object> reportData(@PathVariable Long id) {
        return ok(admin.reportData(user(), id));
    }

    @GetMapping("/storage-types")
    public Map<String, Object> storageTypes() {
        return ok(admin.storageTypes(user()));
    }

    @PostMapping("/storage-types")
    public Map<String, Object> createStorageType(@RequestBody Map<String, Object> body) {
        return ok(admin.saveStorageType(user(), null, body));
    }

    @PutMapping("/storage-types/{id}")
    public Map<String, Object> updateStorageType(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ok(admin.saveStorageType(user(), id, body));
    }

    @GetMapping("/storage-configs")
    public Map<String, Object> storageConfigs() {
        return ok(admin.storageConfigs(user()));
    }

    @PostMapping("/storage-configs")
    public Map<String, Object> createStorage(@RequestBody Map<String, Object> body) {
        return ok(admin.saveStorageConfig(user(), null, body));
    }

    @PutMapping("/storage-configs/{id}")
    public Map<String, Object> updateStorage(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ok(admin.saveStorageConfig(user(), id, body));
    }

    @PostMapping("/storage-configs/test")
    public Map<String, Object> testStorage(@RequestBody Map<String, Object> body) {
        return ok(admin.testStorage(user(), body));
    }

    @PostMapping("/storage-configs/{id}/activate")
    public Map<String, Object> activate(@PathVariable Long id) {
        admin.activateStorage(user(), id);
        return ok(Map.of("message", "已设为当前写入位置"));
    }

    @GetMapping("/settings/attachment-limits")
    public Map<String, Object> getLimits() {
        return ok(admin.attachmentLimits(user()));
    }

    @PutMapping("/settings/attachment-limits")
    public Map<String, Object> putLimits(@RequestBody Map<String, Object> body) {
        return ok(admin.saveAttachmentLimits(user(), body));
    }

    @GetMapping("/lists/{list}/import-template")
    public ResponseEntity<byte[]> template(@PathVariable String list) {
        return file(lists.template(list), list + "-template.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    }

    @PostMapping("/lists/{list}/import")
    public Map<String, Object> importFile(@PathVariable String list, @RequestParam("file") MultipartFile file) {
        return ok(lists.importFile(user(), list, file));
    }

    @GetMapping("/lists/{list}/import/{jobId}/errors")
    public ResponseEntity<byte[]> importErrors(@PathVariable String list, @PathVariable Long jobId) {
        return file(lists.errorFile(user(), list, jobId), "import-errors.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    }

    @GetMapping("/lists/{list}/export")
    public ResponseEntity<byte[]> export(@PathVariable String list) {
        if ("audit-logs".equals(list)) return auditExport();
        return file(lists.export(user(), list), list + ".xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    }

    @PostMapping("/lists/{list}/batch-update")
    public Map<String, Object> batchUpdate(@PathVariable String list, @RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        Map<String, Object> changes = body.get("changes") instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
        List<Long> ids = ids(body.get("ids")).stream().map(v -> Long.valueOf(v.toString())).toList();
        return ok(lists.batchUpdate(user(), list, ids, new LinkedHashMap<>(changes)));
    }

    @PostMapping("/lists/{list}/batch-delete")
    public Map<String, Object> batchDelete(@PathVariable String list, @RequestBody Map<String, Object> body) {
        List<Long> ids = ids(body.get("ids")).stream().map(v -> Long.valueOf(v.toString())).toList();
        boolean confirmed = Boolean.TRUE.equals(body.get("confirmed")) || "true".equals(String.valueOf(body.get("confirmed")));
        return ok(lists.batchDelete(user(), list, ids, confirmed));
    }

    private AppUser user() {
        AuthPrincipal principal = principal();
        if (principal.platform()) throw new ApiException("FORBIDDEN", "平台账号不能访问租户业务接口", 403);
        return auth.currentUser();
    }

    private void platform() {
        if (!principal().platform()) throw new ApiException("FORBIDDEN", "需要平台管理员登录", 403);
    }

    private AuthPrincipal principal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new ApiException("UNAUTHENTICATED", "未登录或登录已失效", 401);
        }
        return principal;
    }

    private Map<String, Object> ok(Object data) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("data", data);
        body.put("request_id", TenantContext.requestId());
        return body;
    }

    private Map<String, Object> page(List<Map<String, Object>> rows, Integer page, Integer size) {
        Map<String, Object> body = admin.page(rows, page, size);
        body.put("request_id", TenantContext.requestId());
        return body;
    }

    private ResponseEntity<byte[]> file(byte[] bytes, String name, String type) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                .contentType(MediaType.parseMediaType(type))
                .body(bytes);
    }

    private List<?> ids(Object raw) {
        return raw instanceof List<?> list ? list : List.of();
    }

    private String str(Object value) {
        return value == null ? "" : value.toString().trim();
    }
}
