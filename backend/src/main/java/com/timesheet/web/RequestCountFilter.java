package com.timesheet.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class RequestCountFilter extends OncePerRequestFilter {
    private final RequestStats stats;

    public RequestCountFilter(RequestStats stats) {
        this.stats = stats;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (request.getRequestURI() != null && request.getRequestURI().startsWith("/api/")) {
            stats.increment();
        }
        filterChain.doFilter(request, response);
    }
}
