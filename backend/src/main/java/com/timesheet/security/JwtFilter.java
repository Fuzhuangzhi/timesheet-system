package com.timesheet.security;

import com.timesheet.common.TenantContext;
import com.timesheet.domain.AppUser;
import com.timesheet.domain.PlatformAdmin;
import com.timesheet.domain.Tenant;
import com.timesheet.repo.AppUserRepository;
import com.timesheet.repo.PlatformAdminRepository;
import com.timesheet.repo.TenantRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Component
public class JwtFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    private final AppUserRepository users;
    private final TenantRepository tenants;
    private final PlatformAdminRepository admins;

    public JwtFilter(JwtService jwt, AppUserRepository users, TenantRepository tenants, PlatformAdminRepository admins) {
        this.jwt = jwt;
        this.users = users;
        this.tenants = tenants;
        this.admins = admins;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = request.getHeader("X-Request-Id");
        if (requestId == null || requestId.isBlank()) requestId = UUID.randomUUID().toString();
        response.setHeader("X-Request-Id", requestId);
        String client = request.getHeader("X-Client");
        if (client == null || client.isBlank()) client = "pc";
        TenantContext.set(null, null, client, requestId);
        try {
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                try {
                    Claims claims = jwt.parse(header.substring(7));
                    String type = claims.get("typ", String.class);
                    Long id = Long.valueOf(claims.getSubject());
                    int sv = claims.get("sv", Integer.class);
                    if ("platform".equals(type)) {
                        PlatformAdmin admin = admins.findById(id).orElse(null);
                        if (admin != null && "active".equals(admin.getStatus()) && admin.getSessionVersion() != null && admin.getSessionVersion() == sv) {
                            var principal = new AuthPrincipal("platform", id, null, sv, client);
                            SecurityContextHolder.getContext().setAuthentication(
                                    new UsernamePasswordAuthenticationToken(principal, null, List.of()));
                            TenantContext.set(null, null, client, requestId);
                        }
                    } else {
                        AppUser user = users.findById(id).orElse(null);
                        if (user != null && "active".equals(user.getStatus())
                                && user.getSessionVersion() != null && user.getSessionVersion() == sv) {
                            Tenant tenant = tenants.findById(user.getTenantId()).orElse(null);
                            if (tenant != null && "active".equals(tenant.getStatus())) {
                                var principal = new AuthPrincipal("user", id, user.getTenantId(), sv, client);
                                SecurityContextHolder.getContext().setAuthentication(
                                        new UsernamePasswordAuthenticationToken(principal, null, List.of()));
                                TenantContext.set(user.getTenantId(), user.getId(), client, requestId);
                            }
                        }
                    }
                } catch (Exception ignored) {
                    SecurityContextHolder.clearContext();
                }
            }
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
            SecurityContextHolder.clearContext();
        }
    }
}
