package com.timesheet.web;

import com.timesheet.common.ApiException;
import com.timesheet.common.TenantContext;
import com.timesheet.domain.ErrorLog;
import com.timesheet.repo.ErrorLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ApiAdvice {
    private final ErrorLogRepository errors;

    public ApiAdvice(ErrorLogRepository errors) {
        this.errors = errors;
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> api(ApiException ex) {
        return ResponseEntity.status(ex.getStatus()).body(error(ex.getCode(), ex.getMessage(), ex.getDetails()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> valid(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .findFirst().map(err -> err.getField() + " " + err.getDefaultMessage()).orElse("参数不合法");
        return ResponseEntity.badRequest().body(error("VALIDATION_FAILED", msg, null));
    }

    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<Map<String, Object>> missing(Exception ex) {
        return ResponseEntity.status(404).body(error("NOT_FOUND", "接口不存在", null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> other(Exception ex, HttpServletRequest request) {
        save(ex, request, 500);
        return ResponseEntity.status(500).body(error("INTERNAL_ERROR", "服务端异常，已写入错误日志", null));
    }

    public void save(Exception ex, HttpServletRequest request, int status) {
        try {
            ErrorLog log = new ErrorLog();
            log.setTenantId(TenantContext.tenantId());
            log.setRequestId(TenantContext.requestId());
            log.setMethod(request.getMethod());
            log.setPath(request.getRequestURI());
            log.setParams(mask(request.getQueryString()));
            log.setLevel("error");
            log.setStatusCode(status);
            log.setMessage(ex.getMessage());
            StringWriter sw = new StringWriter();
            ex.printStackTrace(new PrintWriter(sw));
            String stack = sw.toString();
            log.setStack(stack.length() > 8000 ? stack.substring(0, 8000) : stack);
            log.setUserId(TenantContext.userId());
            log.setClient(TenantContext.client());
            log.setIp(request.getRemoteAddr());
            errors.save(log);
        } catch (Exception ignored) {
        }
    }

    private String mask(String raw) {
        if (raw == null) return null;
        return raw.replaceAll("(?i)(password|token|secret)=([^&]*)", "$1=***");
    }

    private Map<String, Object> error(String code, String message, Object details) {
        Map<String, Object> err = new LinkedHashMap<>();
        err.put("code", code);
        err.put("message", message);
        err.put("details", details == null ? Map.of() : details);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", err);
        body.put("request_id", TenantContext.requestId());
        return body;
    }
}
