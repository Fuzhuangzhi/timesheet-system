package com.timesheet.common;

public final class TenantContext {
    private static final ThreadLocal<Long> TENANT = new ThreadLocal<>();
    private static final ThreadLocal<Long> USER = new ThreadLocal<>();
    private static final ThreadLocal<String> CLIENT = new ThreadLocal<>();
    private static final ThreadLocal<String> REQUEST_ID = new ThreadLocal<>();

    private TenantContext() {}

    public static void set(Long tenantId, Long userId, String client, String requestId) {
        TENANT.set(tenantId);
        USER.set(userId);
        CLIENT.set(client);
        REQUEST_ID.set(requestId);
    }

    public static Long tenantId() { return TENANT.get(); }
    public static Long userId() { return USER.get(); }
    public static String client() { return CLIENT.get() == null ? "pc" : CLIENT.get(); }
    public static String requestId() { return REQUEST_ID.get(); }

    public static void clear() {
        TENANT.remove();
        USER.remove();
        CLIENT.remove();
        REQUEST_ID.remove();
    }
}
