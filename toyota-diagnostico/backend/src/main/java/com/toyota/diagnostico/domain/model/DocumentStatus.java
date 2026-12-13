package com.toyota.diagnostico.domain.model;

public enum DocumentStatus {
    BORRADOR,
    EN_REVISION,
    VIGENTE,
    OBSOLETO;

    /** BORRADOR -> EN_REVISION -> VIGENTE -> OBSOLETO; una revisión puede devolverse a BORRADOR. */
    public static boolean canTransition(DocumentStatus from, DocumentStatus to) {
        return switch (from) {
            case BORRADOR -> to == EN_REVISION || to == OBSOLETO;
            case EN_REVISION -> to == VIGENTE || to == BORRADOR;
            case VIGENTE -> to == OBSOLETO;
            case OBSOLETO -> false;
        };
    }
}
