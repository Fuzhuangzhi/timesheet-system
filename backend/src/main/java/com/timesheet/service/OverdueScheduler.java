package com.timesheet.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OverdueScheduler {
    private final WorkflowService workflow;

    public OverdueScheduler(WorkflowService workflow) {
        this.workflow = workflow;
    }

    @Scheduled(fixedDelay = 60000)
    public void scan() {
        workflow.scanOverdue();
    }
}
