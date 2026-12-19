package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "dashboards")
public class Dashboard extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "name")
    private String name;
    @Column(name = "owner_id")
    private Long ownerId;
    @Column(name = "layout", columnDefinition = "text")
    private String layout;
    @Column(name = "widgets", columnDefinition = "text")
    private String widgets;
    @Column(name = "refresh_seconds")
    private Integer refreshSeconds;
    @Column(name = "published")
    private Boolean published;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public String getLayout() { return layout; }
    public void setLayout(String layout) { this.layout = layout; }
    public String getWidgets() { return widgets; }
    public void setWidgets(String widgets) { this.widgets = widgets; }
    public Integer getRefreshSeconds() { return refreshSeconds; }
    public void setRefreshSeconds(Integer refreshSeconds) { this.refreshSeconds = refreshSeconds; }
    public Boolean getPublished() { return published; }
    public void setPublished(Boolean published) { this.published = published; }
}