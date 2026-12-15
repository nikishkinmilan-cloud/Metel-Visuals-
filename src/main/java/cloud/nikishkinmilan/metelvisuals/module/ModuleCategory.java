package cloud.nikishkinmilan.metelvisuals.module;

/**
 * ClickGUI panel grouping. Order of the constants defines panel order.
 */
public enum ModuleCategory {
    RENDER("Render"),
    MOVEMENT("Movement"),
    COMBAT("Combat"),
    MISC("Misc");

    private final String displayName;

    ModuleCategory(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
