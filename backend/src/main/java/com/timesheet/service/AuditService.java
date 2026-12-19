package com.timesheet.service;

import com.timesheet.common.Jsons;
import com.timesheet.common.TenantContext;
import com.timesheet.domain.AppUser;
import com.timesheet.domain.AuditLog;
import com.timesheet.repo.AppUserRepository;
import com.timesheet.repo.AuditLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Map;

@Service
public class AuditService {
    private final AuditLogRepository logs;
    private final AppUserRepository users;

    public AuditService(AuditLogRepository logs, AppUserRepository users) {
        this.logs = logs;
        this.users = users;
    }

    public void record(String action, String module, String targetType, Long targetId, Object before, Object after, String result, String message, String loginMethod) {
        AuditLog log = new AuditLog();
        log.setTenantId(TenantContext.tenantId());
        log.setOperatorId(TenantContext.userId());
        if (TenantContext.userId() != null) {
            users.findById(TenantContext.userId()).ifPresent(user -> log.setOperatorName(display(user)));
        }
        log.setClient(TenantContext.client());
        log.setModule(module);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setBeforeData(before == null ? null : Jsons.write(scrub(before)));
        log.setAfterData(after == null ? null : Jsons.write(scrub(after)));
        log.setIp(ip());
        log.setResult(result == null ? "success" : result);
        log.setMessage(message);
        log.setLoginMethod(loginMethod);
        log.setCreatedBy(TenantContext.userId());
        log.setUpdatedBy(TenantContext.userId());
        logs.save(log);
    }

    public void ok(String action, String module, String targetType, Long targetId) {
        record(action, module, targetType, targetId, null, null, "success", null, null);
    }

    private Object scrub(Object value) {
        if (value instanceof Map<?, ?> map) {
            java.util.LinkedHashMap<String, Object> copy = new java.util.LinkedHashMap<>();
            map.forEach((k, v) -> {
                String key = String.valueOf(k).toLowerCase();
                if (key.contains("password") || key.contains("secret") || key.contains("token") || key.equals("code")) {
                    copy.put(String.valueOf(k), "***");
                } else {
                    copy.put(String.valueOf(k), v);
                }
            });
            return copy;
        }
        return value;
    }

    private String display(AppUser user) {
        String nick = user.getNickname() == null || user.getNickname().isBlank() ? user.getName() : user.getNickname();
        return nick + " / " + user.getLoginName();
    }

    private String ip() {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes servlet) {
            HttpServletRequest req = servlet.getRequest();
            return req.getRemoteAddr();
        }
        return null;
    }
}
