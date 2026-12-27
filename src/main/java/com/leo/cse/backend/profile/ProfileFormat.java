package com.leo.cse.backend.profile;

public enum ProfileFormat {
    FREEWARE("Cave Story (freeware)"),
    LEGACY_PLUS("Cave Story+ (2011)"),
    KAGE_SAVE("Cave Story+ (2026) save"),
    KAGE_GLOBAL("Cave Story+ (2026) settings (Save.dat)"),
    KAGE_BINARY("Cave Story+ (2026) binary compatibility file (unsupported)"),
    KAGE_BINARY_SLOT("Cave Story+ (2026) binary slot (unsupported)"),
    UNKNOWN("Unknown");

    private final String displayName;

    ProfileFormat(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isSupported() {
        return this != KAGE_BINARY && this != KAGE_BINARY_SLOT && this != UNKNOWN;
    }
}
