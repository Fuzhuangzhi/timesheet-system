package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "approval_flow_versions")
public class ApprovalFlowVersion extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "flow_id")
    private Long flowId;
    @Column(name = "version")
    private Integer version;
    @Column(name = "definition", columnDefinition = "text")
    private String definition;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getFlowId() { return flowId; }
    public void setFlowId(Long flowId) { this.flowId = flowId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getDefinition() { return definition; }
    public void setDefinition(String definition) { this.definition = definition; }
}