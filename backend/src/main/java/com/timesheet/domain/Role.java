package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "roles", uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id", "code"}))
public class Role extends Audited {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "code")
    private String code;
    @Column(name = "name")
    private String name;
    @Column(name = "is_builtin")
    private Boolean builtin;
    @Column(name = "status")
    private String status;
    @Column(name = "data_scope")
    private String dataScope;
    @Column(name = "data_scope_values", columnDefinition = "text")
    private String dataScopeValues;
    @Column(name = "permissions", columnDefinition = "text")
    private String permissions;
    @Column(name = "menus", columnDefinition = "text")
    private String menus;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Boolean getBuiltin() { return builtin; }
    public void setBuiltin(Boolean builtin) { this.builtin = builtin; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDataScope() { return dataScope; }
    public void setDataScope(String dataScope) { this.dataScope = dataScope; }
    public String getDataScopeValues() { return dataScopeValues; }
    public void setDataScopeValues(String dataScopeValues) { this.dataScopeValues = dataScopeValues; }
    public String getPermissions() { return permissions; }
    public void setPermissions(String permissions) { this.permissions = permissions; }
    public String getMenus() { return menus; }
    public void setMenus(String menus) { this.menus = menus; }
}