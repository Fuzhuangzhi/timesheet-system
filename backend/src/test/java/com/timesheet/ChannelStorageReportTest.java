package com.timesheet;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ChannelStorageReportTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void webhookChannelSendsWhenConfiguredAndFailsWithoutSecret() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        JsonNode channels = data(getJson("/api/v1/notification-channels", admin));
        long robotId = 0;
        for (JsonNode row : channels) {
            if ("robot".equals(row.path("channel").asText())) robotId = row.path("id").asLong();
        }
        assertTrue(robotId > 0);

        mvc.perform(put("/api/v1/notification-channels/" + robotId)
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"driver\":\"webhook\",\"enabled\":true}"))
                .andExpect(status().isOk());

        String lina = login("demo", "lina", "Admin@123");
        mvc.perform(post("/api/v1/timesheets")
                        .header("Authorization", "Bearer " + lina)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"project_id\":1,\"work_date\":\"2026-04-01\",\"hours\":2,\"description\":\"通道验收\",\"submit\":true}"))
                .andExpect(status().isOk());

        JsonNode failed = latestDelivery(admin, "robot");
        assertEquals("failed", failed.path("status").asText());
        assertTrue(failed.path("error_message").asText().contains("未配置"));

        AtomicReference<String> received = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/hook", exchange -> {
            received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] ok = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, ok.length);
            exchange.getResponseBody().write(ok);
            exchange.close();
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/hook";
            mvc.perform(put("/api/v1/notification-channels/" + robotId)
                            .header("Authorization", "Bearer " + admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"driver\":\"webhook\",\"enabled\":true,\"config\":{\"webhook_url\":\"" + url + "\"}}"))
                    .andExpect(status().isOk());

            MvcResult created = mvc.perform(post("/api/v1/timesheets")
                            .header("Authorization", "Bearer " + lina)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"project_id\":1,\"work_date\":\"2026-04-02\",\"hours\":2,\"description\":\"通道成功\",\"submit\":true}"))
                    .andExpect(status().isOk()).andReturn();
            long sheetId = mapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();
            assertTrue(sheetId > 0);
            JsonNode sent = latestDelivery(admin, "robot");
            assertEquals("success", sent.path("status").asText());
            assertTrue(received.get() != null && received.get().contains("通道成功") || received.get().contains("待审批") || received.get().contains("审批"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void sharedStorageUploadsAndDownloadsAttachment() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        String lina = login("demo", "lina", "Admin@123");
        Path dir = Files.createTempDirectory("timesheet-shared-");
        JsonNode types = data(getJson("/api/v1/storage-types", admin));
        long sharedType = 0;
        for (JsonNode row : types) {
            if ("shared".equals(row.path("adapter").asText())) sharedType = row.path("id").asLong();
        }
        MvcResult saved = mvc.perform(post("/api/v1/storage-configs")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"共享验收\",\"storage_type_id\":" + sharedType + ",\"base_path\":\"" + dir.toAbsolutePath() + "\"}"))
                .andExpect(status().isOk()).andReturn();
        long configId = mapper.readTree(saved.getResponse().getContentAsString()).path("data").path("id").asLong();
        mvc.perform(post("/api/v1/storage-configs/" + configId + "/activate").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());

        MvcResult sheet = mvc.perform(post("/api/v1/timesheets")
                        .header("Authorization", "Bearer " + lina)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"project_id\":1,\"work_date\":\"2026-04-03\",\"hours\":1.5,\"description\":\"共享存储\"}"))
                .andExpect(status().isOk()).andReturn();
        long sheetId = mapper.readTree(sheet.getResponse().getContentAsString()).path("data").path("id").asLong();
        MockMultipartFile file = new MockMultipartFile("file", "note.pdf", "application/pdf", "shared-bytes".getBytes(StandardCharsets.UTF_8));
        MvcResult uploaded = mvc.perform(multipart("/api/v1/timesheets/" + sheetId + "/attachments").file(file)
                        .header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk()).andReturn();
        long attachmentId = mapper.readTree(uploaded.getResponse().getContentAsString()).path("data").path("id").asLong();
        MvcResult downloaded = mvc.perform(get("/api/v1/attachments/" + attachmentId + "/download")
                        .header("Authorization", "Bearer " + lina))
                .andExpect(status().isOk()).andReturn();
        assertEquals("shared-bytes", downloaded.getResponse().getContentAsString());
        assertTrue(Files.list(dir).findAny().isPresent());

        MvcResult tested = mvc.perform(post("/api/v1/storage-configs/test")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"storage_type_id\":" + sharedType + ",\"base_path\":\"" + dir.toAbsolutePath() + "\"}"))
                .andExpect(status().isOk()).andReturn();
        assertTrue(mapper.readTree(tested.getResponse().getContentAsString()).path("data").path("ok").asBoolean());
    }

    @Test
    void objectStorageWithoutCredentialsDoesNotPretendSuccess() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        JsonNode types = data(getJson("/api/v1/storage-types", admin));
        long s3 = 0;
        for (JsonNode row : types) {
            if ("s3".equals(row.path("adapter").asText())) s3 = row.path("id").asLong();
        }
        MvcResult tested = mvc.perform(post("/api/v1/storage-configs/test")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"storage_type_id\":" + s3 + ",\"base_path\":\"bucket/prefix\"}"))
                .andExpect(status().isOk()).andReturn();
        JsonNode data = mapper.readTree(tested.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
        assertFalse(data.path("ok").asBoolean());
        assertTrue(data.path("message").asText().contains("未配置") || data.path("message").asText().contains("密钥"));
    }

    @Test
    void reportDesignerHonorsDepartmentDimensionAndDateFilter() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        String lina = login("demo", "lina", "Admin@123");
        String chen = login("demo", "chenchen", "Admin@123");
        String head = login("demo", "liujingli", "Admin@123");
        MvcResult created = mvc.perform(post("/api/v1/timesheets")
                        .header("Authorization", "Bearer " + lina)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"project_id\":1,\"work_date\":\"2026-05-06\",\"hours\":4,\"description\":\"报表部门\",\"submit\":true}"))
                .andExpect(status().isOk()).andReturn();
        long sheetId = mapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();
        mvc.perform(post("/api/v1/approvals/" + sheetId + "/approve").header("Authorization", "Bearer " + chen)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"同意\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/approvals/" + sheetId + "/approve").header("Authorization", "Bearer " + head)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"同意\"}"))
                .andExpect(status().isOk());

        MvcResult report = mvc.perform(post("/api/v1/reports")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"部门工时","dimensions":["department"],"display_type":"bar","share_scope":"tenant",
                                 "metric_scope":"approved","filters":{"start_date":"2026-05-01","end_date":"2026-05-31"}}
                                """))
                .andExpect(status().isOk()).andReturn();
        long reportId = mapper.readTree(report.getResponse().getContentAsString()).path("data").path("id").asLong();
        JsonNode data = data(getJson("/api/v1/reports/" + reportId + "/data", admin));
        assertEquals("department", data.path("report").path("dimensions").get(0).asText());
        assertTrue(data.path("rows").isArray());
        boolean found = false;
        for (JsonNode row : data.path("rows")) {
            if (row.path("hours").asDouble() >= 4) found = true;
        }
        assertTrue(found);
    }

    @Test
    void dashboardReturnsConfiguredWidgetsIncludingTotals() throws Exception {
        String admin = login("demo", "admin", "Admin@123");
        MvcResult created = mvc.perform(post("/api/v1/dashboards")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"验收大屏\",\"refresh_seconds\":30,\"published\":true,\"widgets\":[\"totals\",\"by_department\"],\"layout\":{\"totals\":{\"x\":0,\"y\":0},\"by_department\":{\"x\":1,\"y\":0}}}"))
                .andExpect(status().isOk()).andReturn();
        long id = mapper.readTree(created.getResponse().getContentAsString()).path("data").path("id").asLong();
        JsonNode data = data(getJson("/api/v1/dashboards/" + id + "/data", admin));
        assertTrue(data.path("totals").isObject());
        assertTrue(data.path("by_department").isArray());
    }

    private JsonNode latestDelivery(String token, String channel) throws Exception {
        JsonNode rows = data(getJson("/api/v1/notification-deliveries", token));
        JsonNode latest = null;
        for (JsonNode row : rows) {
            if (channel.equals(row.path("channel").asText())) latest = row;
        }
        return latest == null ? mapper.createObjectNode() : latest;
    }

    private MvcResult getJson(String path, String token) throws Exception {
        return mvc.perform(get(path).header("Authorization", "Bearer " + token)).andExpect(status().isOk()).andReturn();
    }

    private JsonNode data(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data");
    }

    private String login(String tenant, String login, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tenant_code\":\"" + tenant + "\",\"login_name\":\"" + login + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return mapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8)).path("data").path("token").asText();
    }
}
