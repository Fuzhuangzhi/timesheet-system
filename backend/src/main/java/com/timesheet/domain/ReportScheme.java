package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "report_schemes")
public class ReportScheme extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "name")
    private String name;
    @Column(name = "owner_id")
    private Long ownerId;
    @Column(name = "metric_scope")
    private String metricScope;
    @Column(name = "dimensions", columnDefinition = "text")
    private String dimensions;
    @Column(name = "fields", columnDefinition = "text")
    private String fields;
    @Column(name = "filters", columnDefinition = "text")
    private String filters;
    @Column(name = "display_type")
    private String displayType;
    @Column(name = "share_scope")
    private String shareScope;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public String getMetricScope() { return metricScope; }
    public void setMetricScope(String metricScope) { this.metricScope = metricScope; }
    public String getDimensions() { return dimensions; }
    public void setDimensions(String dimensions) { this.dimensions = dimensions; }
    public String getFields() { return fields; }
    public void setFields(String fields) { this.fields = fields; }
    public String getFilters() { return filters; }
    public void setFilters(String filters) { this.filters = filters; }
    public String getDisplayType() { return displayType; }
    public void setDisplayType(String displayType) { this.displayType = displayType; }
    public String getShareScope() { return shareScope; }
    public void setShareScope(String shareScope) { this.shareScope = shareScope; }
}