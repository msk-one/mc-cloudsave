package com.mccloudsave.launcher;

import java.nio.file.Path;

/**
 * Represents a detected Minecraft launcher installation
 */
public class LauncherInstallation {
    private final LauncherType type;
    private final Path installationPath;
    private final Path savesDirectory;
    private final String version;
    private final boolean isValid;

    public LauncherInstallation(LauncherType type, Path installationPath, Path savesDirectory, String version, boolean isValid) {
        this.type = type;
        this.installationPath = installationPath;
        this.savesDirectory = savesDirectory;
        this.version = version;
        this.isValid = isValid;
    }

    public LauncherType getType() {
        return type;
    }

    public Path getInstallationPath() {
        return installationPath;
    }

    public Path getSavesDirectory() {
        return savesDirectory;
    }

    public String getVersion() {
        return version;
    }

    public boolean isValid() {
        return isValid;
    }

    @Override
    public String toString() {
        return String.format("%s (%s) - %s", 
            type.getDisplayName(), 
            version != null ? version : "Unknown version",
            isValid ? "Valid" : "Invalid");
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        LauncherInstallation that = (LauncherInstallation) obj;
        return type == that.type && 
               installationPath.equals(that.installationPath);
    }

    @Override
    public int hashCode() {
        return type.hashCode() * 31 + installationPath.hashCode();
    }
}
