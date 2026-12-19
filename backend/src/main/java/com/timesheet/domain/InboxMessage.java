package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "notifications")
public class InboxMessage extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "event")
    private String event;
    @Column(name = "title")
    private String title;
    @Column(name = "content")
    private String content;
    @Column(name = "timesheet_id")
    private Long timesheetId;
    @Column(name = "read_at")
    private java.time.Instant readAt;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getEvent() { return event; }
    public void setEvent(String event) { this.event = event; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Long getTimesheetId() { return timesheetId; }
    public void setTimesheetId(Long timesheetId) { this.timesheetId = timesheetId; }
    public java.time.Instant getReadAt() { return readAt; }
    public void setReadAt(java.time.Instant readAt) { this.readAt = readAt; }
}