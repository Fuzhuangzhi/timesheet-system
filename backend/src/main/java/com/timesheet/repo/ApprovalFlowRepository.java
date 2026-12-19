package com.timesheet.repo;

import com.timesheet.domain.ApprovalFlow;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalFlowRepository extends JpaRepository<ApprovalFlow, Long> {
}
