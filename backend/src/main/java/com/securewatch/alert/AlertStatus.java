package com.securewatch.alert;

public enum AlertStatus {
    OPEN, INVESTIGATING, RESOLVED, FALSE_POSITIVE;

    /** Still needs work, so new matching events are added to it. */
    public boolean isActive() {
        return this == OPEN || this == INVESTIGATING;
    }
}
