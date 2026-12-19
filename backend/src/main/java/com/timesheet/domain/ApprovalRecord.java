package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "approval_records")
public class ApprovalRecord extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "timesheet_id")
    private Long timesheetId;
    @Column(name = "node_id")
    private String nodeId;
    @Column(name = "operator_id")
    private Long operatorId;
    @Column(name = "action")
    private String action;
    @Column(name = "comment")
    private String comment;
    @Column(name = "transferred_from")
    private Long transferredFrom;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getTimesheetId() { return timesheetId; }
    public void setTimesheetId(Long timesheetId) { this.timesheetId = timesheetId; }
    public String getNodeId() { return nodeId; }
    public void setNodeId(String nodeId) { this.nodeId = nodeId; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public Long getTransferredFrom() { return transferredFrom; }
    public void setTransferredFrom(Long transferredFrom) { this.transferredFrom = transferredFrom; }
}