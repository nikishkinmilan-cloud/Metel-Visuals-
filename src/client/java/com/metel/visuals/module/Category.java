package com.metel.visuals.module;

public enum Category {
    VISUALS("Visuals", "Visuals", "★"),
    HUD("HUD", "HUD", "◆"),
    EFFECTS("Effects", "Effects", "❄"),
    MISC("Misc", "Misc", "⚙"),
    PROFILES("Profiles", "Профили", "◈"),
    // Legacy aliases kept so older module definitions compile cleanly
    COMBAT("Combat", "Combat", "⚔"),
    UTILITY("Utility", "Utility", "⚙"),
    COSMETICS("Cosmetics", "Cosmetics", "✦");

    public static final Category[] MENU_TABS = new Category[]{
            VISUALS, HUD, EFFECTS, MISC, PROFILES
    };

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
