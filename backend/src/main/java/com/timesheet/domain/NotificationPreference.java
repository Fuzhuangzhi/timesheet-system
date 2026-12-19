package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "notification_preferences")
public class NotificationPreference extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "channel")
    private String channel;
    @Column(name = "enabled")
    private Boolean enabled;
    @Column(name = "events", columnDefinition = "text")
    private String events;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public String getEvents() { return events; }
    public void setEvents(String events) { this.events = events; }
}