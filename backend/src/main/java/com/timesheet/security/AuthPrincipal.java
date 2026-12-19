package com.timesheet.security;

public record AuthPrincipal(String type, Long id, Long tenantId, int sessionVersion, String client) {
    public boolean platform() { return "platform".equals(type); }
}
