package com.timesheet.repo;

import com.timesheet.domain.PlatformAdmin;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformAdminRepository extends JpaRepository<PlatformAdmin, Long> {
}
