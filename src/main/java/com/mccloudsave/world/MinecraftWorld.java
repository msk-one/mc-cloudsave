package com.mccloudsave.world;

import com.mccloudsave.launcher.ModpackInstallation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Base64;

/**
 * Represents a Minecraft world/save
 */
public class MinecraftWorld {
    private final String worldName;
    private final Path worldPath;
    private final LocalDateTime lastPlayed;
    private final LocalDateTime creationDate;
    private final String gameMode;
    private final String difficulty;
    private final String seed;
    private final long worldSize;
    private final String minecraftVersion;
    private final boolean hardcore;
    private final boolean cheatsEnabled;
    private final String levelType;
    private final Path iconPath;
    private final boolean isValid;
    private final ModpackInstallation sourceInstallation;

    public MinecraftWorld(String worldName, Path worldPath, LocalDateTime lastPlayed, LocalDateTime creationDate,
                         String gameMode, String difficulty, long worldSize, String minecraftVersion, String seed,
                         boolean hardcore, boolean cheatsEnabled, String levelType, Path iconPath, boolean isValid,
                         ModpackInstallation sourceInstallation) {
        this.worldName = worldName;
        this.worldPath = worldPath;
        this.lastPlayed = lastPlayed;
        this.creationDate = creationDate;
        this.gameMode = gameMode;
        this.difficulty = difficulty;
        this.worldSize = worldSize;
        this.minecraftVersion = minecraftVersion;
        this.seed = seed;
        this.hardcore = hardcore;
        this.cheatsEnabled = cheatsEnabled;
        this.levelType = levelType;
        this.iconPath = iconPath;
        this.isValid = isValid;
        this.sourceInstallation = sourceInstallation;
    }

    // Constructor for backward compatibility
    public MinecraftWorld(String worldName, Path worldPath, LocalDateTime lastPlayed, LocalDateTime creationDate,
                         String gameMode, String difficulty, long worldSize, String minecraftVersion, String seed,
                         boolean hardcore, boolean cheatsEnabled, String levelType, Path iconPath, boolean isValid) {
        this(worldName, worldPath, lastPlayed, creationDate, gameMode, difficulty, worldSize, minecraftVersion, 
             seed, hardcore, cheatsEnabled, levelType, iconPath, isValid, null);
    }

    public String getWorldName() {
        return worldName;
    }

    public Path getWorldPath() {
        return worldPath;
    }

    public LocalDateTime getLastPlayed() {
        return lastPlayed;
    }

    public LocalDateTime getCreationDate() {
        return creationDate;
    }

    public String getGameMode() {
        return gameMode;
    }

    public String getDifficulty() {
        return difficulty;
    }

    public long getWorldSize() {
        return worldSize;
    }

    public String getMinecraftVersion() {
        return minecraftVersion;
    }

    public String getSeed() {
        return seed;
    }

    public boolean isHardcore() {
        return hardcore;
    }

    public boolean isCheatsEnabled() {
        return cheatsEnabled;
    }

    public String getLevelType() {
        return levelType;
    }

    public Path getIconPath() {
        return iconPath;
    }

    public boolean isValid() {
        return isValid;
    }

    public ModpackInstallation getSourceInstallation() {
        return sourceInstallation;
    }

    public String getFormattedSize() {
        if (worldSize < 1024) {
            return worldSize + " B";
        } else if (worldSize < 1024 * 1024) {
            return String.format("%.1f KB", worldSize / 1024.0);
        } else if (worldSize < 1024 * 1024 * 1024) {
            return String.format("%.1f MB", worldSize / (1024.0 * 1024.0));
        } else {
            return String.format("%.1f GB", worldSize / (1024.0 * 1024.0 * 1024.0));
        }
    }

    /**
     * Gets the world icon as a base64 encoded string
     * @return base64 encoded icon data, or null if no icon exists
     */
    public String getIconAsBase64() {
        if (iconPath == null || !Files.exists(iconPath)) {
            return null;
        }
        
        try {
            byte[] iconData = Files.readAllBytes(iconPath);
            return Base64.getEncoder().encodeToString(iconData);
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public String toString() {
        if (sourceInstallation != null) {
            return String.format("%s (%s) - %s [%s]", worldName, gameMode, getFormattedSize(), 
                                sourceInstallation.getShortDisplayName());
        } else {
            return String.format("%s (%s) - %s", worldName, gameMode, getFormattedSize());
        }
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        MinecraftWorld that = (MinecraftWorld) obj;
        return worldPath.equals(that.worldPath);
    }

    @Override
    public int hashCode() {
        return worldPath.hashCode();
    }
}
