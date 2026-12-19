package com.timesheet.repo;

import com.timesheet.domain.ApprovalRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalRecordRepository extends JpaRepository<ApprovalRecord, Long> {
}
