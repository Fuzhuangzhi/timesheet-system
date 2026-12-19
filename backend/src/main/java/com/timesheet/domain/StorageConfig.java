package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "storage_configs")
public class StorageConfig extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "storage_type_id")
    private Long storageTypeId;
    @Column(name = "name")
    private String name;
    @Column(name = "config_encrypted", columnDefinition = "text")
    private String configEncrypted;
    @Column(name = "base_path")
    private String basePath;
    @Column(name = "is_active")
    private Boolean active;
    @Column(name = "status")
    private String status;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getStorageTypeId() { return storageTypeId; }
    public void setStorageTypeId(Long storageTypeId) { this.storageTypeId = storageTypeId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getConfigEncrypted() { return configEncrypted; }
    public void setConfigEncrypted(String configEncrypted) { this.configEncrypted = configEncrypted; }
    public String getBasePath() { return basePath; }
    public void setBasePath(String basePath) { this.basePath = basePath; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}