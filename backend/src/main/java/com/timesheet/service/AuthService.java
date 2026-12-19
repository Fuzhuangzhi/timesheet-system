package com.timesheet.service;

import com.timesheet.common.ApiException;
import com.timesheet.common.TenantContext;
import com.timesheet.domain.AppUser;
import com.timesheet.domain.PlatformAdmin;
import com.timesheet.domain.SmsCode;
import com.timesheet.domain.Tenant;
import com.timesheet.domain.WechatTicket;
import com.timesheet.repo.AppUserRepository;
import com.timesheet.repo.PlatformAdminRepository;
import com.timesheet.repo.SmsCodeRepository;
import com.timesheet.repo.TenantRepository;
import com.timesheet.repo.WechatTicketRepository;
import com.timesheet.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class AuthService {
    private final TenantRepository tenants;
    private final AppUserRepository users;
    private final PlatformAdminRepository admins;
    private final SmsCodeRepository smsCodes;
    private final WechatTicketRepository tickets;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final PermissionService permissions;
    private final AuditService audit;
    private final ChannelDispatchService dispatcher;
    private final String smsDriver;
    private final String wechatDriver;
    private final String wecomDriver;
    private final String smsUrl;
    private final String smsToken;
    private final String wechatAppId;
    private final String wechatAppSecret;
    private final String wechatRedirect;
    private final String wecomCorpId;
    private final String wecomSecret;

    public AuthService(TenantRepository tenants, AppUserRepository users, PlatformAdminRepository admins,
                       SmsCodeRepository smsCodes, WechatTicketRepository tickets, PasswordEncoder encoder,
                       JwtService jwt, PermissionService permissions, AuditService audit, ChannelDispatchService dispatcher,
                       @Value("${app.sms-driver}") String smsDriver, @Value("${app.wechat-driver}") String wechatDriver,
                       @Value("${app.wecom-driver:local}") String wecomDriver,
                       @Value("${app.sms-url:}") String smsUrl, @Value("${app.sms-token:}") String smsToken,
                       @Value("${app.wechat-app-id:}") String wechatAppId, @Value("${app.wechat-app-secret:}") String wechatAppSecret,
                       @Value("${app.wechat-redirect:}") String wechatRedirect,
                       @Value("${app.wecom-corp-id:}") String wecomCorpId, @Value("${app.wecom-secret:}") String wecomSecret) {
        this.tenants = tenants;
        this.users = users;
        this.admins = admins;
        this.smsCodes = smsCodes;
        this.tickets = tickets;
        this.encoder = encoder;
        this.jwt = jwt;
        this.permissions = permissions;
        this.audit = audit;
        this.dispatcher = dispatcher;
        this.smsDriver = smsDriver;
        this.wechatDriver = wechatDriver;
        this.wecomDriver = wecomDriver;
        this.smsUrl = smsUrl;
        this.smsToken = smsToken;
        this.wechatAppId = wechatAppId;
        this.wechatAppSecret = wechatAppSecret;
        this.wechatRedirect = wechatRedirect;
        this.wecomCorpId = wecomCorpId;
        this.wecomSecret = wecomSecret;
    }

    public Tenant requireTenant(String code) {
        Tenant tenant = tenants.findAll().stream().filter(t -> code.equals(t.getCode())).findFirst()
                .orElseThrow(() -> new ApiException("TENANT_NOT_FOUND", "租户标识不存在", 404));
        if (!"active".equals(tenant.getStatus())) {
            throw new ApiException("TENANT_DISABLED", "该租户已停用，无法登录", 403);
        }
        return tenant;
    }

    @Transactional
    public Map<String, Object> loginPassword(String tenantCode, String loginName, String password, String client) {
        Tenant tenant = requireTenant(tenantCode);
        TenantContext.set(tenant.getId(), null, client, TenantContext.requestId());
        AppUser user = findUser(tenant.getId(), loginName);
        if (user == null || !encoder.matches(password, user.getPassword())) {
            if (user != null) {
                int fails = user.getFailedLoginCount() == null ? 0 : user.getFailedLoginCount();
                user.setFailedLoginCount(fails + 1);
                if (fails + 1 >= 5) user.setLocked(true);
                users.save(user);
            }
            audit.record("login_failed", "auth", "user", user == null ? null : user.getId(), null, null, "failure", "用户名或密码错误", "password");
            throw new ApiException("INVALID_CREDENTIALS", "用户名或密码错误", 401);
        }
        return issue(user, client, "password");
    }

    @Transactional
    public Map<String, Object> issue(AppUser user, String client, String method) {
        if (!"active".equals(user.getStatus())) {
            audit.record("login_failed", "auth", "user", user.getId(), null, null, "failure", "账号已停用", method);
            throw new ApiException("USER_DISABLED", "该账号已停用，无法登录，请联系系统管理员。", 403);
        }
        if (Boolean.TRUE.equals(user.getLocked())) {
            throw new ApiException("USER_LOCKED", "账号已锁定，请联系系统管理员解锁", 403);
        }
        user.setFailedLoginCount(0);
        user.setLastLoginAt(Instant.now());
        users.save(user);
        TenantContext.set(user.getTenantId(), user.getId(), client, TenantContext.requestId());
        audit.record("login", "auth", "user", user.getId(), null, null, "success", "登录成功", method);
        String token = jwt.issue("user", user.getId(), user.getTenantId(), user.getSessionVersion(), client);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", token);
        data.put("user", profile(user));
        return data;
    }

    public Map<String, Object> profile(AppUser user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("tenant_id", user.getTenantId());
        map.put("login_name", user.getLoginName());
        map.put("name", user.getName());
        map.put("nickname", user.getNickname());
        map.put("employee_no", user.getEmployeeNo());
        map.put("department_id", user.getDepartmentId());
        map.put("phone", user.getPhone());
        map.put("email", user.getEmail());
        map.put("status", user.getStatus());
        map.put("must_change_password", Boolean.TRUE.equals(user.getMustChangePassword()));
        map.put("roles", permissions.activeRoles(user).stream().map(role -> Map.of(
                "id", role.getId(), "code", role.getCode(), "name", role.getName(), "data_scope", role.getDataScope()
        )).toList());
        map.put("permissions", permissions.permissions(user));
        map.put("menus", permissions.menus(user));
        return map;
    }

    @Transactional
    public Map<String, Object> sendSms(String tenantCode, String phone, String purpose) {
        Tenant tenant = requireTenant(tenantCode);
        boolean bound = users.findAll().stream().anyMatch(user -> tenant.getId().equals(user.getTenantId()) && phone.equals(user.getPhone()));
        if (!bound) throw new ApiException("LOGIN_NOT_BOUND", "该手机号尚未绑定账号，请联系系统管理员", 403);
        boolean tooSoon = smsCodes.findAll().stream().anyMatch(code ->
                tenant.getId().equals(code.getTenantId()) && phone.equals(code.getPhone())
                        && purpose.equals(code.getPurpose()) && code.getExpiresAt() != null
                        && code.getExpiresAt().isAfter(Instant.now().plusSeconds(240)));
        if (tooSoon) throw new ApiException("SMS_TOO_FREQUENT", "验证码发送过于频繁，请稍后再试", 429);
        String code = String.valueOf(100000 + (int) (Math.random() * 900000));
        SmsCode row = new SmsCode();
        row.setTenantId(tenant.getId());
        row.setPhone(phone);
        row.setCodeHash(encoder.encode(code));
        row.setPurpose(purpose);
        row.setExpiresAt(Instant.now().plusSeconds(300));
        row.setAttemptCount(0);
        smsCodes.save(row);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("expires_in", 300);
        data.put("driver", smsDriver);
        if ("local".equals(smsDriver)) {
            data.put("local_code", code);
            data.put("message", "当前为本地短信实现，未连接真实短信通道。验证码仅用于本地联调。");
        } else {
            ChannelDispatchService.Result sent = dispatcher.sendSms(smsDriver, smsUrl, smsToken, phone, code, purpose);
            if (!"success".equals(sent.status())) {
                throw new ApiException("SMS_SEND_FAILED", sent.error() == null ? "短信通道未配置客户密钥，未向真实通道发送" : sent.error(), 422);
            }
            data.put("message", "验证码已发送");
        }
        return data;
    }

    @Transactional
    public Map<String, Object> loginSms(String tenantCode, String phone, String code, String client) {
        Tenant tenant = requireTenant(tenantCode);
        TenantContext.set(tenant.getId(), null, client, TenantContext.requestId());
        SmsCode row = smsCodes.findAll().stream()
                .filter(item -> tenant.getId().equals(item.getTenantId()) && phone.equals(item.getPhone())
                        && "login".equals(item.getPurpose()) && item.getUsedAt() == null)
                .reduce((a, b) -> b).orElse(null);
        if (row == null || row.getExpiresAt().isBefore(Instant.now()) || !encoder.matches(code, row.getCodeHash())) {
            audit.record("login_failed", "auth", null, null, null, null, "failure", "验证码无效", "phone");
            throw new ApiException("SMS_CODE_INVALID", "验证码无效或已过期", 401);
        }
        row.setUsedAt(Instant.now());
        smsCodes.save(row);
        AppUser user = users.findAll().stream()
                .filter(u -> tenant.getId().equals(u.getTenantId()) && phone.equals(u.getPhone()))
                .findFirst().orElse(null);
        if (user == null) {
            audit.record("login_failed", "auth", null, null, null, null, "failure", "手机号未绑定", "phone");
            throw new ApiException("LOGIN_NOT_BOUND", "该手机号尚未绑定账号，请联系系统管理员", 403);
        }
        return issue(user, client, "phone");
    }

    @Transactional
    public Map<String, Object> createQr(String tenantCode) {
        Tenant tenant = requireTenant(tenantCode);
        WechatTicket ticket = new WechatTicket();
        ticket.setTenantId(tenant.getId());
        ticket.setTicket(UUID.randomUUID().toString().replace("-", ""));
        ticket.setStatus("pending");
        ticket.setExpiresAt(Instant.now().plusSeconds(300));
        tickets.save(ticket);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ticket", ticket.getTicket());
        data.put("expires_in", 300);
        data.put("driver", wechatDriver);
        if ("local".equals(wechatDriver)) {
            data.put("message", "当前为本地微信登录实现，未连接微信开放平台。可在本地确认扫码。");
        } else if (wechatAppId.isBlank() || wechatAppSecret.isBlank() || wechatRedirect.isBlank()) {
            data.put("message", "微信开放平台尚未配置客户密钥");
        } else {
            data.put("qr_url", dispatcher.wechatQrUrl(wechatAppId, wechatRedirect, ticket.getTicket()));
            data.put("message", "请使用微信扫码");
        }
        return data;
    }

    @Transactional
    public void confirmLocalWechat(String ticket, String openid) {
        if (!"local".equals(wechatDriver)) {
            throw new ApiException("WECHAT_LOCAL_ONLY", "当前未启用本地微信模拟", 400);
        }
        WechatTicket row = tickets.findAll().stream().filter(t -> ticket.equals(t.getTicket())).findFirst()
                .orElseThrow(() -> new ApiException("WECHAT_TICKET_EXPIRED", "二维码不存在或已过期", 400));
        if (row.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException("WECHAT_TICKET_EXPIRED", "二维码已过期，请刷新", 400);
        }
        row.setStatus("confirmed");
        row.setOpenid(openid);
        tickets.save(row);
    }

    @Transactional
    public Map<String, Object> pollWechat(String ticket, String client) {
        WechatTicket row = tickets.findAll().stream().filter(t -> ticket.equals(t.getTicket())).findFirst()
                .orElseThrow(() -> new ApiException("WECHAT_TICKET_EXPIRED", "二维码不存在或已过期", 400));
        if (!"confirmed".equals(row.getStatus())) {
            return Map.of("status", row.getExpiresAt().isBefore(Instant.now()) ? "expired" : "pending");
        }
        TenantContext.set(row.getTenantId(), null, client, TenantContext.requestId());
        AppUser user = users.findAll().stream()
                .filter(u -> row.getTenantId().equals(u.getTenantId()) && row.getOpenid().equals(u.getWechatOpenid()))
                .findFirst().orElse(null);
        if (user == null) {
            audit.record("login_failed", "auth", null, null, null, null, "failure", "微信未绑定", "wechat");
            throw new ApiException("LOGIN_NOT_BOUND", "该微信尚未绑定账号，请联系系统管理员", 403);
        }
        row.setStatus("used");
        tickets.save(row);
        Map<String, Object> data = new LinkedHashMap<>(issue(user, client, "wechat"));
        data.put("status", "confirmed");
        return data;
    }

    @Transactional
    public void completeWechatCallback(String ticket, String code) {
        if ("local".equals(wechatDriver)) {
            throw new ApiException("WECHAT_LOCAL_ONLY", "当前为本地微信模拟，请使用本地确认接口", 400);
        }
        if (wechatAppId.isBlank() || wechatAppSecret.isBlank()) {
            throw new ApiException("WECHAT_NOT_CONFIGURED", "微信开放平台尚未配置客户密钥", 422);
        }
        WechatTicket row = tickets.findAll().stream().filter(t -> ticket.equals(t.getTicket())).findFirst()
                .orElseThrow(() -> new ApiException("WECHAT_TICKET_EXPIRED", "二维码不存在或已过期", 400));
        if (row.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException("WECHAT_TICKET_EXPIRED", "二维码已过期，请刷新", 400);
        }
        try {
            row.setOpenid(dispatcher.wechatOpenid(wechatAppId, wechatAppSecret, code));
        } catch (Exception ex) {
            throw new ApiException("WECHAT_LOGIN_FAILED", "微信登录失败：" + ex.getMessage(), 401);
        }
        row.setStatus("confirmed");
        tickets.save(row);
    }

    @Transactional
    public void changePassword(AppUser user, String oldPassword, String newPassword, String confirm) {
        if (!newPassword.equals(confirm)) throw new ApiException("PASSWORD_CONFIRM_MISMATCH", "两次输入的新密码不一致", 422);
        if (!encoder.matches(oldPassword, user.getPassword())) throw new ApiException("OLD_PASSWORD_INCORRECT", "原密码错误", 422);
        if (newPassword.equals(oldPassword)) throw new ApiException("PASSWORD_RULE_FAILED", "新密码不能与当前密码相同", 422);
        if (!newPassword.matches("^(?=.*[A-Za-z])(?=.*\\d).{8,}$")) {
            throw new ApiException("PASSWORD_RULE_FAILED", "新密码不少于 8 位，且同时包含字母和数字", 422);
        }
        user.setPassword(encoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.setSessionVersion(user.getSessionVersion() + 1);
        users.save(user);
        audit.ok("change_password", "auth", "user", user.getId());
    }

    public Map<String, Object> platformLogin(String loginName, String password) {
        PlatformAdmin admin = admins.findAll().stream().filter(a -> loginName.equals(a.getLoginName())).findFirst().orElse(null);
        if (admin == null || !encoder.matches(password, admin.getPassword()) || !"active".equals(admin.getStatus())) {
            throw new ApiException("INVALID_CREDENTIALS", "用户名或密码错误", 401);
        }
        String token = jwt.issue("platform", admin.getId(), null, admin.getSessionVersion(), "pc");
        return Map.of("token", token, "admin", Map.of("id", admin.getId(), "login_name", admin.getLoginName(), "name", admin.getName()));
    }

    public AppUser findUser(Long tenantId, String loginName) {
        return users.findAll().stream()
                .filter(u -> tenantId.equals(u.getTenantId()) && loginName.equals(u.getLoginName()))
                .findFirst().orElse(null);
    }

    public AppUser currentUser() {
        Long id = TenantContext.userId();
        if (id == null) throw new ApiException("UNAUTHENTICATED", "未登录或登录已失效", 401);
        return users.findById(id).orElseThrow(() -> new ApiException("UNAUTHENTICATED", "未登录或登录已失效", 401));
    }

    @Transactional
    public void logout(AppUser user) {
        user.setSessionVersion((user.getSessionVersion() == null ? 1 : user.getSessionVersion()) + 1);
        users.save(user);
        audit.ok("logout", "auth", "user", user.getId());
    }

    @Transactional
    public Map<String, Object> wecomLogin(String tenantCode, String wecomUserid, String client) {
        Tenant tenant = requireTenant(tenantCode);
        TenantContext.set(tenant.getId(), null, client, TenantContext.requestId());
        if (wecomUserid == null || wecomUserid.isBlank()) {
            throw new ApiException("VALIDATION_FAILED", "企业微信登录凭证必填", 422);
        }
        String userid = wecomUserid;
        if (!"local".equals(wecomDriver)) {
            if (wecomCorpId.isBlank() || wecomSecret.isBlank()) {
                throw new ApiException("WECOM_NOT_CONFIGURED", "企业微信尚未配置客户密钥", 422);
            }
            try {
                userid = dispatcher.wecomUserid(wecomCorpId, wecomSecret, wecomUserid);
            } catch (Exception ex) {
                throw new ApiException("WECOM_LOGIN_FAILED", "企业微信登录失败：" + ex.getMessage(), 401);
            }
        }
        String bound = userid;
        AppUser user = users.findAll().stream()
                .filter(u -> tenant.getId().equals(u.getTenantId()) && bound.equals(u.getWecomUserid()))
                .findFirst().orElse(null);
        if (user == null) {
            audit.record("login_failed", "auth", null, null, null, null, "failure", "企业微信未绑定", "wecom");
            throw new ApiException("LOGIN_NOT_BOUND", "该企业微信尚未绑定账号，请联系系统管理员", 403);
        }
        return issue(user, client, "wecom");
    }

    @Transactional
    public void resetPasswordBySms(String tenantCode, String phone, String code, String newPassword, String confirm) {
        if (!newPassword.equals(confirm)) throw new ApiException("PASSWORD_CONFIRM_MISMATCH", "两次输入的新密码不一致", 422);
        if (!newPassword.matches("^(?=.*[A-Za-z])(?=.*\\d).{8,}$")) {
            throw new ApiException("PASSWORD_RULE_FAILED", "新密码不少于 8 位，且同时包含字母和数字", 422);
        }
        Tenant tenant = requireTenant(tenantCode);
        SmsCode row = smsCodes.findAll().stream()
                .filter(item -> tenant.getId().equals(item.getTenantId()) && phone.equals(item.getPhone())
                        && "reset".equals(item.getPurpose()) && item.getUsedAt() == null)
                .reduce((a, b) -> b).orElse(null);
        if (row == null || row.getExpiresAt().isBefore(Instant.now()) || !encoder.matches(code, row.getCodeHash())) {
            throw new ApiException("SMS_CODE_INVALID", "验证码无效或已过期", 401);
        }
        AppUser user = users.findAll().stream()
                .filter(u -> tenant.getId().equals(u.getTenantId()) && phone.equals(u.getPhone()))
                .findFirst().orElseThrow(() -> new ApiException("LOGIN_NOT_BOUND", "该手机号尚未绑定账号，请联系系统管理员", 403));
        row.setUsedAt(Instant.now());
        smsCodes.save(row);
        user.setPassword(encoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.setSessionVersion((user.getSessionVersion() == null ? 1 : user.getSessionVersion()) + 1);
        users.save(user);
        TenantContext.set(tenant.getId(), user.getId(), TenantContext.client(), TenantContext.requestId());
        audit.ok("reset_password", "auth", "user", user.getId());
    }
}
