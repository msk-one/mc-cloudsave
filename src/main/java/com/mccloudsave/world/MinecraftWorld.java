package com.mccloudsave.world;

import java.nio.file.Path;
import java.time.LocalDateTime;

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

    public MinecraftWorld(String worldName, Path worldPath, LocalDateTime lastPlayed, LocalDateTime creationDate,
                         String gameMode, String difficulty, long worldSize, String minecraftVersion, String seed,
                         boolean hardcore, boolean cheatsEnabled, String levelType, Path iconPath, boolean isValid) {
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

    @Override
    public String toString() {
        return String.format("%s (%s) - %s", worldName, gameMode, getFormattedSize());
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
