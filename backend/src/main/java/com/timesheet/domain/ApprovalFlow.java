package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "approval_flows")
public class ApprovalFlow extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "name")
    private String name;
    @Column(name = "scope_type")
    private String scopeType;
    @Column(name = "scope_ids", columnDefinition = "text")
    private String scopeIds;
    @Column(name = "priority")
    private Integer priority;
    @Column(name = "status")
    private String status;
    @Column(name = "current_version")
    private Integer currentVersion;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getScopeType() { return scopeType; }
    public void setScopeType(String scopeType) { this.scopeType = scopeType; }
    public String getScopeIds() { return scopeIds; }
    public void setScopeIds(String scopeIds) { this.scopeIds = scopeIds; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getCurrentVersion() { return currentVersion; }
    public void setCurrentVersion(Integer currentVersion) { this.currentVersion = currentVersion; }
}