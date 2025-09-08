package com.mccloudsave.launcher;

/**
 * Enumeration of supported Minecraft launchers
 */
public enum LauncherType {
    VANILLA("Minecraft Launcher", "Official Minecraft Launcher"),
    CURSEFORGE("CurseForge", "CurseForge Launcher"),
    PRISM("Prism Launcher", "Prism Launcher"),
    TECHNIC("Technic Launcher", "Technic Platform Launcher"),
    UNKNOWN("Unknown", "Unknown or unsupported launcher");

    private final String displayName;
    private final String description;

    LauncherType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
