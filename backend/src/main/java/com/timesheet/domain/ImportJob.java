package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "import_jobs")
public class ImportJob extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "list_key")
    private String listKey;
    @Column(name = "file_name")
    private String fileName;
    @Column(name = "total_rows")
    private Integer totalRows;
    @Column(name = "success_rows")
    private Integer successRows;
    @Column(name = "failed_rows")
    private Integer failedRows;
    @Column(name = "status")
    private String status;
    @Column(name = "error_file_path")
    private String errorFilePath;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getListKey() { return listKey; }
    public void setListKey(String listKey) { this.listKey = listKey; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public Integer getTotalRows() { return totalRows; }
    public void setTotalRows(Integer totalRows) { this.totalRows = totalRows; }
    public Integer getSuccessRows() { return successRows; }
    public void setSuccessRows(Integer successRows) { this.successRows = successRows; }
    public Integer getFailedRows() { return failedRows; }
    public void setFailedRows(Integer failedRows) { this.failedRows = failedRows; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getErrorFilePath() { return errorFilePath; }
    public void setErrorFilePath(String errorFilePath) { this.errorFilePath = errorFilePath; }
}