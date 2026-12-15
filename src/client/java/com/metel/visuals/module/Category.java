package com.metel.visuals.module;

public enum Category {
    VISUALS("Visuals", "Visuals", "◈"),
    COMBAT("Combat", "Combat", "⚔"),
    HUD("HUD", "HUD", "◆"),
    UTILITY("Utility", "Utility", "⚙"),
    COSMETICS("Cosmetics", "Cosmetics", "✦"),
    PROFILES("Profiles", "Profiles", "★");

    private final String id;
    private final String displayName;
    private final String icon;

    Category(String id, String displayName, String icon) {
        this.id = id;
        this.displayName = displayName;
        this.icon = icon;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getIcon() {
        return icon;
    }
}
