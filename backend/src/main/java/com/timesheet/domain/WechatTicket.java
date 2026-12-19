package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "wechat_tickets")
public class WechatTicket {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "ticket")
    private String ticket;
    @Column(name = "status")
    private String status;
    @Column(name = "openid")
    private String openid;
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "expires_at")
    private java.time.Instant expiresAt;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getTicket() { return ticket; }
    public void setTicket(String ticket) { this.ticket = ticket; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getOpenid() { return openid; }
    public void setOpenid(String openid) { this.openid = openid; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public java.time.Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(java.time.Instant expiresAt) { this.expiresAt = expiresAt; }
}