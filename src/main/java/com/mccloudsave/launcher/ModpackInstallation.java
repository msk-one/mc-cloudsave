package com.mccloudsave.launcher;

import java.nio.file.Path;

/**
 * Represents a specific modpack or instance installation within a launcher
 */
public class ModpackInstallation {
    private final String id;
    private final String name;
    private final LauncherType launcherType;
    private final Path instancePath;
    private final Path savesDirectory;
    private final String minecraftVersion;
    private final String modpackName;
    private final String modpackVersion;
    private final boolean isVanilla;
    private final boolean isValid;

    public ModpackInstallation(String id, String name, LauncherType launcherType, Path instancePath, 
                              Path savesDirectory, String minecraftVersion, String modpackName, 
                              String modpackVersion, boolean isVanilla, boolean isValid) {
        this.id = id;
        this.name = name;
        this.launcherType = launcherType;
        this.instancePath = instancePath;
        this.savesDirectory = savesDirectory;
        this.minecraftVersion = minecraftVersion;
        this.modpackName = modpackName;
        this.modpackVersion = modpackVersion;
        this.isVanilla = isVanilla;
        this.isValid = isValid;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public LauncherType getLauncherType() {
        return launcherType;
    }

    public Path getInstancePath() {
        return instancePath;
    }

    public Path getSavesDirectory() {
        return savesDirectory;
    }

    public String getMinecraftVersion() {
        return minecraftVersion;
    }

    public String getModpackName() {
        return modpackName;
    }

    public String getModpackVersion() {
        return modpackVersion;
    }

    public boolean isVanilla() {
        return isVanilla;
    }

    public boolean isValid() {
        return isValid;
    }

    public String getDisplayName() {
        if (isVanilla) {
            return String.format("%s (MC %s)", name, minecraftVersion != null ? minecraftVersion : "Unknown");
        } else {
            return String.format("%s - %s %s (MC %s)", 
                name, 
                modpackName != null ? modpackName : "Unknown Modpack", 
                modpackVersion != null ? modpackVersion : "", 
                minecraftVersion != null ? minecraftVersion : "Unknown");
        }
    }

    public String getShortDisplayName() {
        return String.format("%s [%s]", name, launcherType.getDisplayName());
    }

    @Override
    public String toString() {
        return getDisplayName();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        ModpackInstallation that = (ModpackInstallation) obj;
        return launcherType == that.launcherType && 
               id.equals(that.id) &&
               instancePath.equals(that.instancePath);
    }

    @Override
    public int hashCode() {
        return launcherType.hashCode() * 31 + id.hashCode() * 17 + instancePath.hashCode();
    }
}
