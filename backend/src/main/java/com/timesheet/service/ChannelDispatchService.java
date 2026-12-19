package com.timesheet.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.timesheet.common.Jsons;
import com.timesheet.domain.AppUser;
import com.timesheet.domain.NotificationChannel;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

@Service
public class ChannelDispatchService {
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    public record Result(String status, String error) {}

    public Result send(NotificationChannel channel, AppUser user, String title, String content) {
        String driver = channel.getDriver() == null ? "local" : channel.getDriver();
        if ("in_app".equals(channel.getChannel())) return new Result("success", null);
        if ("local".equals(driver)) return new Result("simulated", "本地模拟发送，未连接真实渠道");
        Map<String, Object> config = Jsons.map(channel.getConfigEncrypted());
        try {
            return switch (channel.getChannel()) {
                case "email" -> sendEmail(config, user, title, content);
                case "wecom" -> sendWecom(config, user, title, content);
                case "feishu" -> sendWebhookOrApi(config, title, content, "https://open.feishu.cn/open-apis/bot/v2/hook/");
                case "dingtalk" -> sendWebhookOrApi(config, title, content, "https://oapi.dingtalk.com/robot/send?access_token=");
                case "robot" -> sendWebhook(config, title, content, user);
                default -> sendWebhook(config, title, content, user);
            };
        } catch (Exception ex) {
            return new Result("failed", "真实渠道发送失败：" + ex.getMessage());
        }
    }

