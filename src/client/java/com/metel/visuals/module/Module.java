package com.metel.visuals.module;

import com.metel.visuals.ui.NotificationManager;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    private final String id;
    private final String name;
    private final String description;
    private final String icon;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList<>();

    private boolean enabled;
    private boolean favorite;
    private float toggleAnim;
    private float hoverAnim;
    private int keyBind = -1;

    protected Module(String id, String name, String description, String icon, Category category, boolean defaultEnabled) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.icon = icon;
        this.category = category;
        this.enabled = defaultEnabled;
        this.toggleAnim = defaultEnabled ? 1f : 0f;
    }

    protected <T extends Setting<?>> T addSetting(T setting) {
        settings.add(setting);
        return setting;
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    public void setEnabled(boolean enabled) {
        if (this.enabled == enabled) return;
        this.enabled = enabled;
        NotificationManager.push(name, enabled);
        if (enabled) {
            onEnable();
        } else {
            onDisable();
        }
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }

    public void onTick() {
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getIcon() {
        return icon;
    }

    public Category getCategory() {
        return category;
    }

    public List<Setting<?>> getSettings() {
        return settings;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public float getToggleAnim() {
        return toggleAnim;
    }

    public void stepAnimations(boolean hovered, float speed) {
        float targetToggle = enabled ? 1f : 0f;
        toggleAnim += (targetToggle - toggleAnim) * speed;
        float targetHover = hovered ? 1f : 0f;
        hoverAnim += (targetHover - hoverAnim) * speed;
    }

    public float getHoverAnim() {
        return hoverAnim;
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public void toggleFavorite() {
        this.favorite = !this.favorite;
    }

    public int getKeyBind() {
        return keyBind;
    }

    public void setKeyBind(int keyBind) {
        this.keyBind = keyBind;
    }
}
