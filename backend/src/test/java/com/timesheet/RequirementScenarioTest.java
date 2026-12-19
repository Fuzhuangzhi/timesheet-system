package com.timesheet;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RequirementScenarioTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void loginRequiresTenantAndRejectsWrongPassword() throws Exception {
        MvcResult missing = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login_name\":\"lina\",\"password\":\"Admin@123\"}"))
                .andExpect(status().is4xxClientError()).andReturn();
        assertTrue(message(missing).contains("租户"));

        MvcResult wrong = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenant_code\":\"demo\",\"login_name\":\"lina\",\"password\":\"bad\"}"))
                .andExpect(status().isUnauthorized()).andReturn();
        assertEquals("用户名或密码错误", message(wrong));

        String demo = login("demo", "admin", "Admin@123");
        String other = login("other", "admin", "Admin@123");
        assertFalse(demo.equals(other));
    }

    @Test
    void timesheetValidationsRejectInvalidHoursAndMissingProject() throws Exception {
        String lina = login("demo", "lina", "Admin@123");
        MvcResult noProject = postJson("/api/v1/timesheets", lina, "{\"work_date\":\"2026-04-01\",\"hours\":2}");
        assertEquals(422, noProject.getResponse().getStatus());
        assertTrue(message(noProject).contains("项目"));

        MvcResult zero = postJson("/api/v1/timesheets", lina, "{\"project_id\":1,\"work_date\":\"2026-04-01\",\"hours\":0}");
        assertEquals(422, zero.getResponse().getStatus());
        assertTrue(message(zero).contains("大于 0"));

        MvcResult over = postJson("/api/v1/timesheets", lina, "{\"project_id\":1,\"work_date\":\"2026-04-01\",\"hours\":24.5}");
        assertEquals(422, over.getResponse().getStatus());
        assertTrue(message(over).contains("24"));

        MvcResult half = postJson("/api/v1/timesheets", lina,
                "{\"project_id\":1,\"work_date\":\"2026-04-02\",\"hours\":0.5,\"description\":\"半天\"}");
        assertEquals(200, half.getResponse().getStatus());

        postJson("/api/v1/timesheets", lina, "{\"project_id\":1,\"work_date\":\"2026-04-03\",\"hours\":20}");
        MvcResult daily = postJson("/api/v1/timesheets", lina, "{\"project_id\":1,\"work_date\":\"2026-04-03\",\"hours\":5}");
        assertEquals(422, daily.getResponse().getStatus());
        assertTrue(message(daily).contains("24"));
    }

    @Test
    void rejectedHoursDoNotCountTowardDailyLimitAndPendingCannotBeEdited() throws Exception {
        String lina = login("demo", "lina", "Admin@123");
        String chen = login("demo", "chenchen", "Admin@123");
        long id = idOf(postJson("/api/v1/timesheets", lina,
                "{\"project_id\":1,\"work_date\":\"2026-04-04\",\"hours\":8,\"description\":\"待驳回\"}"));
        mvc.perform(post("/api/v1/timesheets/" + id + "/submit").header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk());

        MvcResult editPending = mvc.perform(put("/api/v1/timesheets/" + id)
                        .header("Authorization", "Bearer " + lina)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"project_id\":1,\"work_date\":\"2026-04-04\",\"hours\":7}"))
                .andReturn();
        assertEquals(409, editPending.getResponse().getStatus());

        MvcResult noReason = postJson("/api/v1/approvals/" + id + "/reject", chen, "{\"reason\":\"\"}");
        assertEquals(422, noReason.getResponse().getStatus());
        assertTrue(message(noReason).contains("原因"));

        postJson("/api/v1/approvals/" + id + "/reject", chen, "{\"reason\":\"内容不完整\"}");
        MvcResult again = postJson("/api/v1/timesheets", lina,
                "{\"project_id\":1,\"work_date\":\"2026-04-04\",\"hours\":24,\"description\":\"驳回后重填\"}");
        assertEquals(200, again.getResponse().getStatus());
    }

    @Test
    void approvalWithdrawChangeRequestAndSelfApproval() throws Exception {
        String lina = login("demo", "lina", "Admin@123");
        String chen = login("demo", "chenchen", "Admin@123");
        String head = login("demo", "liujingli", "Admin@123");
        long id = idOf(postJson("/api/v1/timesheets", lina,
                "{\"project_id\":1,\"work_date\":\"2026-04-05\",\"hours\":2,\"description\":\"撤回\"}"));
        mvc.perform(post("/api/v1/timesheets/" + id + "/submit").header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk());
        MvcResult withdrawn = mvc.perform(post("/api/v1/timesheets/" + id + "/withdraw")
                        .header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk()).andReturn();
        assertEquals("draft", data(withdrawn).path("status").asText());

        mvc.perform(post("/api/v1/timesheets/" + id + "/submit").header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk());
        MvcResult self = postJson("/api/v1/approvals/" + id + "/approve", lina, "{\"comment\":\"自己批\"}");
        assertEquals(403, self.getResponse().getStatus());

        postJson("/api/v1/approvals/" + id + "/approve", chen, "{\"comment\":\"同意\"}");
        MvcResult approved = postJson("/api/v1/approvals/" + id + "/approve", head, "{\"comment\":\"同意\"}");
        assertEquals("approved", data(approved).path("status").asText());

        MvcResult noReason = postJson("/api/v1/timesheets/" + id + "/change-request", lina,
                "{\"hours\":3,\"reason\":\"\"}");
        assertEquals(422, noReason.getResponse().getStatus());
        MvcResult changed = postJson("/api/v1/timesheets/" + id + "/change-request", lina,
                "{\"hours\":3,\"description\":\"更正\",\"reason\":\"工时填错\"}");
        assertEquals(200, changed.getResponse().getStatus());
        assertEquals("pending", data(changed).path("status").asText());
    }

    @Test
    void projectCodeManagersDatesAndClosedProjectRules() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        String lina = login("demo", "lina", "Admin@123");
        long chenId = userId(login("demo", "chenchen", "Admin@123"));
        long linaId = userId(lina);

        MvcResult noManager = postJson("/api/v1/projects", admin,
                "{\"name\":\"无负责人\",\"department_id\":2,\"manager_ids\":[],\"start_date\":\"2026-05-01\",\"end_date\":\"2026-05-02\"}");
        assertEquals(422, noManager.getResponse().getStatus());

        MvcResult badDate = postJson("/api/v1/projects", admin,
                "{\"name\":\"日期错误\",\"department_id\":2,\"manager_ids\":[" + chenId + "],\"start_date\":\"2026-05-10\",\"end_date\":\"2026-05-01\"}");
        assertEquals(422, badDate.getResponse().getStatus());
        assertTrue(message(badDate).contains("结束时间"));

        MvcResult created = postJson("/api/v1/projects", admin, """
                {"name":"校验项目","code":"HACK","department_id":2,"manager_ids":[%d,%d],"member_ids":[%d],
                 "start_date":"2026-05-01","end_date":"2026-05-31"}
                """.formatted(chenId, linaId, linaId));
        JsonNode project = data(created);
        assertTrue(project.path("code").asText().startsWith("PRJ-"));
        assertFalse("HACK".equals(project.path("code").asText()));
        assertEquals(2, project.path("managers").size());
        assertTrue(project.path("managers").get(0).path("display").asText().contains("/"));
        long projectId = project.path("id").asLong();
        String code = project.path("code").asText();

        MvcResult updated = mvc.perform(put("/api/v1/projects/" + projectId)
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"校验项目改名\",\"code\":\"CHANGED\",\"department_id\":2,\"manager_ids\":[" + chenId + "],\"member_ids\":[" + linaId + "],\"start_date\":\"2026-05-01\",\"end_date\":\"2026-06-01\"}"))
                .andExpect(status().isOk()).andReturn();
        assertEquals(code, data(updated).path("code").asText());

        mvc.perform(post("/api/v1/projects/" + projectId + "/close").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
        MvcResult closed = postJson("/api/v1/timesheets", lina,
                "{\"project_id\":" + projectId + ",\"work_date\":\"2026-05-06\",\"hours\":1}");
        assertEquals(422, closed.getResponse().getStatus());

        mvc.perform(post("/api/v1/projects/" + projectId + "/reopen").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
        MvcResult reopened = postJson("/api/v1/timesheets", lina,
                "{\"project_id\":" + projectId + ",\"work_date\":\"2026-05-06\",\"hours\":1,\"description\":\"重开后填报\"}");
        assertEquals(200, reopened.getResponse().getStatus());
    }

    @Test
    void dataScopeAndTenantIsolation() throws Exception {
        String lina = login("demo", "lina", "Admin@123");
        String chen = login("demo", "chenchen", "Admin@123");
        String other = login("other", "admin", "Admin@123");
        long sheetId = idOf(postJson("/api/v1/timesheets", lina,
                "{\"project_id\":1,\"work_date\":\"2026-04-06\",\"hours\":1,\"description\":\"范围\"}"));

        MvcResult otherRead = mvc.perform(get("/api/v1/timesheets/" + sheetId).header("Authorization", "Bearer " + other))
                .andReturn();
        assertTrue(otherRead.getResponse().getStatus() == 403 || otherRead.getResponse().getStatus() == 404);

        JsonNode chenSheets = mapper.readTree(mvc.perform(get("/api/v1/timesheets?page_size=100")
                        .header("Authorization", "Bearer " + chen))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        boolean seen = false;
        for (JsonNode row : chenSheets) if (row.path("id").asLong() == sheetId) seen = true;
        assertTrue(seen);

        MvcResult linaUsers = mvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + lina)).andReturn();
        assertEquals(403, linaUsers.getResponse().getStatus());

        MvcResult tenantApi = mvc.perform(get("/api/v1/platform/tenants").header("Authorization", "Bearer " + lina)).andReturn();
        assertEquals(403, tenantApi.getResponse().getStatus());
    }

    @Test
    void userRolePasswordAndLastAdminRules() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        MvcResult duplicate = postJson("/api/v1/admin/users", admin,
                "{\"login_name\":\"lina\",\"name\":\"重复\",\"nickname\":\"重复\",\"role_ids\":[]}");
        assertEquals(409, duplicate.getResponse().getStatus());
        assertTrue(message(duplicate).contains("已存在"));

        JsonNode roles = mapper.readTree(mvc.perform(get("/api/v1/roles").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        List<String> codes = new ArrayList<>();
        long techRole = 0;
        long pmRole = 0;
        long usedRole = 0;
        for (JsonNode role : roles) {
            codes.add(role.path("code").asText());
            if ("technician".equals(role.path("code").asText())) techRole = role.path("id").asLong();
            if ("project_manager".equals(role.path("code").asText())) pmRole = role.path("id").asLong();
            if ("system_admin".equals(role.path("code").asText())) usedRole = role.path("id").asLong();
        }
        assertTrue(codes.containsAll(List.of("system_admin", "department_head", "project_manager", "technician", "management")));

        MvcResult created = postJson("/api/v1/admin/users", admin, """
                {"login_name":"tester01","name":"测试员","nickname":"小测","employee_no":"T01","department_id":2,
                 "password":"User@1234","role_ids":[%d,%d]}
                """.formatted(techRole, pmRole));
        assertEquals(200, created.getResponse().getStatus());
        assertEquals(2, data(created).path("role_ids").size());

        MvcResult used = mvc.perform(delete("/api/v1/roles/" + usedRole).header("Authorization", "Bearer " + admin)).andReturn();
        assertEquals(409, used.getResponse().getStatus());

        String tester = login("demo", "tester01", "User@1234");
        MvcResult mismatch = postJson("/api/v1/me/password", tester,
                "{\"old_password\":\"User@1234\",\"new_password\":\"Next@1234\",\"confirm_password\":\"Next@9999\"}");
        assertEquals(422, mismatch.getResponse().getStatus());
        assertTrue(message(mismatch).contains("不一致"));

        MvcResult wrongOld = postJson("/api/v1/me/password", tester,
                "{\"old_password\":\"bad\",\"new_password\":\"Next@1234\",\"confirm_password\":\"Next@1234\"}");
        assertTrue(message(wrongOld).contains("原密码"));

        MvcResult weak = postJson("/api/v1/me/password", tester,
                "{\"old_password\":\"User@1234\",\"new_password\":\"short\",\"confirm_password\":\"short\"}");
        assertEquals(422, weak.getResponse().getStatus());

        postJson("/api/v1/me/password", tester,
                "{\"old_password\":\"User@1234\",\"new_password\":\"Next@1234\",\"confirm_password\":\"Next@1234\"}");
        MvcResult stale = mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + tester)).andReturn();
        assertEquals(401, stale.getResponse().getStatus());

        long adminId = userId(admin);
        MvcResult lastAdmin = mvc.perform(post("/api/v1/admin/users/" + adminId + "/disable")
                        .header("Authorization", "Bearer " + admin))
                .andReturn();
        assertEquals(409, lastAdmin.getResponse().getStatus());
    }

    @Test
    void disabledUserAndDisabledTenantCannotLogin() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        MvcResult created = postJson("/api/v1/admin/users", admin,
                "{\"login_name\":\"disabled01\",\"name\":\"停用员\",\"nickname\":\"停用\",\"password\":\"User@1234\",\"role_ids\":[]}");
        long id = data(created).path("id").asLong();
        mvc.perform(post("/api/v1/admin/users/" + id + "/disable").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
        MvcResult disabled = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenant_code\":\"demo\",\"login_name\":\"disabled01\",\"password\":\"User@1234\"}"))
                .andReturn();
        assertEquals(403, disabled.getResponse().getStatus());
        assertTrue(message(disabled).contains("停用"));

        String platform = platformLogin();
        MvcResult tenant = postJson("/api/v1/platform/tenants", platform,
                "{\"code\":\"hold\",\"name\":\"停用租户\",\"admin_login\":\"admin\",\"admin_password\":\"Admin@123\"}");
        long tenantId = data(tenant).path("id").asLong();
        mvc.perform(post("/api/v1/platform/tenants/" + tenantId + "/disable").header("Authorization", "Bearer " + platform))
                .andExpect(status().isOk());
        MvcResult blocked = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenant_code\":\"hold\",\"login_name\":\"admin\",\"password\":\"Admin@123\"}"))
                .andReturn();
        assertEquals(403, blocked.getResponse().getStatus());
        assertTrue(message(blocked).contains("租户"));
    }

    @Test
    void auditLogsRejectMutationAndListsKeepAuditFields() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        JsonNode logs = mapper.readTree(mvc.perform(get("/api/v1/audit-logs?page_size=100")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertTrue(logs.size() > 0);
        assertTrue(logs.get(0).has("created_by_name") || logs.get(0).has("operator_name"));
        assertTrue(logs.get(0).has("created_at"));
        assertTrue(logs.get(0).has("updated_at"));

        mvc.perform(post("/api/v1/lists/audit-logs/batch-delete")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[1],\"confirmed\":true}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/lists/audit-logs/batch-update")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[1],\"changes\":{\"action\":\"hack\"}}"))
                .andExpect(status().isForbidden());

        MvcResult exported = mvc.perform(get("/api/v1/lists/users/export").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn();
        String text = new String(exported.getResponse().getContentAsByteArray(), StandardCharsets.ISO_8859_1);
        assertFalse(text.contains("Admin@123"));
    }

    @Test
    void importErrorsStayOutOfPageResponseAndBatchSkipsUnauthorized() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        String lina = login("demo", "lina", "Admin@123");
        byte[] workbook = sheet(List.of("填报人账号", "项目编号", "工作日期", "工时", "工作内容"),
                List.of("lina", "NO-SUCH", "2026-04-07", "2", "坏项目"));
        MockMultipartFile file = new MockMultipartFile("file", "timesheets.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", workbook);
        MvcResult imported = mvc.perform(multipart("/api/v1/lists/timesheets/import").file(file)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn();
        String body = imported.getResponse().getContentAsString();
        assertTrue(mapper.readTree(body).path("data").path("has_errors").asBoolean());
        assertFalse(body.contains("必须关联已有项目"));
        long jobId = mapper.readTree(body).path("data").path("job_id").asLong();
        mvc.perform(get("/api/v1/lists/timesheets/import/" + jobId + "/errors").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());

        MvcResult denied = mvc.perform(post("/api/v1/lists/users/batch-delete")
                        .header("Authorization", "Bearer " + lina)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[1],\"confirmed\":true}"))
                .andReturn();
        assertTrue(denied.getResponse().getStatus() == 403 || data(denied).path("processed").asInt() == 0);

        MvcResult noConfirm = mvc.perform(post("/api/v1/lists/projects/batch-delete")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[1]}"))
                .andReturn();
        assertEquals(422, noConfirm.getResponse().getStatus());
    }

    @Test
    void zeroLevelFlowAutoApprovesAndInvalidDiagramIsRejected() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        String lina = login("demo", "lina", "Admin@123");
        long chenId = userId(login("demo", "chenchen", "Admin@123"));
        long projectId = idOf(postJson("/api/v1/projects", admin, """
                {"name":"零级验收项目","department_id":2,"manager_ids":[%d],"member_ids":[%d],"start_date":"2026-04-01","end_date":"2026-04-30"}
                """.formatted(chenId, userId(lina))));
        MvcResult invalid = postJson("/api/v1/approval-flows", admin, """
                {"name":"缺审批人","scope_type":"project","scope_ids":[%d],"priority":1,"definition":
                  {"nodes":[{"id":"start","type":"start"},{"id":"a","type":"approval","name":"审批"},{"id":"end","type":"end"}],
                   "edges":[{"from":"start","to":"a"},{"from":"a","to":"end"}]}}
                """.formatted(projectId));
        assertEquals(422, invalid.getResponse().getStatus());

        MvcResult created = postJson("/api/v1/approval-flows", admin, """
                {"name":"项目零级","scope_type":"project","scope_ids":[%d],"priority":1,"status":"disabled","definition":
                  {"nodes":[{"id":"start","type":"start","name":"提交"},{"id":"end","type":"end","name":"结束"}],
                   "edges":[{"from":"start","to":"end"}]}}
                """.formatted(projectId));
        assertEquals(200, created.getResponse().getStatus());
        long flowId = data(created).path("id").asLong();
        mvc.perform(post("/api/v1/approval-flows/" + flowId + "/enable").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());

        long sheetId = idOf(postJson("/api/v1/timesheets", lina,
                "{\"project_id\":" + projectId + ",\"work_date\":\"2026-04-08\",\"hours\":1,\"description\":\"零级\"}"));
        MvcResult submitted = mvc.perform(post("/api/v1/timesheets/" + sheetId + "/submit")
                        .header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk()).andReturn();
        assertEquals("approved", data(submitted).path("status").asText());

        mvc.perform(post("/api/v1/approval-flows/" + flowId + "/disable").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
    }

    @Test
    void statisticsDefaultToApprovedAndTodosArePersonal() throws Exception {
        String lina = login("demo", "lina", "Admin@123");
        String chen = login("demo", "chenchen", "Admin@123");
        long sheetId = idOf(postJson("/api/v1/timesheets", lina,
                "{\"project_id\":1,\"work_date\":\"2026-04-09\",\"hours\":4,\"description\":\"统计\"}"));
        mvc.perform(post("/api/v1/timesheets/" + sheetId + "/submit").header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk());

        JsonNode approvedOnly = mapper.readTree(mvc.perform(get("/api/v1/statistics/by-user?start_date=2026-04-09&end_date=2026-04-09")
                        .header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        double approvedHours = 0;
        for (JsonNode row : approvedOnly) approvedHours += row.path("hours").asDouble();
        assertEquals(0, approvedHours, 0.01);

        JsonNode withPending = mapper.readTree(mvc.perform(get("/api/v1/statistics/by-user?include_pending=true&start_date=2026-04-09&end_date=2026-04-09")
                        .header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        double pendingHours = 0;
        for (JsonNode row : withPending) pendingHours += row.path("hours").asDouble();
        assertTrue(pendingHours >= 4);

        JsonNode chenTodos = mapper.readTree(mvc.perform(get("/api/v1/todos").header("Authorization", "Bearer " + chen))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        boolean approvalTodo = false;
        for (JsonNode todo : chenTodos) {
            if ("pending_approval".equals(todo.path("type").asText()) && todo.path("target_id").asLong() == sheetId) approvalTodo = true;
        }
        assertTrue(approvalTodo);

        JsonNode linaTodos = mapper.readTree(mvc.perform(get("/api/v1/todos").header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        for (JsonNode todo : linaTodos) {
            assertFalse("pending_approval".equals(todo.path("type").asText()) && todo.path("target_id").asLong() == sheetId);
        }
    }

    @Test
    void attachmentFormatAndStorageSecretAreValidated() throws Exception {
        String lina = login("demo", "lina", "Admin@123");
        String admin = login("demo", "admin", "Admin@123");
        long sheetId = idOf(postJson("/api/v1/timesheets", lina,
                "{\"project_id\":1,\"work_date\":\"2026-04-10\",\"hours\":1,\"description\":\"附件\"}"));
        MockMultipartFile bad = new MockMultipartFile("file", "note.exe", "application/octet-stream", "abc".getBytes(StandardCharsets.UTF_8));
        MvcResult rejected = mvc.perform(multipart("/api/v1/timesheets/" + sheetId + "/attachments").file(bad)
                        .header("Authorization", "Bearer " + lina))
                .andReturn();
        assertEquals(422, rejected.getResponse().getStatus());
        assertTrue(message(rejected).contains("格式") || message(rejected).contains("附件"));

        MockMultipartFile ok = new MockMultipartFile("file", "note.pdf", "application/pdf", "pdf".getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/v1/timesheets/" + sheetId + "/attachments").file(ok)
                        .header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk());

        JsonNode configs = mapper.readTree(mvc.perform(get("/api/v1/storage-configs").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertTrue(configs.size() > 0);
        assertFalse(configs.get(0).has("secret"));
        assertFalse(configs.toString().contains("Secret"));

        MvcResult remote = postJson("/api/v1/storage-configs/test", admin, "{\"storage_type_id\":2,\"base_path\":\"/tmp\"}");
        assertEquals(200, remote.getResponse().getStatus());
        assertFalse(data(remote).path("ok").asBoolean());
    }

    @Test
    void dashboardReportAndMonitorAreReadableAfterSave() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        MvcResult dashboard = postJson("/api/v1/dashboards", admin, """
                {"name":"验收大屏","refresh_seconds":10,"published":true,
                 "widgets":[{"type":"metric","title":"已通过工时","source":"approved_hours"}]}
                """);
        long dashboardId = data(dashboard).path("id").asLong();
        JsonNode loaded = mapper.readTree(mvc.perform(get("/api/v1/dashboards/" + dashboardId + "/data")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertEquals("验收大屏", loaded.path("name").asText());
        assertTrue(loaded.path("widgets").isArray());

        MvcResult report = postJson("/api/v1/reports", admin, """
                {"name":"验收报表","metric_scope":"approved","dimensions":["project"],"fields":["hours"],
                 "filters":{},"display_type":"table","share_scope":"private"}
                """);
        long reportId = data(report).path("id").asLong();
        JsonNode again = mapper.readTree(mvc.perform(get("/api/v1/reports/" + reportId + "/data")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertEquals("验收报表", again.path("report").path("name").asText());

        JsonNode monitor = mapper.readTree(mvc.perform(get("/api/v1/monitor/current").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("data");
        assertTrue(monitor.has("cpu_percent"));
        assertTrue(monitor.has("memory_percent"));
        assertTrue(monitor.has("db_storage_bytes"));
        assertTrue(monitor.has("db_connections"));

        String lina = login("demo", "lina", "Admin@123");
        mvc.perform(get("/api/v1/monitor/current").header("Authorization", "Bearer " + lina))
                .andExpect(status().isForbidden());
    }

    @Test
    void smsAndWechatRequireBinding() throws Exception {
        MvcResult unboundSms = mvc.perform(post("/api/v1/auth/sms/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenant_code\":\"demo\",\"phone\":\"13900000000\",\"purpose\":\"login\"}"))
                .andReturn();
        assertTrue(unboundSms.getResponse().getStatus() >= 400);
        assertTrue(message(unboundSms).contains("绑定") || message(unboundSms).contains("管理员"));

        MvcResult qr = mvc.perform(post("/api/v1/auth/wechat/qrcode")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenant_code\":\"demo\"}"))
                .andExpect(status().isOk()).andReturn();
        String ticket = data(qr).path("ticket").asText();
        mvc.perform(post("/api/v1/auth/wechat/qrcode/" + ticket + "/local-confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"openid\":\"not-bound\"}"))
                .andReturn();
        MvcResult poll = mvc.perform(get("/api/v1/auth/wechat/qrcode/" + ticket)).andReturn();
        assertTrue(poll.getResponse().getStatus() >= 400 || data(poll).path("token").isMissingNode() || data(poll).path("token").asText().isBlank());
    }

    @Test
    void remainingListsSupportImportAndBatchWithinRules() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        byte[] dashboardFile = sheet(List.of("方案名称", "刷新秒数"), List.of("导入大屏", "15"));
        MockMultipartFile dashboardUpload = new MockMultipartFile("file", "dashboards.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", dashboardFile);
        MvcResult imported = mvc.perform(multipart("/api/v1/lists/dashboards/import").file(dashboardUpload)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn();
        assertEquals(1, data(imported).path("success_rows").asInt());

        JsonNode dashboards = mapper.readTree(mvc.perform(get("/api/v1/dashboards").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        long dashboardId = 0;
        for (JsonNode row : dashboards) if ("导入大屏".equals(row.path("name").asText())) dashboardId = row.path("id").asLong();
        assertTrue(dashboardId > 0);

        mvc.perform(post("/api/v1/lists/dashboards/batch-update")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[" + dashboardId + "],\"changes\":{\"name\":\"导入大屏已改\"}}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/lists/dashboards/batch-delete")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[" + dashboardId + "],\"confirmed\":true}"))
                .andExpect(status().isOk());

        byte[] statsFile = sheet(List.of("编号", "说明"), List.of("1", "试图改写统计"));
        MockMultipartFile statsUpload = new MockMultipartFile("file", "statistics.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", statsFile);
        MvcResult statsImport = mvc.perform(multipart("/api/v1/lists/statistics/import").file(statsUpload)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn();
        String statsBody = statsImport.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(mapper.readTree(statsBody).path("data").path("has_errors").asBoolean());
        assertFalse(statsBody.contains("统计结果由系统汇总"));
        long jobId = mapper.readTree(statsBody).path("data").path("job_id").asLong();
        mvc.perform(get("/api/v1/lists/statistics/import/" + jobId + "/errors").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());

        MvcResult wecomMissing = mvc.perform(post("/api/v1/auth/wecom-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenant_code\":\"demo\",\"wecom_userid\":\"not-bound\"}"))
                .andReturn();
        assertEquals(403, wecomMissing.getResponse().getStatus());
        assertTrue(message(wecomMissing).contains("企业微信"));

        MvcResult wecomOk = mvc.perform(post("/api/v1/auth/wecom-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenant_code\":\"demo\",\"wecom_userid\":\"wecom-admin\"}"))
                .andExpect(status().isOk()).andReturn();
        assertFalse(data(wecomOk).path("token").asText().isBlank());
    }

    @Test
    void statisticsReportsRolesAndBindingsExposeConfiguredFields() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        String lina = login("demo", "lina", "Admin@123");
        String chen = login("demo", "chenchen", "Admin@123");
        String head = login("demo", "liujingli", "Admin@123");
        long sheetId = idOf(postJson("/api/v1/timesheets", lina,
                "{\"project_id\":1,\"work_date\":\"2026-06-10\",\"hours\":3,\"description\":\"按日期统计\"}"));
        mvc.perform(post("/api/v1/timesheets/" + sheetId + "/submit").header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk());
        postJson("/api/v1/approvals/" + sheetId + "/approve", chen, "{\"comment\":\"同意\"}");
        postJson("/api/v1/approvals/" + sheetId + "/approve", head, "{\"comment\":\"同意\"}");

        JsonNode byDate = mapper.readTree(mvc.perform(get("/api/v1/statistics/by-date?start_date=2026-06-10&end_date=2026-06-10")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertTrue(byDate.isArray() && byDate.size() > 0);
        assertEquals("2026-06-10", byDate.get(0).path("key").asText());

        MvcResult forbiddenDate = mvc.perform(get("/api/v1/statistics/by-date")
                        .header("Authorization", "Bearer " + login("other", "admin", "Admin@123")))
                .andReturn();
        JsonNode otherDate = mapper.readTree(forbiddenDate.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        for (JsonNode row : otherDate) assertFalse("2026-06-10".equals(row.path("key").asText()) && row.path("hours").asDouble() >= 3);

        JsonNode roles = mapper.readTree(mvc.perform(get("/api/v1/roles").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        boolean sawLina = false;
        for (JsonNode role : roles) {
            for (JsonNode member : role.path("users")) {
                if ("lina".equals(member.path("login_name").asText())) sawLina = true;
            }
        }
        assertTrue(sawLina);

        long linaId = userId(lina);
        mvc.perform(put("/api/v1/admin/users/" + linaId + "/bindings")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wecom_userid\":\"wecom-lina\"}"))
                .andExpect(status().isOk());
        JsonNode users = mapper.readTree(mvc.perform(get("/api/v1/admin/users?page_size=100").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        boolean bound = false;
        for (JsonNode user : users) if (user.path("id").asLong() == linaId) bound = "wecom-lina".equals(user.path("wecom_userid").asText());
        assertTrue(bound);

        MvcResult duplicate = mvc.perform(put("/api/v1/admin/users/" + userId(chen) + "/bindings")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wecom_userid\":\"wecom-lina\"}"))
                .andReturn();
        assertEquals(409, duplicate.getResponse().getStatus());

        MvcResult report = postJson("/api/v1/reports", admin, """
                {"name":"部门日期报表","metric_scope":"all","dimensions":["department"],"fields":["已通过工时"],
                 "filters":{"start_date":"2026-06-10","end_date":"2026-06-10"},"display_type":"table"}
                """);
        long reportId = idOf(report);
        JsonNode reportRows = mapper.readTree(mvc.perform(get("/api/v1/reports/" + reportId + "/data")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .path("data").path("rows");
        assertTrue(reportRows.isArray() && reportRows.size() > 0);

        MvcResult dashboard = postJson("/api/v1/dashboards", admin,
                "{\"name\":\"字段大屏\",\"refresh_seconds\":15,\"widgets\":[{\"type\":\"metric\",\"title\":\"已通过\",\"source\":\"approved_hours\"}],\"published\":true}");
        JsonNode dash = mapper.readTree(mvc.perform(get("/api/v1/dashboards/" + idOf(dashboard) + "/data")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertTrue(dash.path("by_department").isArray());
        assertTrue(dash.path("by_date").isArray());
        assertTrue(dash.path("status_counts").isObject());
        assertEquals(15, dash.path("refresh_seconds").asInt());
    }

    @Test
    void rejectToPreviousKeepsTimesheetPending() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        String lina = login("demo", "lina", "Admin@123");
        String chen = login("demo", "chenchen", "Admin@123");
        String head = login("demo", "liujingli", "Admin@123");
        long chenId = userId(chen);
        long linaId = userId(lina);
        long projectId = idOf(postJson("/api/v1/projects", admin, """
                {"name":"退回上一级项目","department_id":2,"manager_ids":[%d],"member_ids":[%d],
                 "start_date":"2026-06-01","end_date":"2026-06-30"}
                """.formatted(chenId, linaId)));
        MvcResult created = postJson("/api/v1/approval-flows", admin, """
                {"name":"退回上一级","scope_type":"project","scope_ids":[%d],"priority":1,"status":"disabled",
                 "definition":{"nodes":[
                   {"id":"start","type":"start","name":"提交"},
                   {"id":"pm","type":"approval","name":"项目负责人审批","approver_type":"project_manager","timeout_hours":24,"reject_to":"submitter"},
                   {"id":"dh","type":"approval","name":"部门负责人审批","approver_type":"department_head","timeout_hours":24,"reject_to":"previous"},
                   {"id":"end","type":"end","name":"结束"}
                 ],"edges":[{"from":"start","to":"pm"},{"from":"pm","to":"dh"},{"from":"dh","to":"end"}]}}
                """.formatted(projectId));
        long flowId = idOf(created);
        mvc.perform(post("/api/v1/approval-flows/" + flowId + "/enable").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());

        long sheetId = idOf(postJson("/api/v1/timesheets", lina,
                "{\"project_id\":" + projectId + ",\"work_date\":\"2026-06-11\",\"hours\":2,\"description\":\"退回上一级\"}"));
        mvc.perform(post("/api/v1/timesheets/" + sheetId + "/submit").header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk());
        postJson("/api/v1/approvals/" + sheetId + "/approve", chen, "{\"comment\":\"同意\"}");
        MvcResult rejected = postJson("/api/v1/approvals/" + sheetId + "/reject", head, "{\"reason\":\"请项目负责人再看\"}");
        assertEquals(200, rejected.getResponse().getStatus());
        assertEquals("pending", data(rejected).path("status").asText());
        JsonNode pending = mapper.readTree(mvc.perform(get("/api/v1/approvals/pending").header("Authorization", "Bearer " + chen))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        boolean backToChen = false;
        for (JsonNode row : pending) if (row.path("id").asLong() == sheetId) backToChen = true;
        assertTrue(backToChen);
    }

    @Test
    void unknownApiReturnsNotFoundInsteadOfServerError() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        MvcResult missing = mvc.perform(get("/api/v1/monitor").header("Authorization", "Bearer " + admin)).andReturn();
        assertEquals(404, missing.getResponse().getStatus());
        assertTrue(message(missing).contains("不存在"));
    }

    @Test
    void waitDurationUnreportedFiltersAndOpsDetailsAreExposed() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        String lina = login("demo", "lina", "Admin@123");
        String chen = login("demo", "chenchen", "Admin@123");
        long sheetId = idOf(postJson("/api/v1/timesheets", lina,
                "{\"project_id\":1,\"work_date\":\"2026-06-12\",\"hours\":2,\"description\":\"等待时长\"}"));
        mvc.perform(post("/api/v1/timesheets/" + sheetId + "/submit").header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk());

        JsonNode pending = mapper.readTree(mvc.perform(get("/api/v1/approvals/pending").header("Authorization", "Bearer " + chen))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        boolean sawWait = false;
        for (JsonNode row : pending) {
            if (row.path("id").asLong() == sheetId) {
                sawWait = row.has("wait_text") && row.has("transferred");
            }
        }
        assertTrue(sawWait);

        JsonNode todos = mapper.readTree(mvc.perform(get("/api/v1/todos").header("Authorization", "Bearer " + chen))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        boolean todoWait = false;
        for (JsonNode row : todos) {
            if (row.path("target_id").asLong() == sheetId) todoWait = row.has("wait_text");
        }
        assertTrue(todoWait);

        JsonNode filtered = mapper.readTree(mvc.perform(get("/api/v1/statistics/by-user?project_id=1&start_date=2026-06-12&end_date=2026-06-12&include_pending=true")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertTrue(filtered.isArray());

        JsonNode users = mapper.readTree(mvc.perform(get("/api/v1/admin/users?page_size=100").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertTrue(users.get(0).has("must_change_password"));
        assertTrue(users.get(0).has("wecom_bound"));

        MvcResult dashboard = postJson("/api/v1/dashboards", admin,
                "{\"name\":\"未申报大屏\",\"refresh_seconds\":10,\"widgets\":[{\"type\":\"table\",\"title\":\"未申报人员\",\"source\":\"unreported\"}],\"published\":true}");
        JsonNode dash = mapper.readTree(mvc.perform(get("/api/v1/dashboards/" + idOf(dashboard) + "/data")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertTrue(dash.path("unreported").isArray());

        MvcResult otherDash = mvc.perform(get("/api/v1/dashboards/" + idOf(dashboard) + "/data")
                        .header("Authorization", "Bearer " + login("other", "admin", "Admin@123")))
                .andReturn();
        assertEquals(404, otherDash.getResponse().getStatus());

        JsonNode summary = mapper.readTree(mvc.perform(get("/api/v1/error-logs/summary").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertTrue(summary.has("call_count"));
        assertTrue(summary.has("error_count"));

        MvcResult forbiddenSummary = mvc.perform(get("/api/v1/error-logs/summary").header("Authorization", "Bearer " + lina)).andReturn();
        assertEquals(403, forbiddenSummary.getResponse().getStatus());

        JsonNode monitor = mapper.readTree(mvc.perform(get("/api/v1/monitor/current").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertTrue(monitor.path("services").isArray() && monitor.path("services").size() >= 5);

        JsonNode deliveries = mapper.readTree(mvc.perform(get("/api/v1/notification-deliveries/summary")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertTrue(deliveries.has("today_sent"));

        MvcResult retry = postJson("/api/v1/notification-deliveries/batch-retry", admin, "{\"ids\":[999999]}");
        assertEquals(200, retry.getResponse().getStatus());
        assertEquals(0, data(retry).path("retried").asInt());

        MvcResult exported = mvc.perform(get("/api/v1/lists/notifications/export").header("Authorization", "Bearer " + lina)).andReturn();
        assertEquals(200, exported.getResponse().getStatus());
    }

    @Test
    void remainingListsCanBeExported() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        for (String list : List.of("roles", "todos", "approvals", "statistics", "dashboards", "flows", "reports", "error-logs", "usage", "notification-deliveries")) {
            MvcResult exported = mvc.perform(get("/api/v1/lists/" + list + "/export").header("Authorization", "Bearer " + admin))
                    .andReturn();
            assertEquals(200, exported.getResponse().getStatus(), list);
            assertTrue(exported.getResponse().getContentAsByteArray().length > 20, list);
        }
    }

    private String login(String tenant, String login, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenant_code\":\"" + tenant + "\",\"login_name\":\"" + login + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data").path("token").asText();
    }

    private String platformLogin() throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/platform/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login_name\":\"platform\",\"password\":\"Platform@123\"}"))
                .andExpect(status().isOk()).andReturn();
        return data(result).path("token").asText();
    }

    private long userId(String token) throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        return data(result).path("id").asLong();
    }

    private MvcResult postJson(String path, String token, String json) throws Exception {
        return mvc.perform(post(path).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json)).andReturn();
    }

    private JsonNode data(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
    }

    private long idOf(MvcResult result) throws Exception {
        return data(result).path("id").asLong();
    }

    private String message(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("error").path("message").asText();
    }

    private byte[] sheet(List<String> headers, List<String> values) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("data");
            Row header = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) header.createCell(i).setCellValue(headers.get(i));
            Row row = sheet.createRow(1);
            for (int i = 0; i < values.size(); i++) row.createCell(i).setCellValue(values.get(i));
            workbook.write(out);
            return out.toByteArray();
        }
    }
}
