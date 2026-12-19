package com.timesheet.repo;

import com.timesheet.domain.ApprovalFlowVersion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalFlowVersionRepository extends JpaRepository<ApprovalFlowVersion, Long> {
}
