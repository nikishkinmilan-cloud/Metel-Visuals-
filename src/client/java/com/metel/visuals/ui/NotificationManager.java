package com.metel.visuals.ui;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Lightweight, lock-free notification queue for module toggle feedback in HudOverlay.
 */
public final class NotificationManager {
    public static final class Entry {
        public final String title;
        public final boolean enabled;
        public final long createdAt;
        public final long durationMs;
        public float anim = 0f;

        Entry(String title, boolean enabled, long durationMs) {
            this.title = title;
            this.enabled = enabled;
            this.createdAt = System.currentTimeMillis();
            this.durationMs = durationMs;
        }
    }

    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static volatile boolean suppressed = false;

    private NotificationManager() {
    }

    public static void setSuppressed(boolean suppress) {
        suppressed = suppress;
    }

    public static synchronized void push(String title, boolean enabled) {
        if (suppressed || title == null || title.isEmpty()) return;
        ENTRIES.removeIf(e -> e.title.equals(title));
        ENTRIES.add(new Entry(title, enabled, 2100L));
        if (ENTRIES.size() > 5) {
            ENTRIES.remove(0);
        }
    }

    public static synchronized List<Entry> snapshot() {
        long now = System.currentTimeMillis();
        Iterator<Entry> it = ENTRIES.iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            if (now - e.createdAt > e.durationMs + 350L) {
                it.remove();
            }
        }
        return new ArrayList<>(ENTRIES);
    }
}
