package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "attachments")
public class Attachment extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "timesheet_id")
    private Long timesheetId;
    @Column(name = "storage_config_id")
    private Long storageConfigId;
    @Column(name = "file_name")
    private String fileName;
    @Column(name = "storage_path")
    private String storagePath;
    @Column(name = "mime_type")
    private String mimeType;
    @Column(name = "size_bytes")
    private Long sizeBytes;
    @Column(name = "uploaded_by")
    private Long uploadedBy;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getTimesheetId() { return timesheetId; }
    public void setTimesheetId(Long timesheetId) { this.timesheetId = timesheetId; }
    public Long getStorageConfigId() { return storageConfigId; }
    public void setStorageConfigId(Long storageConfigId) { this.storageConfigId = storageConfigId; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getStoragePath() { return storagePath; }
    public void setStoragePath(String storagePath) { this.storagePath = storagePath; }
    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }
    public Long getSizeBytes() { return sizeBytes; }
    public void setSizeBytes(Long sizeBytes) { this.sizeBytes = sizeBytes; }
    public Long getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(Long uploadedBy) { this.uploadedBy = uploadedBy; }
}