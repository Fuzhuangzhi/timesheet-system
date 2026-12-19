package com.timesheet.repo;

import com.timesheet.domain.MonitorSample;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MonitorSampleRepository extends JpaRepository<MonitorSample, Long> {
}
