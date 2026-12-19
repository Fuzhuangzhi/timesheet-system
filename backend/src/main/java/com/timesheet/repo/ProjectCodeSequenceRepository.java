package com.timesheet.repo;

import com.timesheet.domain.ProjectCodeSequence;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectCodeSequenceRepository extends JpaRepository<ProjectCodeSequence, Long> {
}
