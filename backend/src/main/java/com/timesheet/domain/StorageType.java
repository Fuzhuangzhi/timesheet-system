package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "storage_types")
public class StorageType extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "name")
    private String name;
    @Column(name = "adapter")
    private String adapter;
    @Column(name = "parameter_schema", columnDefinition = "text")
    private String parameterSchema;
    @Column(name = "status")
    private String status;
    @Column(name = "is_example")
    private Boolean example;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAdapter() { return adapter; }
    public void setAdapter(String adapter) { this.adapter = adapter; }
    public String getParameterSchema() { return parameterSchema; }
    public void setParameterSchema(String parameterSchema) { this.parameterSchema = parameterSchema; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Boolean getExample() { return example; }
    public void setExample(Boolean example) { this.example = example; }
}