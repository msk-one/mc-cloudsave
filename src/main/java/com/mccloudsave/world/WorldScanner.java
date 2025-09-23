package com.mccloudsave.world;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mccloudsave.launcher.LauncherInstallation;
import com.mccloudsave.launcher.LauncherType;
import com.mccloudsave.launcher.ModpackInstallation;
import org.apache.commons.io.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Service for scanning and loading Minecraft worlds from launcher installations
 */
public class WorldScanner {
    private static final Logger logger = LoggerFactory.getLogger(WorldScanner.class);
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Scans for worlds in the given modpack installation
     * @param modpackInstallation The modpack installation to scan
     * @return List of discovered worlds
     */
    public List<MinecraftWorld> scanWorlds(ModpackInstallation modpackInstallation) {
        List<MinecraftWorld> worlds = new ArrayList<>();
        
        if (modpackInstallation == null || !modpackInstallation.isValid()) {
            logger.warn("Cannot scan worlds for invalid modpack installation");
            return worlds;
        }

        logger.info("Scanning worlds for {} at {}", modpackInstallation.getName(), modpackInstallation.getSavesDirectory());

        try {
            worlds.addAll(scanDirectoryWorlds(modpackInstallation.getSavesDirectory(), modpackInstallation));
        } catch (Exception e) {
            logger.error("Error scanning worlds for {}", modpackInstallation.getName(), e);
        }

        logger.info("Found {} worlds in {}", worlds.size(), modpackInstallation.getName());
        return worlds;
    }

    /**
     * Scans for worlds in the given launcher installation (backward compatibility)
     * @param installation The launcher installation to scan
     * @return List of discovered worlds
     */
    public List<MinecraftWorld> scanWorlds(LauncherInstallation installation) {
        List<MinecraftWorld> worlds = new ArrayList<>();
        
        if (installation == null || !installation.isValid()) {
            logger.warn("Cannot scan worlds for invalid launcher installation");
            return worlds;
        }

        logger.info("Scanning worlds for {} at {}", installation.getType(), installation.getInstallationPath());

        try {
            switch (installation.getType()) {
                case VANILLA:
                    worlds.addAll(scanVanillaWorlds(installation));
                    break;
                case CURSEFORGE:
                    worlds.addAll(scanCurseForgeWorlds(installation));
                    break;
                case PRISM:
                    worlds.addAll(scanPrismWorlds(installation));
                    break;
                default:
                    logger.warn("Unknown launcher type: {}", installation.getType());
                    break;
            }
        } catch (Exception e) {
            logger.error("Error scanning worlds for {}", installation.getType(), e);
        }

        logger.info("Found {} worlds for {}", worlds.size(), installation.getType());
        return worlds;
    }

    /**
     * Scans vanilla Minecraft saves directory
     */
    private List<MinecraftWorld> scanVanillaWorlds(LauncherInstallation installation) throws IOException {
        List<MinecraftWorld> worlds = new ArrayList<>();
        Path savesDir = installation.getSavesDirectory();
        
        if (!Files.exists(savesDir) || !Files.isDirectory(savesDir)) {
            logger.debug("Saves directory not found: {}", savesDir);
            return worlds;
        }

        try (Stream<Path> worldDirs = Files.list(savesDir)) {
            worldDirs.filter(Files::isDirectory)
                    .forEach(worldDir -> {
                        MinecraftWorld world = loadWorld(worldDir, installation.getType());
                        if (world != null && world.isValid()) {
                            worlds.add(world);
                        }
                    });
        }

        return worlds;
    }

