package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "notification_channels")
public class NotificationChannel extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "channel")
    private String channel;
    @Column(name = "enabled")
    private Boolean enabled;
    @Column(name = "driver")
    private String driver;
    @Column(name = "config_encrypted", columnDefinition = "text")
    private String configEncrypted;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public String getDriver() { return driver; }
    public void setDriver(String driver) { this.driver = driver; }
    public String getConfigEncrypted() { return configEncrypted; }
    public void setConfigEncrypted(String configEncrypted) { this.configEncrypted = configEncrypted; }
}