package com.timesheet.repo;

import com.timesheet.domain.StorageConfig;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StorageConfigRepository extends JpaRepository<StorageConfig, Long> {
}
