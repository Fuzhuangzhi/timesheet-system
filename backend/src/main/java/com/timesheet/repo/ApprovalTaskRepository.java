package com.timesheet.repo;

import com.timesheet.domain.ApprovalTask;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalTaskRepository extends JpaRepository<ApprovalTask, Long> {
}
