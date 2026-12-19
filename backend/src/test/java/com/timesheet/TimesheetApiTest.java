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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TimesheetApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void mainPathTenantIsolationImportAndApproval() throws Exception {
        String lina = login("demo", "lina", "Admin@123");
        String chen = login("demo", "chenchen", "Admin@123");
        String head = login("demo", "liujingli", "Admin@123");
        String other = login("other", "admin", "Admin@123");
        String admin = login("demo", "admin", "Admin@123");

        MvcResult otherProjects = mvc.perform(get("/api/v1/projects").header("Authorization", "Bearer " + other))
                .andExpect(status().isOk()).andReturn();
        JsonNode otherData = mapper.readTree(otherProjects.getResponse().getContentAsString()).path("data");
        assertEquals(0, otherData.size());

        MvcResult created = mvc.perform(post("/api/v1/projects")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"接口验收项目","code":"CLIENT-CODE","department_id":2,
                                 "manager_ids":[%d],"member_ids":[%d],"start_date":"2026-02-01","end_date":"2026-03-01"}
                                """.formatted(userId(chen), userId(lina))))
                .andExpect(status().isOk()).andReturn();
        JsonNode project = mapper.readTree(created.getResponse().getContentAsString()).path("data");
        assertTrue(project.path("code").asText().startsWith("PRJ-"));
        assertFalse("CLIENT-CODE".equals(project.path("code").asText()));

        MvcResult sheetResult = mvc.perform(post("/api/v1/timesheets")
                        .header("Authorization", "Bearer " + lina)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"project_id":1,"work_date":"2026-03-02","hours":3.5,"description":"接口联调"}
                                """))
                .andExpect(status().isOk()).andReturn();
        long sheetId = mapper.readTree(sheetResult.getResponse().getContentAsString()).path("data").path("id").asLong();

        mvc.perform(post("/api/v1/timesheets/" + sheetId + "/submit").header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/approvals/" + sheetId + "/approve")
                        .header("Authorization", "Bearer " + chen)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"同意\"}"))
                .andExpect(status().isOk());
        MvcResult approved = mvc.perform(post("/api/v1/approvals/" + sheetId + "/approve")
                        .header("Authorization", "Bearer " + head)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"同意\"}"))
                .andExpect(status().isOk()).andReturn();
        assertEquals("approved", mapper.readTree(approved.getResponse().getContentAsString()).path("data").path("status").asText());

        MvcResult listed = mvc.perform(get("/api/v1/timesheets").header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk()).andReturn();
        JsonNode row = mapper.readTree(listed.getResponse().getContentAsString()).path("data").get(0);
        assertTrue(row.has("created_by_name"));
        assertTrue(row.has("updated_at"));

        byte[] workbook = invalidProjectWorkbook();
        MockMultipartFile file = new MockMultipartFile("file", "projects.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", workbook);
        MvcResult imported = mvc.perform(multipart("/api/v1/lists/projects/import").file(file)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn();
        String importBody = imported.getResponse().getContentAsString();
        JsonNode importData = mapper.readTree(importBody).path("data");
        assertTrue(importData.path("has_errors").asBoolean());
        assertFalse(importBody.contains("项目名称必填"));
        long jobId = importData.path("job_id").asLong();
        MvcResult errors = mvc.perform(get("/api/v1/lists/projects/import/" + jobId + "/errors")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn();
        assertTrue(errors.getResponse().getContentAsByteArray().length > 20);

        mvc.perform(multipart("/api/v1/lists/audit-logs/import").file(file).header("Authorization", "Bearer " + admin))
                .andExpect(status().isForbidden());
    }

    private String login(String tenant, String login, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenant_code\":\"" + tenant + "\",\"login_name\":\"" + login + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data").path("token").asText();
    }

    private long userId(String token) throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    private byte[] invalidProjectWorkbook() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("data");
            Row header = sheet.createRow(0);
            String[] cols = {"项目名称", "所属部门", "负责人账号", "成员账号", "开始时间", "结束时间", "状态"};
            for (int i = 0; i < cols.length; i++) header.createCell(i).setCellValue(cols[i]);
            Row row = sheet.createRow(1);
            row.createCell(0).setCellValue("");
            row.createCell(2).setCellValue("chenchen");
            workbook.write(out);
            return out.toByteArray();
        }
    }
}
