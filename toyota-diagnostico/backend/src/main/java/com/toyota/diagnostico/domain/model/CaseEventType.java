package com.toyota.diagnostico.domain.model;

public final class CaseEventType {
    public static final String CASE_CREATED = "CASE_CREATED";
    public static final String CASE_VIEWED = "CASE_VIEWED";
    public static final String CASE_STATE_CHANGED = "CASE_STATE_CHANGED";
    public static final String CASE_ESCALATED = "CASE_ESCALATED";
    public static final String FEEDBACK_REGISTERED = "FEEDBACK_REGISTERED";
    public static final String ATTACHMENT_DOWNLOADED = "ATTACHMENT_DOWNLOADED";

    private CaseEventType() {
    }
}