    /**
     * Scans CurseForge instances for worlds
     */
    private List<MinecraftWorld> scanCurseForgeWorlds(LauncherInstallation installation) throws IOException {
        List<MinecraftWorld> worlds = new ArrayList<>();
        Path instancesDir = installation.getInstallationPath().resolve("Instances");
        
        if (!Files.exists(instancesDir) || !Files.isDirectory(instancesDir)) {
            logger.debug("Instances directory not found: {}", instancesDir);
            return worlds;
        }

        try (Stream<Path> instanceDirs = Files.list(instancesDir)) {
            instanceDirs.filter(Files::isDirectory)
                    .forEach(instanceDir -> {
                        Path savesDir = instanceDir.resolve("saves");
                        if (Files.exists(savesDir) && Files.isDirectory(savesDir)) {
                            try (Stream<Path> worldDirs = Files.list(savesDir)) {
                                worldDirs.filter(Files::isDirectory)
                                        .forEach(worldDir -> {
                                            MinecraftWorld world = loadWorld(worldDir, installation.getType());
                                            if (world != null && world.isValid()) {
                                                worlds.add(world);
                                            }
                                        });
                            } catch (IOException e) {
                                logger.warn("Error scanning saves in instance: {}", instanceDir, e);
                            }
                        }
                    });
        }

        return worlds;
    }