    public Result sendSms(String driver, String url, String token, String phone, String code, String purpose) {
        if ("local".equals(driver)) return new Result("simulated", "本地短信");
        if (url == null || url.isBlank()) return new Result("failed", "短信通道未配置客户密钥，未向真实通道发送");
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("phone", phone);
            body.put("code", code);
            body.put("purpose", purpose);
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(Jsons.write(body)));
            if (token != null && !token.isBlank()) builder.header("Authorization", "Bearer " + token);
            HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) return new Result("failed", "短信通道返回 " + response.statusCode());
            return new Result("success", null);
        } catch (Exception ex) {
            return new Result("failed", "短信发送失败：" + ex.getMessage());
        }
    }

    public String wechatQrUrl(String appId, String redirect, String ticket) {
        return "https://open.weixin.qq.com/connect/qrconnect?appid=" + appId
                + "&redirect_uri=" + java.net.URLEncoder.encode(redirect, StandardCharsets.UTF_8)
                + "&response_type=code&scope=snsapi_login&state=" + ticket + "#wechat_redirect";
    }

    public String wechatOpenid(String appId, String secret, String code) throws Exception {
        String url = "https://api.weixin.qq.com/sns/oauth2/access_token?appid=" + appId
                + "&secret=" + secret + "&code=" + code + "&grant_type=authorization_code";
        JsonNode node = getJson(url);
        if (node.path("openid").asText("").isBlank()) {
            throw new IllegalStateException(node.path("errmsg").asText("微信开放平台未返回 openid"));
        }
        return node.path("openid").asText();
    }

    public String wecomUserid(String corpId, String secret, String code) throws Exception {
        JsonNode token = getJson("https://qyapi.weixin.qq.com/cgi-bin/gettoken?corpid=" + corpId + "&corpsecret=" + secret);
        String access = token.path("access_token").asText("");
        if (access.isBlank()) throw new IllegalStateException(token.path("errmsg").asText("企业微信未返回 access_token"));
        JsonNode user = getJson("https://qyapi.weixin.qq.com/cgi-bin/user/getuserinfo?access_token=" + access + "&code=" + code);
        String userid = user.path("UserId").asText(user.path("userid").asText(""));
        if (userid.isBlank()) throw new IllegalStateException(user.path("errmsg").asText("企业微信未返回用户标识"));
        return userid;
    }

    private Result sendEmail(Map<String, Object> config, AppUser user, String title, String content) throws Exception {
        if (user.getEmail() == null || user.getEmail().isBlank()) return new Result("failed", "用户未登记邮箱");
        String host = str(config.get("smtp_host"));
        String username = str(config.get("username"));
        String password = str(config.get("password"));
        String from = str(config.getOrDefault("from", username));
        if (host.isBlank() || username.isBlank() || password.isBlank()) {
            return new Result("failed", "未配置客户密钥，未向真实渠道发送");
        }
        Properties props = new Properties();
        props.put("mail.smtp.host", host);
        props.put("mail.smtp.port", str(config.getOrDefault("smtp_port", "587")));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        });
        MimeMessage message = new MimeMessage(session);
        message.setFrom(new InternetAddress(from));
        message.setRecipient(Message.RecipientType.TO, new InternetAddress(user.getEmail()));
        message.setSubject(title, "UTF-8");
        message.setText(content, "UTF-8");
        Transport.send(message);
        return new Result("success", null);
    }

    private Result sendWecom(Map<String, Object> config, AppUser user, String title, String content) throws Exception {
        if (!str(config.get("webhook_url")).isBlank()) return sendWebhook(config, title, content, user);
        String corpId = str(config.get("corp_id"));
        String secret = str(config.get("corp_secret"));
        String agentId = str(config.get("agent_id"));
        if (corpId.isBlank() || secret.isBlank() || agentId.isBlank()) {
            return new Result("failed", "未配置客户密钥，未向真实渠道发送");
        }
        if (user.getWecomUserid() == null || user.getWecomUserid().isBlank()) {
            return new Result("failed", "用户未绑定企业微信");
        }
        JsonNode token = getJson("https://qyapi.weixin.qq.com/cgi-bin/gettoken?corpid=" + corpId + "&corpsecret=" + secret);
        String access = token.path("access_token").asText("");
        if (access.isBlank()) return new Result("failed", token.path("errmsg").asText("企业微信获取令牌失败"));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("touser", user.getWecomUserid());
        body.put("msgtype", "text");
        body.put("agentid", Integer.parseInt(agentId));
        body.put("text", Map.of("content", title + "\n" + content));
        JsonNode sent = postJson("https://qyapi.weixin.qq.com/cgi-bin/message/send?access_token=" + access, body, null);
        if (sent.path("errcode").asInt() != 0) return new Result("failed", sent.path("errmsg").asText("企业微信发送失败"));
        return new Result("success", null);
    }

    private Result sendWebhookOrApi(Map<String, Object> config, String title, String content, String prefix) throws Exception {
        if (!str(config.get("webhook_url")).isBlank()) return sendWebhook(config, title, content, null);
        String token = str(config.get("access_token"));
        if (token.isBlank()) return new Result("failed", "未配置客户密钥，未向真实渠道发送");
        Map<String, Object> body = Map.of("msgtype", "text", "text", Map.of("content", title + "\n" + content),
                "content", Map.of("text", title + "\n" + content));
        JsonNode sent = postJson(prefix + token, body, null);
        return new Result("success", sent.toString());
    }

    private Result sendWebhook(Map<String, Object> config, String title, String content, AppUser user) throws Exception {
        String url = str(config.get("webhook_url"));
        if (url.isBlank()) return new Result("failed", "未配置客户密钥，未向真实渠道发送");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("content", content);
        body.put("text", title + "\n" + content);
        if (user != null) {
            body.put("user_id", user.getId());
            body.put("login_name", user.getLoginName());
        }
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(Jsons.write(body)))
                .build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 300) return new Result("failed", "回调地址返回 " + response.statusCode());
        return new Result("success", null);
    }

    private JsonNode getJson(String url) throws Exception {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(url)).GET().timeout(Duration.ofSeconds(8)).build(),
                HttpResponse.BodyHandlers.ofString());
        return mapper.readTree(response.body());
    }

    private JsonNode postJson(String url, Object body, String bearer) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(Jsons.write(body)));
        if (bearer != null) builder.header("Authorization", "Bearer " + bearer);
        HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        return mapper.readTree(response.body().isBlank() ? "{}" : response.body());
    }

    private String str(Object value) {
        return value == null ? "" : value.toString().trim();
    }
}
