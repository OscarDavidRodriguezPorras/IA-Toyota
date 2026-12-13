package com.toyota.diagnostico.domain.model;

public final class AdminEventType {
    public static final String ACCESS_DENIED = "ACCESS_DENIED";

    public static final String PLANT_CREATED = "PLANT_CREATED";
    public static final String PLANT_UPDATED = "PLANT_UPDATED";
    public static final String PLANT_DEACTIVATED = "PLANT_DEACTIVATED";

    public static final String LINE_CREATED = "LINE_CREATED";
    public static final String LINE_UPDATED = "LINE_UPDATED";
    public static final String LINE_DEACTIVATED = "LINE_DEACTIVATED";

    public static final String ASSET_CREATED = "ASSET_CREATED";
    public static final String ASSET_UPDATED = "ASSET_UPDATED";
    public static final String ASSET_DEACTIVATED = "ASSET_DEACTIVATED";

    public static final String USER_CREATED = "USER_CREATED";
    public static final String USER_UPDATED = "USER_UPDATED";
    public static final String USER_DISABLED = "USER_DISABLED";
    public static final String USER_ROLES_CHANGED = "USER_ROLES_CHANGED";
    public static final String USER_PLANTS_CHANGED = "USER_PLANTS_CHANGED";
    public static final String USER_ASSETS_CHANGED = "USER_ASSETS_CHANGED";
    public static final String USER_PASSWORD_RESET = "USER_PASSWORD_RESET";

    private AdminEventType() {
    }
}
