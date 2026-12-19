package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "system_settings")
public class SystemSetting extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "setting_key")
    private String settingKey;
    @Column(name = "value", columnDefinition = "text")
    private String value;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getSettingKey() { return settingKey; }
    public void setSettingKey(String settingKey) { this.settingKey = settingKey; }
    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
}