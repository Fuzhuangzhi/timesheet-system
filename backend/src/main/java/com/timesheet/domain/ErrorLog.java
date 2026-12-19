package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "error_logs")
public class ErrorLog extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id")
    private Long tenantId;
    @Column(name = "request_id")
    private String requestId;
    @Column(name = "method")
    private String method;
    @Column(name = "path")
    private String path;
    @Column(name = "params", columnDefinition = "text")
    private String params;
    @Column(name = "level")
    private String level;
    @Column(name = "status_code")
    private Integer statusCode;
    @Column(name = "message")
    private String message;
    @Column(name = "stack", columnDefinition = "text")
    private String stack;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "client")
    private String client;
    @Column(name = "ip")
    private String ip;
    @Column(name = "duration_ms")
    private Integer durationMs;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getParams() { return params; }
    public void setParams(String params) { this.params = params; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public Integer getStatusCode() { return statusCode; }
    public void setStatusCode(Integer statusCode) { this.statusCode = statusCode; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getStack() { return stack; }
    public void setStack(String stack) { this.stack = stack; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getClient() { return client; }
    public void setClient(String client) { this.client = client; }
    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }
    public Integer getDurationMs() { return durationMs; }
    public void setDurationMs(Integer durationMs) { this.durationMs = durationMs; }
}