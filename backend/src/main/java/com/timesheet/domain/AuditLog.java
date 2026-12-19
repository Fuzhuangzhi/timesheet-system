package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "audit_logs")
public class AuditLog extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id")
    private Long tenantId;
    @Column(name = "operator_id")
    private Long operatorId;
    @Column(name = "operator_name")
    private String operatorName;
    @Column(name = "client")
    private String client;
    @Column(name = "module")
    private String module;
    @Column(name = "action")
    private String action;
    @Column(name = "target_type")
    private String targetType;
    @Column(name = "target_id")
    private Long targetId;
    @Column(name = "before_data", columnDefinition = "text")
    private String beforeData;
    @Column(name = "after_data", columnDefinition = "text")
    private String afterData;
    @Column(name = "ip")
    private String ip;
    @Column(name = "result")
    private String result;
    @Column(name = "login_method")
    private String loginMethod;
    @Column(name = "message")
    private String message;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }
    public String getClient() { return client; }
    public void setClient(String client) { this.client = client; }
    public String getModule() { return module; }
    public void setModule(String module) { this.module = module; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    public String getBeforeData() { return beforeData; }
    public void setBeforeData(String beforeData) { this.beforeData = beforeData; }
    public String getAfterData() { return afterData; }
    public void setAfterData(String afterData) { this.afterData = afterData; }
    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getLoginMethod() { return loginMethod; }
    public void setLoginMethod(String loginMethod) { this.loginMethod = loginMethod; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}