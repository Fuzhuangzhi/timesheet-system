package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "timesheets")
public class Timesheet extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "project_id")
    private Long projectId;
    @Column(name = "work_date")
    private java.time.LocalDate workDate;
    @Column(name = "hours")
    private java.math.BigDecimal hours;
    @Column(name = "description")
    private String description;
    @Column(name = "status")
    private String status;
    @Column(name = "flow_version_id")
    private Long flowVersionId;
    @Column(name = "current_node_id")
    private String currentNodeId;
    @Column(name = "submitted_at")
    private java.time.Instant submittedAt;
    @Column(name = "node_entered_at")
    private java.time.Instant nodeEnteredAt;
    @Column(name = "is_overdue")
    private Boolean overdue;
    @Column(name = "pending_assignee")
    private Boolean pendingAssignee;
    @Column(name = "batch_id")
    private String batchId;
    @Column(name = "version")
    private Integer version;
    @Column(name = "pending_change", columnDefinition = "text")
    private String pendingChange;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getProjectId() { return projectId; }
    public void setProjectId(Long projectId) { this.projectId = projectId; }
    public java.time.LocalDate getWorkDate() { return workDate; }
    public void setWorkDate(java.time.LocalDate workDate) { this.workDate = workDate; }
    public java.math.BigDecimal getHours() { return hours; }
    public void setHours(java.math.BigDecimal hours) { this.hours = hours; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Long getFlowVersionId() { return flowVersionId; }
    public void setFlowVersionId(Long flowVersionId) { this.flowVersionId = flowVersionId; }
    public String getCurrentNodeId() { return currentNodeId; }
    public void setCurrentNodeId(String currentNodeId) { this.currentNodeId = currentNodeId; }
    public java.time.Instant getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(java.time.Instant submittedAt) { this.submittedAt = submittedAt; }
    public java.time.Instant getNodeEnteredAt() { return nodeEnteredAt; }
    public void setNodeEnteredAt(java.time.Instant nodeEnteredAt) { this.nodeEnteredAt = nodeEnteredAt; }
    public Boolean getOverdue() { return overdue; }
    public void setOverdue(Boolean overdue) { this.overdue = overdue; }
    public Boolean getPendingAssignee() { return pendingAssignee; }
    public void setPendingAssignee(Boolean pendingAssignee) { this.pendingAssignee = pendingAssignee; }
    public String getBatchId() { return batchId; }
    public void setBatchId(String batchId) { this.batchId = batchId; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public String getPendingChange() { return pendingChange; }
    public void setPendingChange(String pendingChange) { this.pendingChange = pendingChange; }
}