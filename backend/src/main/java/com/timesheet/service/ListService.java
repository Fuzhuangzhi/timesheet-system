package com.timesheet.service;

import com.timesheet.common.ApiException;
import com.timesheet.domain.AppUser;
import com.timesheet.domain.Department;
import com.timesheet.domain.ImportJob;
import com.timesheet.domain.Project;
import com.timesheet.domain.Role;
import com.timesheet.domain.Timesheet;
import com.timesheet.domain.UserRole;
import com.timesheet.repo.AppUserRepository;
import com.timesheet.repo.DepartmentRepository;
import com.timesheet.repo.ImportJobRepository;
import com.timesheet.repo.ProjectRepository;
import com.timesheet.repo.RoleRepository;
import com.timesheet.repo.TimesheetRepository;
import com.timesheet.repo.UserRoleRepository;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ListService {
    private final ImportJobRepository jobs;
    private final AppUserRepository users;
    private final RoleRepository roles;
    private final UserRoleRepository userRoles;
    private final DepartmentRepository departments;
    private final ProjectRepository projects;
    private final TimesheetRepository timesheets;
    private final WorkService work;
    private final PermissionService permissions;
    private final AuditService audit;
    private final PasswordEncoder encoder;

    public ListService(ImportJobRepository jobs, AppUserRepository users, RoleRepository roles, UserRoleRepository userRoles,
                       DepartmentRepository departments, ProjectRepository projects, TimesheetRepository timesheets,
                       WorkService work, PermissionService permissions, AuditService audit, PasswordEncoder encoder) {
        this.jobs = jobs;
        this.users = users;
        this.roles = roles;
        this.userRoles = userRoles;
        this.departments = departments;
        this.projects = projects;
        this.timesheets = timesheets;
        this.work = work;
        this.permissions = permissions;
        this.audit = audit;
        this.encoder = encoder;
    }

    public byte[] template(String list) {
        List<String> headers = switch (list) {
            case "users" -> List.of("登录账号", "姓名", "昵称", "工号", "部门", "角色编码", "初始密码");
            case "projects" -> List.of("项目名称", "所属部门", "负责人账号", "成员账号", "开始时间", "结束时间", "状态");
            case "timesheets" -> List.of("填报人账号", "项目编号", "工作日期", "工时", "工作内容");
            case "roles" -> List.of("角色编码", "角色名称", "数据范围");
            case "departments" -> List.of("部门名称", "上级部门");
            default -> List.of("名称");
        };
        return workbook(List.of(headers));
    }

    // 不包外层事务：每行在各自的事务里写入，失败行抛出的异常不会把整个导入标记为回滚而返回 500
    public Map<String, Object> importFile(AppUser actor, String list, MultipartFile file) {
        if ("audit-logs".equals(list)) {
            audit.record("import_rejected", "audit", "audit_log", null, null, null, "failure", "拒绝导入操作记录", null);
            throw new ApiException("AUDIT_LOG_IMPORT_REJECTED", "操作记录只支持导出，不能导入", 403);
        }
        if (!permissions.can(actor, "import") && !permissions.can(actor, "user.manage") && !permissions.can(actor, "project.create")) {
            throw new ApiException("IMPORT_NOT_ALLOWED", "没有该列表的维护权限", 403);
        }
        List<Map<String, String>> rows = read(file);
        List<String[]> errors = new ArrayList<>();
        int success = 0;
        for (int i = 0; i < rows.size(); i++) {
            try {
                importRow(actor, list, rows.get(i));
                success++;
            } catch (ApiException ex) {
                errors.add(new String[]{String.valueOf(i + 2), ex.getMessage()});
            } catch (Exception ex) {
                errors.add(new String[]{String.valueOf(i + 2), "该行无法导入"});
            }
        }
        ImportJob job = new ImportJob();
        job.setTenantId(actor.getTenantId());
        job.setUserId(actor.getId());
        job.setListKey(list);
        job.setFileName(file.getOriginalFilename());
        job.setTotalRows(rows.size());
        job.setSuccessRows(success);
        job.setFailedRows(errors.size());
        job.setStatus("done");
        job.setCreatedBy(actor.getId());
        job.setUpdatedBy(actor.getId());
        jobs.save(job);
        if (!errors.isEmpty()) {
            try {
                Path dir = Path.of("data", "import-errors");
                Files.createDirectories(dir);
                Path path = dir.resolve(job.getId() + ".xlsx");
                List<List<String>> sheet = new ArrayList<>();
                sheet.add(List.of("行号", "原因"));
                for (String[] error : errors) sheet.add(List.of(error[0], error[1]));
                Files.write(path, workbook(sheet));
                job.setErrorFilePath(path.toAbsolutePath().toString());
                jobs.save(job);
            } catch (Exception e) {
                throw new ApiException("INTERNAL_ERROR", "错误详情文件生成失败", 500);
            }
        }
        audit.record("import", list, "import_job", job.getId(), null, Map.of("success", success, "failed", errors.size()), "success", null, null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("job_id", job.getId());
        result.put("total_rows", rows.size());
        result.put("success_rows", success);
        result.put("failed_rows", errors.size());
        result.put("has_errors", !errors.isEmpty());
        result.put("message", errors.isEmpty() ? "导入成功" : "导入未全部成功，请下载错误详情");
        return result;
    }

    public byte[] errorFile(AppUser actor, String list, Long jobId) {
        ImportJob job = jobs.findById(jobId).orElseThrow(() -> new ApiException("NOT_FOUND", "没有可下载的错误详情", 404));
        if (!actor.getId().equals(job.getUserId()) || !list.equals(job.getListKey()) || job.getErrorFilePath() == null) {
            throw new ApiException("NOT_FOUND", "没有可下载的错误详情", 404);
        }
        try {
            return Files.readAllBytes(Path.of(job.getErrorFilePath()));
        } catch (Exception e) {
            throw new ApiException("NOT_FOUND", "没有可下载的错误详情", 404);
        }
    }

    public byte[] export(AppUser actor, String list) {
        if (!permissions.can(actor, "export") && !permissions.can(actor, "user.manage")) {
            permissions.assertCan(actor, "export");
        }
        List<List<String>> rows = new ArrayList<>();
        if ("projects".equals(list)) {
            rows.add(List.of("项目编号", "项目名称", "状态", "开始时间", "结束时间"));
            for (Project project : work.visibleProjects(actor)) {
                rows.add(List.of(project.getCode(), project.getName(), project.getStatus(),
                        project.getStartDate() == null ? "" : project.getStartDate().toString(),
                        project.getEndDate() == null ? "" : project.getEndDate().toString()));
            }
        } else if ("timesheets".equals(list)) {
            rows.add(List.of("日期", "工时", "状态", "项目"));
            timesheets.findAll().stream()
                    .filter(sheet -> actor.getTenantId().equals(sheet.getTenantId()) && permissions.canViewTimesheet(actor, sheet))
                    .forEach(sheet -> rows.add(List.of(String.valueOf(sheet.getWorkDate()), String.valueOf(sheet.getHours()), sheet.getStatus(), String.valueOf(sheet.getProjectId()))));
        } else if ("users".equals(list)) {
            permissions.assertCan(actor, "user.manage");
            rows.add(List.of("登录账号", "姓名", "昵称", "状态"));
            users.findAll().stream().filter(u -> actor.getTenantId().equals(u.getTenantId()))
                    .forEach(u -> rows.add(List.of(u.getLoginName(), u.getName(), u.getNickname() == null ? "" : u.getNickname(), u.getStatus())));
        } else if ("audit-logs".equals(list)) {
            permissions.assertCan(actor, "audit.view");
            rows.add(List.of("操作", "模块", "结果"));
            // filled by controller if needed
        } else {
            rows.add(List.of("说明"));
            rows.add(List.of("当前列表导出"));
        }
        audit.ok("export", list, list, null);
        return workbook(rows);
    }

    @Transactional
    public Map<String, Object> batchUpdate(AppUser actor, String list, List<Long> ids, Map<String, Object> changes) {
        rejectAudit(list, "batch_rejected", "操作记录只支持导出，不能批量修改");
        changes.remove("code");
        changes.remove("password");
        int processed = 0;
        int skipped = 0;
        for (Long id : ids) {
            if (!canTouch(actor, list, id)) { skipped++; continue; }
            try {
                apply(actor, list, id, changes);
                processed++;
                audit.ok("batch_update", list, list, id);
            } catch (ApiException ex) {
                skipped++;
            }
        }
        return Map.of("processed", processed, "unprocessed", skipped);
    }

    public Map<String, Object> batchDeletePreview(AppUser actor, String list, List<Long> ids) {
        rejectAudit(list, "batch_rejected", "操作记录只支持导出，不能批量删除");
        List<Map<String, Object>> items = new ArrayList<>();
        for (Long id : ids) {
            if (!canTouch(actor, list, id)) continue;
            items.add(Map.of("id", id, "label", labelOf(list, id)));
        }
        return Map.of("items", items);
    }

    private String labelOf(String list, Long id) {
        if ("projects".equals(list)) return projects.findById(id).map(Project::getName).orElse(String.valueOf(id));
        if ("users".equals(list)) return users.findById(id).map(AppUser::getLoginName).orElse(String.valueOf(id));
        if ("timesheets".equals(list)) {
            return timesheets.findById(id).map(s -> String.valueOf(s.getWorkDate()) + " " + s.getHours() + " 小时").orElse(String.valueOf(id));
        }
        return String.valueOf(id);
    }

    @Transactional
    public Map<String, Object> batchDelete(AppUser actor, String list, List<Long> ids, boolean confirmed) {
        rejectAudit(list, "batch_rejected", "操作记录只支持导出，不能批量删除");
        if (!confirmed) throw new ApiException("BATCH_CONFIRM_REQUIRED", "批量删除前需要确认", 422);
        int processed = 0;
        int skipped = 0;
        List<Map<String, Object>> items = new ArrayList<>();
        for (Long id : ids) {
            if (!canTouch(actor, list, id)) { skipped++; continue; }
            try {
                String label = deleteOne(actor, list, id);
                processed++;
                items.add(Map.of("id", id, "label", label));
                audit.ok("batch_delete", list, list, id);
            } catch (ApiException ex) {
                skipped++;
            }
        }
        return Map.of("processed", processed, "unprocessed", skipped, "items", items);
    }

    private void rejectAudit(String list, String action, String message) {
        if ("audit-logs".equals(list)) {
            audit.record(action, "audit", "audit_log", null, null, null, "failure", message, null);
            throw new ApiException("AUDIT_LOG_BATCH_REJECTED", message, 403);
        }
    }

    private boolean canTouch(AppUser actor, String list, Long id) {
        return switch (list) {
            case "projects" -> permissions.can(actor, "project.update")
                    && projects.findById(id).filter(p -> actor.getTenantId().equals(p.getTenantId()) && permissions.projectInScope(actor, p)).isPresent();
            case "timesheets" -> timesheets.findById(id).filter(s -> actor.getTenantId().equals(s.getTenantId()) && permissions.canViewTimesheet(actor, s)).isPresent();
            case "users" -> permissions.can(actor, "user.manage") && users.findById(id).filter(u -> actor.getTenantId().equals(u.getTenantId())).isPresent();
            case "roles" -> permissions.can(actor, "role.manage") && roles.findById(id).filter(r -> actor.getTenantId().equals(r.getTenantId())).isPresent();
            default -> false;
        };
    }

    private void apply(AppUser actor, String list, Long id, Map<String, Object> changes) {
        if ("projects".equals(list)) {
            Project project = work.requireProject(actor, id);
            if (changes.get("name") != null) project.setName(changes.get("name").toString());
            if (changes.get("status") != null) project.setStatus(changes.get("status").toString());
            project.setUpdatedBy(actor.getId());
            projects.save(project);
            return;
        }
        if ("timesheets".equals(list)) {
            Timesheet sheet = work.requireTimesheet(actor, id);
            if (!List.of("draft", "rejected").contains(sheet.getStatus())) {
                throw new ApiException("INVALID_STATE", "审批中或已通过的工时不能直接批量修改", 409);
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("user_id", sheet.getUserId());
            body.put("project_id", changes.getOrDefault("project_id", sheet.getProjectId()));
            body.put("work_date", changes.getOrDefault("work_date", sheet.getWorkDate().toString()));
            body.put("hours", changes.getOrDefault("hours", sheet.getHours()));
            body.put("description", changes.getOrDefault("description", sheet.getDescription()));
            work.saveTimesheet(actor, id, body);
            return;
        }
        if ("users".equals(list)) {
            AppUser user = users.findById(id).orElseThrow();
            if (changes.get("name") != null) user.setName(changes.get("name").toString());
            if (changes.get("nickname") != null) user.setNickname(changes.get("nickname").toString());
            if (changes.get("status") != null) user.setStatus(changes.get("status").toString());
            user.setUpdatedBy(actor.getId());
            users.save(user);
            return;
        }
        throw new ApiException("BATCH_ITEM_REJECTED", "该列表不支持批量修改这些字段", 422);
    }

    private String deleteOne(AppUser actor, String list, Long id) {
        if ("projects".equals(list)) {
            Project project = work.requireProject(actor, id);
            boolean used = timesheets.findAll().stream().anyMatch(s -> id.equals(s.getProjectId()));
            if (used) throw new ApiException("INVALID_STATE", "已有工时的项目不能删除", 409);
            projects.delete(project);
            return project.getName();
        }
        if ("timesheets".equals(list)) {
            Timesheet sheet = work.requireTimesheet(actor, id);
            if (!"draft".equals(sheet.getStatus())) throw new ApiException("INVALID_STATE", "只能删除草稿", 409);
            timesheets.delete(sheet);
            return String.valueOf(id);
        }
        if ("users".equals(list)) {
            AppUser user = users.findById(id).orElseThrow();
            if (permissions.adminCapable(user) && permissions.adminCount(actor.getTenantId()) <= 1) {
                throw new ApiException("LAST_ADMIN_PROTECTED", "不能停用最后一个管理员", 409);
            }
            user.setStatus("disabled");
            users.save(user);
            return user.getLoginName();
        }
        throw new ApiException("BATCH_ITEM_REJECTED", "该列表不支持删除", 422);
    }

    private void importRow(AppUser actor, String list, Map<String, String> row) {
        switch (list) {
            case "users" -> importUser(actor, row);
            case "projects" -> importProject(actor, row);
            case "timesheets" -> importTimesheet(actor, row);
            case "roles" -> importRole(actor, row);
            case "departments" -> importDepartment(actor, row);
            default -> throw new ApiException("IMPORT_ROW_INVALID", "该列表由系统产生，不能通过导入新增", 422);
        }
    }

    private void importUser(AppUser actor, Map<String, String> row) {
        permissions.assertCan(actor, "user.manage");
        String login = row.getOrDefault("登录账号", "").trim();
        String name = row.getOrDefault("姓名", "").trim();
        if (login.isBlank() || name.isBlank()) throw new ApiException("IMPORT_ROW_INVALID", "登录账号和姓名必填", 422);
        boolean exists = users.findAll().stream().anyMatch(u -> actor.getTenantId().equals(u.getTenantId()) && login.equals(u.getLoginName()));
        if (exists) throw new ApiException("IMPORT_ROW_INVALID", "登录账号已存在", 422);
        Department dept = departments.findAll().stream()
                .filter(d -> actor.getTenantId().equals(d.getTenantId()) && row.getOrDefault("部门", "").equals(d.getName()))
                .findFirst().orElse(null);
        AppUser user = new AppUser();
        user.setTenantId(actor.getTenantId());
        user.setLoginName(login);
        user.setName(name);
        user.setNickname(row.getOrDefault("昵称", name));
        user.setEmployeeNo(row.get("工号"));
        user.setDepartmentId(dept == null ? null : dept.getId());
        String password = row.getOrDefault("初始密码", "");
        user.setPassword(encoder.encode(password.isBlank() ? "User@1234" : password));
        user.setStatus("active");
        user.setMustChangePassword(true);
        user.setLocked(false);
        user.setFailedLoginCount(0);
        user.setSessionVersion(1);
        user.setCreatedBy(actor.getId());
        user.setUpdatedBy(actor.getId());
        users.save(user);
        String codes = row.getOrDefault("角色编码", "technician");
        for (String code : codes.split(",")) {
            roles.findAll().stream()
                    .filter(r -> actor.getTenantId().equals(r.getTenantId()) && code.trim().equals(r.getCode()))
                    .findFirst()
                    .ifPresent(role -> {
                        UserRole link = new UserRole();
                        link.setTenantId(actor.getTenantId());
                        link.setUserId(user.getId());
                        link.setRoleId(role.getId());
                        userRoles.save(link);
                    });
        }
    }

    private java.time.LocalDate importDate(String text, String label) {
        if (text == null) return null;
        try {
            return java.time.LocalDate.parse(text.trim().replace('/', '-').substring(0, Math.min(10, text.trim().length())));
        } catch (RuntimeException ex) {
            throw new ApiException("IMPORT_ROW_INVALID", label + "格式不正确，应为 YYYY-MM-DD", 422);
        }
    }

    private void importProject(AppUser actor, Map<String, String> row) {
        permissions.assertCan(actor, "project.create");
        String name = row.getOrDefault("项目名称", "").trim();
        if (name.isBlank()) throw new ApiException("IMPORT_ROW_INVALID", "项目名称必填", 422);
        String deptName = row.getOrDefault("所属部门", "").trim();
        Department dept = deptName.isEmpty() ? null : departments.findAll().stream()
                .filter(d -> actor.getTenantId().equals(d.getTenantId()) && deptName.equals(d.getName()))
                .findFirst().orElseThrow(() -> new ApiException("IMPORT_ROW_INVALID", "所属部门不存在：" + deptName, 422));
        List<Long> managerIds = new ArrayList<>();
        for (String login : row.getOrDefault("负责人账号", "").split(",")) {
            users.findAll().stream()
                    .filter(u -> actor.getTenantId().equals(u.getTenantId()) && login.trim().equals(u.getLoginName()) && "active".equals(u.getStatus()))
                    .findFirst().ifPresent(u -> managerIds.add(u.getId()));
        }
        if (managerIds.isEmpty()) throw new ApiException("IMPORT_ROW_INVALID", "至少选择一位启用的项目负责人", 422);
        if (!permissions.projectWouldStay(actor, dept == null ? null : dept.getId(), managerIds)) {
            throw new ApiException("IMPORT_ROW_INVALID", "项目超出数据范围", 422);
        }
        List<Long> memberIds = new ArrayList<>();
        for (String login : row.getOrDefault("成员账号", "").split(",")) {
            users.findAll().stream()
                    .filter(u -> actor.getTenantId().equals(u.getTenantId()) && login.trim().equals(u.getLoginName()))
                    .findFirst().ifPresent(u -> memberIds.add(u.getId()));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        body.put("department_id", dept == null ? null : dept.getId());
        body.put("manager_ids", managerIds);
        body.put("member_ids", memberIds);
        String startText = blankToNull(row.get("开始时间"));
        String endText = blankToNull(row.get("结束时间"));
        java.time.LocalDate start = importDate(startText, "开始时间");
        java.time.LocalDate end = importDate(endText, "结束时间");
        if (start != null && end != null && end.isBefore(start)) {
            throw new ApiException("IMPORT_ROW_INVALID", "结束时间不能早于开始时间", 422);
        }
        body.put("start_date", start == null ? null : start.toString());
        body.put("end_date", end == null ? null : end.toString());
        body.put("status", "已关闭".equals(row.get("状态")) ? "closed" : "active");
        work.saveProject(actor, null, body);
    }

    private void importTimesheet(AppUser actor, Map<String, String> row) {
        String login = row.getOrDefault("填报人账号", actor.getLoginName()).trim();
        AppUser target = users.findAll().stream()
                .filter(u -> actor.getTenantId().equals(u.getTenantId()) && login.equals(u.getLoginName()))
                .findFirst().orElseThrow(() -> new ApiException("IMPORT_ROW_INVALID", "填报人不存在", 422));
        Project project = projects.findAll().stream()
                .filter(p -> actor.getTenantId().equals(p.getTenantId()) && row.getOrDefault("项目编号", "").equals(p.getCode()))
                .findFirst().orElseThrow(() -> new ApiException("IMPORT_ROW_INVALID", "必须关联已有项目", 422));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("user_id", target.getId());
        body.put("project_id", project.getId());
        body.put("work_date", row.get("工作日期"));
        body.put("hours", row.get("工时"));
        body.put("description", row.get("工作内容"));
        work.saveTimesheet(actor, null, body);
    }

    private void importRole(AppUser actor, Map<String, String> row) {
        permissions.assertCan(actor, "role.manage");
        String code = row.getOrDefault("角色编码", "").trim();
        String name = row.getOrDefault("角色名称", "").trim();
        if (code.isBlank() || name.isBlank()) throw new ApiException("IMPORT_ROW_INVALID", "角色编码和名称必填", 422);
        boolean exists = roles.findAll().stream().anyMatch(r -> actor.getTenantId().equals(r.getTenantId()) && code.equals(r.getCode()));
        if (exists) throw new ApiException("IMPORT_ROW_INVALID", "角色编码已存在", 422);
        Role role = new Role();
        role.setTenantId(actor.getTenantId());
        role.setCode(code);
        role.setName(name);
        role.setBuiltin(false);
        role.setStatus("active");
        role.setDataScope(row.getOrDefault("数据范围", "self"));
        role.setPermissions("[\"todo.view\"]");
        role.setMenus("[\"todos\"]");
        role.setCreatedBy(actor.getId());
        role.setUpdatedBy(actor.getId());
        roles.save(role);
    }

    private void importDepartment(AppUser actor, Map<String, String> row) {
        permissions.assertCan(actor, "department.manage");
        String name = row.getOrDefault("部门名称", "").trim();
        if (name.isBlank()) throw new ApiException("IMPORT_ROW_INVALID", "部门名称必填", 422);
        Department parent = null;
        String parentName = row.getOrDefault("上级部门", "").trim();
        if (!parentName.isBlank()) {
            parent = departments.findAll().stream()
                    .filter(d -> actor.getTenantId().equals(d.getTenantId()) && parentName.equals(d.getName()))
                    .findFirst().orElseThrow(() -> new ApiException("IMPORT_ROW_INVALID", "上级部门不存在", 422));
        }
        Department dept = new Department();
        dept.setTenantId(actor.getTenantId());
        dept.setName(name);
        dept.setParentId(parent == null ? null : parent.getId());
        dept.setCreatedBy(actor.getId());
        dept.setUpdatedBy(actor.getId());
        departments.save(dept);
        dept.setPath((parent == null ? "/" : parent.getPath()) + dept.getId() + "/");
        departments.save(dept);
    }

    private List<Map<String, String>> read(MultipartFile file) {
        try (Workbook workbook = new XSSFWorkbook(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            Row header = sheet.getRow(0);
            if (header == null) throw new ApiException("IMPORT_FILE_INVALID", "导入文件没有表头", 422);
            List<String> headers = new ArrayList<>();
            header.forEach(cell -> headers.add(formatter.formatCellValue(cell).trim()));
            List<Map<String, String>> rows = new ArrayList<>();
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                Map<String, String> map = new LinkedHashMap<>();
                boolean empty = true;
                for (int c = 0; c < headers.size(); c++) {
                    String value = formatter.formatCellValue(row.getCell(c)).trim();
                    if (!value.isBlank()) empty = false;
                    map.put(headers.get(c), value);
                }
                if (!empty) rows.add(map);
            }
            return rows;
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException("IMPORT_FILE_INVALID", "无法读取导入文件", 422);
        }
    }

    private byte[] workbook(List<List<String>> rows) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("data");
            for (int i = 0; i < rows.size(); i++) {
                Row row = sheet.createRow(i);
                List<String> cols = rows.get(i);
                for (int c = 0; c < cols.size(); c++) row.createCell(c).setCellValue(cols.get(c) == null ? "" : cols.get(c));
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new ApiException("INTERNAL_ERROR", "生成 Excel 失败", 500);
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
