package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "approval_tasks")
public class ApprovalTask extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "timesheet_id")
    private Long timesheetId;
    @Column(name = "node_id")
    private String nodeId;
    @Column(name = "assignee_id")
    private Long assigneeId;
    @Column(name = "original_assignee_id")
    private Long originalAssigneeId;
    @Column(name = "status")
    private String status;
    @Column(name = "transferred")
    private Boolean transferred;
    @Column(name = "due_at")
    private java.time.Instant dueAt;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getTimesheetId() { return timesheetId; }
    public void setTimesheetId(Long timesheetId) { this.timesheetId = timesheetId; }
    public String getNodeId() { return nodeId; }
    public void setNodeId(String nodeId) { this.nodeId = nodeId; }
    public Long getAssigneeId() { return assigneeId; }
    public void setAssigneeId(Long assigneeId) { this.assigneeId = assigneeId; }
    public Long getOriginalAssigneeId() { return originalAssigneeId; }
    public void setOriginalAssigneeId(Long originalAssigneeId) { this.originalAssigneeId = originalAssigneeId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Boolean getTransferred() { return transferred; }
    public void setTransferred(Boolean transferred) { this.transferred = transferred; }
    public java.time.Instant getDueAt() { return dueAt; }
    public void setDueAt(java.time.Instant dueAt) { this.dueAt = dueAt; }
}