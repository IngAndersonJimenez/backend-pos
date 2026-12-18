package com.codevision.pos.config.schema;

public class TenantContext {
    private static final ThreadLocal<String> CURRENT_TENANT = new ThreadLocal<>();
    private static final ThreadLocal<Integer> CURRENT_IDENTIFIER = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_FIRST_NAME = new ThreadLocal<>();
    private static final ThreadLocal<String> CURRENT_LAST_NAME = new ThreadLocal<>();

    public static void setCurrentTenant(String tenant) {
        CURRENT_TENANT.set(tenant);
    }

    public static String getCurrentTenant() {
        return CURRENT_TENANT.get();
    }

    public static void setCurrentIdentifier(Integer identifier) {
        CURRENT_IDENTIFIER.set(identifier);
    }

    public static Integer getCurrentIdentifier() {
        return CURRENT_IDENTIFIER.get();
    }

    public static void setCurrentFirstName(String firstName) {
        CURRENT_FIRST_NAME.set(firstName);
    }

    public static String getCurrentFirstName() {
        return CURRENT_FIRST_NAME.get();
    }

    public static void setCurrentLastName(String lastName) {
        CURRENT_LAST_NAME.set(lastName);
    }

    public static String getCurrentLastName() {
        return CURRENT_LAST_NAME.get();
    }

    public static void clear() {
        CURRENT_TENANT.remove();
        CURRENT_IDENTIFIER.remove();
        CURRENT_FIRST_NAME.remove();
        CURRENT_LAST_NAME.remove();
    }
}
