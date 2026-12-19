package com.timesheet.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "monitor_samples")
public class MonitorSample {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "sampled_at")
    private java.time.Instant sampledAt;
    @Column(name = "cpu_percent")
    private Double cpuPercent;
    @Column(name = "memory_percent")
    private Double memoryPercent;
    @Column(name = "disk_percent")
    private Double diskPercent;
    @Column(name = "db_storage_bytes")
    private Long dbStorageBytes;
    @Column(name = "db_connections")
    private Integer dbConnections;
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public java.time.Instant getSampledAt() { return sampledAt; }
    public void setSampledAt(java.time.Instant sampledAt) { this.sampledAt = sampledAt; }
    public Double getCpuPercent() { return cpuPercent; }
    public void setCpuPercent(Double cpuPercent) { this.cpuPercent = cpuPercent; }
    public Double getMemoryPercent() { return memoryPercent; }
    public void setMemoryPercent(Double memoryPercent) { this.memoryPercent = memoryPercent; }
    public Double getDiskPercent() { return diskPercent; }
    public void setDiskPercent(Double diskPercent) { this.diskPercent = diskPercent; }
    public Long getDbStorageBytes() { return dbStorageBytes; }
    public void setDbStorageBytes(Long dbStorageBytes) { this.dbStorageBytes = dbStorageBytes; }
    public Integer getDbConnections() { return dbConnections; }
    public void setDbConnections(Integer dbConnections) { this.dbConnections = dbConnections; }
}