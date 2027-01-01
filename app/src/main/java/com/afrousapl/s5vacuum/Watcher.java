package com.afrousapl.s5vacuum;

/** Decides what a change of the vacuum's status means. No Android classes, so it can be tested on a PC. */
final class Watcher {
    static final int NONE = 0, FINISHED = 1, STOPPED = 2, ERROR = 3, END = 4;
    private boolean cleaned, inError;
    /** The user pressed Stop in this app, a widget or the notification, so "it has stopped" is no news. */
    private static volatile boolean told;
    static void told(String path, String body) {
        if (path.endsWith("/BasicControlCapability")) told = body != null && body.contains("\"stop\"");
        else if (path.endsWith("/ZoneCleaningCapability") || path.endsWith("/MapSegmentationCapability")) told = false;
    }

    private int waiting, idle, full, errors;

    /** Called about every 10 seconds. END means stop watching without telling the user anything. */
    int step(String status, String flag, int battery) {
        if ("error".equals(status)) {
            if (!inError) { inError = true; errors = 0; return ERROR; }
            return ++errors >= 360 ? END : NONE;                       // an hour with nobody helping
        }
        boolean after = inError;
        inError = false;
        switch (status) {
            case "cleaning": cleaned = true; idle = full = 0; return NONE;
            case "paused": if (!cleaned) break; idle = 0; return NONE;
            case "returning": if (!cleaned) break; idle = 0; return NONE;
            case "docked":
                if (after) return END;                                 // carried back after a problem
                if (!cleaned) break;
                // Recharging in the middle of a clean. Once full it should have left again.
                if ("resumable".equals(flag) && (battery < 95 || ++full < 6)) return NONE;
                return FINISHED;
            case "idle":
                if (!cleaned && !after) break;
                return ++idle >= 2 ? (after || told ? END : STOPPED) : keep(after);
            default: if (!cleaned) break; return NONE;
        }
        return ++waiting >= 12 ? END : NONE;                           // the clean never started
    }
    private int keep(boolean after) { inError = after; return NONE; }
}
