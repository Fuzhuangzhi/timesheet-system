package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "sms_codes")
public class SmsCode {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;
    @Column(name = "phone")
    private String phone;
    @Column(name = "code_hash")
    private String codeHash;
    @Column(name = "purpose")
    private String purpose;
    @Column(name = "expires_at")
    private java.time.Instant expiresAt;
    @Column(name = "used_at")
    private java.time.Instant usedAt;
    @Column(name = "attempt_count")
    private Integer attemptCount;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTenantId() { return tenantId; }
    public void setTenantId(Long tenantId) { this.tenantId = tenantId; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getCodeHash() { return codeHash; }
    public void setCodeHash(String codeHash) { this.codeHash = codeHash; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public java.time.Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(java.time.Instant expiresAt) { this.expiresAt = expiresAt; }
    public java.time.Instant getUsedAt() { return usedAt; }
    public void setUsedAt(java.time.Instant usedAt) { this.usedAt = usedAt; }
    public Integer getAttemptCount() { return attemptCount; }
    public void setAttemptCount(Integer attemptCount) { this.attemptCount = attemptCount; }
}