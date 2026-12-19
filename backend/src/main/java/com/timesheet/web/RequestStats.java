package com.timesheet.web;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;

@Component
public class RequestStats {
    private final AtomicLong calls = new AtomicLong();

    public void increment() {
        calls.incrementAndGet();
    }

    public long calls() {
        return calls.get();
    }
}
