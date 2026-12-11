package com.toyota.diagnostico.domain.model;

public final class AuditEventType {
    public static final String LOGIN_SUCCESS = "LOGIN_SUCCESS";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";
    public static final String LOGOUT = "LOGOUT";
    public static final String BOOTSTRAP_ADMIN_CREATED = "BOOTSTRAP_ADMIN_CREATED";

    private AuditEventType() {
    }
}