    /**
     * Scans Prism Launcher instances for worlds
     */
    private List<MinecraftWorld> scanPrismWorlds(LauncherInstallation installation) throws IOException {
        List<MinecraftWorld> worlds = new ArrayList<>();
        Path instancesDir = installation.getInstallationPath().resolve("instances");
        
        if (!Files.exists(instancesDir) || !Files.isDirectory(instancesDir)) {
            logger.debug("Instances directory not found: {}", instancesDir);
            return worlds;
        }

        try (Stream<Path> instanceDirs = Files.list(instancesDir)) {
            instanceDirs.filter(Files::isDirectory)
                    .forEach(instanceDir -> {
                        String instanceName = instanceDir.getFileName().toString();
                        
                        // Try both .minecraft and minecraft directories (Prism Launcher can use either)
                        Path[] minecraftDirs = {
                            instanceDir.resolve(".minecraft"),
                            instanceDir.resolve("minecraft")
                        };
                        
                        for (Path minecraftDir : minecraftDirs) {
                            if (Files.exists(minecraftDir)) {
                                Path savesDir = minecraftDir.resolve("saves");
                                if (Files.exists(savesDir) && Files.isDirectory(savesDir)) {
                                    logger.info("Scanning Prism instance: {} (using {})", instanceName, minecraftDir.getFileName());
                                    try (Stream<Path> worldDirs = Files.list(savesDir)) {
                                        worldDirs.filter(Files::isDirectory)
                                                .forEach(worldDir -> {
                                                    MinecraftWorld world = loadWorld(worldDir, installation.getType());
                                                    if (world != null && world.isValid()) {
                                                        worlds.add(world);
                                                    }
                                                });
                                    } catch (IOException e) {
                                        logger.warn("Error scanning saves in instance: {}", instanceDir, e);
                                    }
                                }
                                break; // Found one, no need to check the other
                            }
                        }
                    });
        }

        return worlds;
    }
    /**
     * Loads world information from a world directory
     */
    private MinecraftWorld loadWorld(Path worldDir, LauncherType launcherType) {
        try {
            String worldName = worldDir.getFileName().toString();
            Path levelDat = worldDir.resolve("level.dat");
            
            if (!Files.exists(levelDat)) {
                logger.debug("No level.dat found in world directory: {}", worldDir);
                return null;
            }

            // Calculate world size
            long worldSize = calculateDirectorySize(worldDir);
            
            // Get last modified time (last played)
            LocalDateTime lastPlayed = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(Files.getLastModifiedTime(levelDat).toMillis()),
                    ZoneId.systemDefault()
            );
            
            // Try to get creation date from directory creation time or earliest file
            LocalDateTime creationDate = getWorldCreationDate(worldDir);
            
            // Extract basic world information
            WorldInfo worldInfo = extractBasicWorldInfo(worldDir, launcherType);
            
            boolean isValid = Files.exists(levelDat) && worldSize > 0;
            
            // Check for world icon
            Path iconPath = worldDir.resolve("icon.png");
            if (!Files.exists(iconPath)) {
                iconPath = null;
            }

            return new MinecraftWorld(
                worldName,
                worldDir,
                lastPlayed,
                creationDate,
                worldInfo.gameMode,
                worldInfo.difficulty,
                worldSize,
                worldInfo.minecraftVersion,
                worldInfo.seed,
                worldInfo.hardcore,
                worldInfo.cheatsEnabled,
                worldInfo.levelType,
                iconPath,
                isValid
            );
            
        } catch (Exception e) {
            logger.error("Error loading world from directory: {}", worldDir, e);
            return null;
        }
    }

    /**
     * Calculates the total size of a directory
     */
    private long calculateDirectorySize(Path directory) {
        try {
            return FileUtils.sizeOfDirectory(directory.toFile());
        } catch (Exception e) {
            logger.warn("Could not calculate size of directory: {}", directory, e);
            return 0;
        }
    }
    
    /**
     * Gets the creation date of a world by looking at the earliest file
     */
    private LocalDateTime getWorldCreationDate(Path worldDir) {
        try {
            // Try to find the earliest file in the world directory
            LocalDateTime earliestTime = LocalDateTime.now();
            
            try (Stream<Path> files = Files.walk(worldDir)) {
                earliestTime = files
                    .filter(Files::isRegularFile)
                    .map(path -> {
                        try {
                            return LocalDateTime.ofInstant(
                                Files.getLastModifiedTime(path).toInstant(),
                                ZoneId.systemDefault()
                            );
                        } catch (Exception e) {
                            return LocalDateTime.now();
                        }
                    })
                    .min(LocalDateTime::compareTo)
                    .orElse(LocalDateTime.now());
            }
            
            return earliestTime;
        } catch (Exception e) {
            logger.debug("Could not determine world creation date: {}", e.getMessage());
            return LocalDateTime.now();
        }
    }
    
    /**
     * Extracts basic world information from world files
     */
    private WorldInfo extractBasicWorldInfo(Path worldDir, LauncherType launcherType) {
        WorldInfo info = new WorldInfo();
        
        try {
            // Try to extract info from session.lock or other files
            Path sessionLock = worldDir.resolve("session.lock");
            
            // For now, we'll use reasonable defaults based on common patterns
            // In a full implementation, you would parse the NBT data from level.dat
            
            // Try to guess game mode based on directory structure or files
            if (Files.exists(worldDir.resolve("playerdata"))) {
                info.gameMode = "Survival";
            } else {
                info.gameMode = "Creative";
            }
            
            // Set reasonable defaults (difficulty cannot be reliably detected without NBT parsing)
            info.difficulty = "Unknown";
            info.minecraftVersion = guessMinecraftVersion(launcherType);
            info.seed = "Unknown";
            info.hardcore = false;
            info.cheatsEnabled = false;
            info.levelType = "Default";
            
            // Try to detect hardcore mode from world name patterns
            String worldName = worldDir.getFileName().toString().toLowerCase();
            if (worldName.contains("hardcore") || worldName.contains("hc")) {
                info.hardcore = true;
                info.gameMode = "Hardcore";
            }
            
        } catch (Exception e) {
            logger.debug("Could not extract detailed world info: {}", e.getMessage());
        }
        
        return info;
    }
    
    /**
     * Attempts to guess Minecraft version based on launcher type
     */
    private String guessMinecraftVersion(LauncherType launcherType) {
        switch (launcherType) {
            case VANILLA:
                return "1.21+";
            case CURSEFORGE:
                return "Modded";
            case PRISM:
                return "Various";
            default:
                return "Unknown";
        }
    }
    
    /**
     * Scans worlds in a specific directory with modpack installation context
     */
    private List<MinecraftWorld> scanDirectoryWorlds(Path savesDirectory, ModpackInstallation modpackInstallation) {
        List<MinecraftWorld> worlds = new ArrayList<>();
        
        if (!Files.exists(savesDirectory) || !Files.isDirectory(savesDirectory)) {
            logger.debug("Saves directory does not exist: {}", savesDirectory);
            return worlds;
        }
        
        try (Stream<Path> worldStream = Files.list(savesDirectory)) {
            worldStream.filter(Files::isDirectory).forEach(worldPath -> {
                try {
                    MinecraftWorld world = loadWorldFromDirectory(worldPath, modpackInstallation);
                    if (world != null && world.isValid()) {
                        worlds.add(world);
                    }
                } catch (Exception e) {
                    logger.debug("Error loading world from {}: {}", worldPath, e.getMessage());
                }
            });
        } catch (IOException e) {
            logger.error("Error listing worlds in saves directory: {}", savesDirectory, e);
        }
        
        return worlds;
    }

    /**
     * Loads a world from directory with modpack installation context
     */
    private MinecraftWorld loadWorldFromDirectory(Path worldPath, ModpackInstallation modpackInstallation) {
        try {
            String worldName = worldPath.getFileName().toString();
            
            // Check for level.dat - required for valid Minecraft world
            Path levelDat = worldPath.resolve("level.dat");
            if (!Files.exists(levelDat)) {
                logger.debug("No level.dat found in world directory: {}", worldPath);
                return null;
            }
            
            // Get basic file timestamps
            LocalDateTime lastModified = LocalDateTime.ofInstant(
                Instant.ofEpochMilli(Files.getLastModifiedTime(worldPath).toMillis()),
                ZoneId.systemDefault()
            );
            
            // Calculate world size
            long worldSize = 0;
            try {
                worldSize = FileUtils.sizeOfDirectory(worldPath.toFile());
            } catch (Exception e) {
                logger.debug("Could not calculate size for world {}: {}", worldName, e.getMessage());
            }
            
            // Extract world information (enhanced with modpack context)
            WorldInfo info = extractWorldInfo(worldPath, modpackInstallation);
            
            // Look for world icon
            Path iconPath = worldPath.resolve("icon.png");
            if (!Files.exists(iconPath)) {
                iconPath = null;
            }
            
            // World is valid if level.dat exists 
            // (size check removed as empty test worlds are still valid)
            boolean isValid = Files.exists(levelDat);
            
            return new MinecraftWorld(
                worldName,
                worldPath,
                lastModified, // Last played
                lastModified, // Creation date (approximation)
                info.gameMode,
                info.difficulty,
                worldSize,
                info.minecraftVersion,
                info.seed,
                info.hardcore,
                info.cheatsEnabled,
                info.levelType,
                iconPath,
                isValid, // Properly validate based on level.dat existence
                modpackInstallation // Source installation
            );
            
        } catch (Exception e) {
            logger.error("Error loading world from {}: {}", worldPath, e.getMessage(), e);
            return null;
        }
    }

    /**
     * Extracts world information with modpack installation context
     */
    private WorldInfo extractWorldInfo(Path worldDir, ModpackInstallation modpackInstallation) {
        WorldInfo info = new WorldInfo();
        
        try {
            // Use modpack-specific version information if available
            if (modpackInstallation.getMinecraftVersion() != null) {
                info.minecraftVersion = modpackInstallation.getMinecraftVersion();
            } else {
                info.minecraftVersion = guessMinecraftVersion(modpackInstallation.getLauncherType());
            }
            
            // Try to extract info from session.lock or other files
            Path sessionLock = worldDir.resolve("session.lock");
            
            // For now, we'll use reasonable defaults based on common patterns
            // In a full implementation, you would parse the NBT data from level.dat
            
            // Try to guess game mode based on directory structure or files
            if (Files.exists(worldDir.resolve("playerdata"))) {
                info.gameMode = "Survival";
            } else {
                info.gameMode = "Creative";
            }
            
            // Set reasonable defaults (difficulty cannot be reliably detected without NBT parsing)
            info.difficulty = "Unknown";
            info.seed = "Unknown";
            info.hardcore = false;
            info.cheatsEnabled = false;
            info.levelType = "Default";
            
            // Try to detect hardcore mode from world name patterns
            String worldName = worldDir.getFileName().toString().toLowerCase();
            if (worldName.contains("hardcore") || worldName.contains("hc")) {
                info.hardcore = true;
                info.gameMode = "Hardcore";
            }
            
        } catch (Exception e) {
            logger.debug("Could not extract detailed world info: {}", e.getMessage());
        }
        
        return info;
    }

    /**
     * Helper class to hold extracted world information
     */
    private static class WorldInfo {
        String gameMode = "Unknown";
        String difficulty = "Unknown";
        String minecraftVersion = "Unknown";
        String seed = "Unknown";
        boolean hardcore = false;
        boolean cheatsEnabled = false;
        String levelType = "Default";
    }
}
