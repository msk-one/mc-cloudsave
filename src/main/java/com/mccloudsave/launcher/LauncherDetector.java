package com.mccloudsave.launcher;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for detecting Minecraft launcher installations
 */
public class LauncherDetector {
    private static final Logger logger = LoggerFactory.getLogger(LauncherDetector.class);
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Detects all available Minecraft launcher installations
     * @return List of detected launcher installations
     */
    public List<LauncherInstallation> detectLaunchers() {
        List<LauncherInstallation> installations = new ArrayList<>();
        
        // Detect vanilla Minecraft
        LauncherInstallation vanilla = detectVanillaMinecraft();
        if (vanilla != null) {
            installations.add(vanilla);
        }
        
        // Detect CurseForge
        LauncherInstallation curseforge = detectCurseForge();
        if (curseforge != null) {
            installations.add(curseforge);
        }
        
        // Detect Prism Launcher
        LauncherInstallation prism = detectPrismLauncher();
        if (prism != null) {
            installations.add(prism);
        }
        
        logger.info("Detected {} launcher installations", installations.size());
        return installations;
    }

    /**
     * Detects vanilla Minecraft installation
     */
    private LauncherInstallation detectVanillaMinecraft() {
        try {
            String os = System.getProperty("os.name").toLowerCase();
            Path minecraftDir;
            
            if (os.contains("win")) {
                minecraftDir = Paths.get(System.getProperty("user.home"), "AppData", "Roaming", ".minecraft");
            } else if (os.contains("mac")) {
                minecraftDir = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "minecraft");
            } else {
                // Linux
                minecraftDir = Paths.get(System.getProperty("user.home"), ".minecraft");
            }
            
            if (!Files.exists(minecraftDir)) {
                logger.debug("Vanilla Minecraft directory not found: {}", minecraftDir);
                return null;
            }
            
            Path savesDir = minecraftDir.resolve("saves");
            Path launcherProfiles = minecraftDir.resolve("launcher_profiles.json");
            
            String version = "Unknown";
            if (Files.exists(launcherProfiles)) {
                try {
                    JsonNode profiles = objectMapper.readTree(launcherProfiles.toFile());
                    JsonNode clientToken = profiles.get("clientToken");
                    if (clientToken != null) {
                        version = "Official";
                    }
                } catch (IOException e) {
                    logger.warn("Could not read launcher profiles", e);
                }
            }
            
            boolean isValid = Files.exists(savesDir) && Files.isDirectory(savesDir);
            
            logger.info("Detected vanilla Minecraft: {}", minecraftDir);
            return new LauncherInstallation(LauncherType.VANILLA, minecraftDir, savesDir, version, isValid);
            
        } catch (Exception e) {
            logger.error("Error detecting vanilla Minecraft", e);
            return null;
        }
    }

    /**
     * Detects CurseForge installation
     */
    private LauncherInstallation detectCurseForge() {
        try {
            String os = System.getProperty("os.name").toLowerCase();
            Path curseforgeDir;
            
            if (os.contains("win")) {
                curseforgeDir = Paths.get(System.getProperty("user.home"), "Documents", "Curse", "Minecraft");
                if (!Files.exists(curseforgeDir)) {
                    curseforgeDir = Paths.get(System.getProperty("user.home"), "curseforge", "minecraft");
                }
            } else if (os.contains("mac")) {
                curseforgeDir = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "curseforge", "minecraft");
            } else {
                // Linux
                curseforgeDir = Paths.get(System.getProperty("user.home"), ".local", "share", "curseforge", "minecraft");
            }
            
            if (!Files.exists(curseforgeDir)) {
                logger.debug("CurseForge directory not found: {}", curseforgeDir);
                return null;
            }
            
            Path instancesDir = curseforgeDir.resolve("Instances");
            Path savesDir = curseforgeDir.resolve("saves"); // Default saves location
            
            boolean isValid = Files.exists(instancesDir) && Files.isDirectory(instancesDir);
            
            logger.info("Detected CurseForge: {}", curseforgeDir);
            return new LauncherInstallation(LauncherType.CURSEFORGE, curseforgeDir, savesDir, "CurseForge", isValid);
            
        } catch (Exception e) {
            logger.error("Error detecting CurseForge", e);
            return null;
        }
    }

    /**
     * Detects Prism Launcher installation
     */
    private LauncherInstallation detectPrismLauncher() {
        try {
            String os = System.getProperty("os.name").toLowerCase();
            Path prismDir;
            
            if (os.contains("win")) {
                prismDir = Paths.get(System.getProperty("user.home"), "AppData", "Roaming", "PrismLauncher");
            } else if (os.contains("mac")) {
                prismDir = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "PrismLauncher");
            } else {
                // Linux
                prismDir = Paths.get(System.getProperty("user.home"), ".local", "share", "PrismLauncher");
            }
            
            if (!Files.exists(prismDir)) {
                logger.debug("Prism Launcher directory not found: {}", prismDir);
                return null;
            }
            
            Path instancesDir = prismDir.resolve("instances");
            Path savesDir = prismDir.resolve("saves"); // Will be determined per instance
            
            boolean isValid = Files.exists(instancesDir) && Files.isDirectory(instancesDir);
            
            logger.info("Detected Prism Launcher: {}", prismDir);
            return new LauncherInstallation(LauncherType.PRISM, prismDir, savesDir, "Prism", isValid);
            
        } catch (Exception e) {
            logger.error("Error detecting Prism Launcher", e);
            return null;
        }
    }
}
