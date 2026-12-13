package com.toyota.diagnostico.domain.model;

public final class WorkflowEventType {
    public static final String CASE_REVIEW_STARTED = "CASE_REVIEW_STARTED";
    public static final String OPINION_REGISTERED = "OPINION_REGISTERED";
    public static final String CASE_RESOLVED = "CASE_RESOLVED";
    public static final String CASE_CLOSED = "CASE_CLOSED";
    public static final String CASE_REOPENED = "CASE_REOPENED";
    public static final String REOPEN_REQUESTED = "REOPEN_REQUESTED";
    public static final String REOPEN_APPROVED = "REOPEN_APPROVED";
    public static final String REOPEN_REJECTED = "REOPEN_REJECTED";
    public static final String CASE_REASSIGNED = "CASE_REASSIGNED";

    public static final String DOCUMENT_REGISTERED = "DOCUMENT_REGISTERED";
    public static final String DOCUMENT_UPDATED = "DOCUMENT_UPDATED";
    public static final String DOCUMENT_SUBMITTED = "DOCUMENT_SUBMITTED";
    public static final String DOCUMENT_APPROVED = "DOCUMENT_APPROVED";
    public static final String DOCUMENT_RETURNED = "DOCUMENT_RETURNED";
    public static final String DOCUMENT_OBSOLETED = "DOCUMENT_OBSOLETED";
    public static final String DOCUMENT_VERSION_ADDED = "DOCUMENT_VERSION_ADDED";

    public static final String AUDIT_QUERIED = "AUDIT_QUERIED";
    public static final String CASE_TRACE_VIEWED = "CASE_TRACE_VIEWED";

    private WorkflowEventType() {
    }
}
