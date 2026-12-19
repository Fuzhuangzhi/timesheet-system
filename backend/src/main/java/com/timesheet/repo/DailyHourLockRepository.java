package com.timesheet.repo;

import com.timesheet.domain.DailyHourLock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DailyHourLockRepository extends JpaRepository<DailyHourLock, Long> {
}
