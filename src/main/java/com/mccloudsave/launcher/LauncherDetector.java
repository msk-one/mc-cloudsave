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
import java.util.stream.Stream;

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
        
        // Detect Technic Launcher
        LauncherInstallation technic = detectTechnicLauncher();
        if (technic != null) {
            installations.add(technic);
        }
        
        logger.info("Detected {} launcher installations", installations.size());
        return installations;
    }

    /**
     * Detects all available modpack/instance installations across all launchers
     * @return List of detected modpack installations
     */
    public List<ModpackInstallation> detectModpackInstallations() {
        List<ModpackInstallation> installations = new ArrayList<>();
        
        // Detect vanilla Minecraft profiles
        installations.addAll(detectVanillaProfiles());
        
        // Detect CurseForge instances
        installations.addAll(detectCurseForgeInstances());
        
        // Detect Prism Launcher instances
        installations.addAll(detectPrismInstances());
        
        // Detect Technic Launcher instances
        installations.addAll(detectTechnicInstances());
        
        logger.info("Detected {} modpack/instance installations", installations.size());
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
                // Try Documents/curseforge/minecraft first (newer CurseForge installations)
                curseforgeDir = Paths.get(System.getProperty("user.home"), "Documents", "curseforge", "minecraft");
                if (!Files.exists(curseforgeDir)) {
                    // Fallback to Library/Application Support (older installations)
                    curseforgeDir = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "curseforge", "minecraft");
                }
            } else {
                // Linux
                curseforgeDir = Paths.get(System.getProperty("user.home"), ".local", "share", "curseforge", "minecraft");
            }
            
            if (!Files.exists(curseforgeDir)) {
                logger.debug("CurseForge directory not found: {}", curseforgeDir);
                return null;
            }
            
            logger.info("Found CurseForge directory: {}", curseforgeDir);
            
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

    /**
     * Detects Technic Launcher installation
     */
    private LauncherInstallation detectTechnicLauncher() {
        try {
            String os = System.getProperty("os.name").toLowerCase();
            Path technicDir;
            
            if (os.contains("win")) {
                technicDir = Paths.get(System.getProperty("user.home"), "AppData", "Roaming", ".technic");
            } else if (os.contains("mac")) {
                technicDir = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "technic");
            } else {
                // Linux
                technicDir = Paths.get(System.getProperty("user.home"), ".technic");
            }
            
            if (!Files.exists(technicDir)) {
                logger.debug("Technic Launcher directory not found: {}", technicDir);
                return null;
            }
            
            logger.info("Found Technic directory: {}", technicDir);
            
            Path modpacksDir = technicDir.resolve("modpacks");
            Path installedPacksFile = technicDir.resolve("installedPacks");
            
            boolean isValid = Files.exists(modpacksDir) && Files.isDirectory(modpacksDir) && 
                            Files.exists(installedPacksFile);
            
            logger.info("Detected Technic Launcher: {}", technicDir);
            return new LauncherInstallation(LauncherType.TECHNIC, technicDir, modpacksDir, "Technic", isValid);
            
        } catch (Exception e) {
            logger.error("Error detecting Technic Launcher", e);
            return null;
        }
    }

    /**
     * Detects vanilla Minecraft profiles/installations
     */
    private List<ModpackInstallation> detectVanillaProfiles() {
        List<ModpackInstallation> installations = new ArrayList<>();
        
        try {
            String os = System.getProperty("os.name").toLowerCase();
            Path minecraftDir;
            
            if (os.contains("win")) {
                minecraftDir = Paths.get(System.getProperty("user.home"), "AppData", "Roaming", ".minecraft");
            } else if (os.contains("mac")) {
                minecraftDir = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "minecraft");
            } else {
                minecraftDir = Paths.get(System.getProperty("user.home"), ".minecraft");
            }
            
            if (!Files.exists(minecraftDir)) {
                return installations;
            }
            
            Path savesDir = minecraftDir.resolve("saves");
            Path launcherProfiles = minecraftDir.resolve("launcher_profiles.json");
            
            // Add default vanilla installation
            if (Files.exists(savesDir) && Files.isDirectory(savesDir)) {
                installations.add(new ModpackInstallation(
                    "vanilla-default",
                    "Vanilla Minecraft",
                    LauncherType.VANILLA,
                    minecraftDir,
                    savesDir,
                    "Latest", // We could parse this from version_manifest.json
                    null, // No modpack
                    null, // No modpack version
                    true, // Is vanilla
                    true
                ));
            }
            
            // Parse profiles for different game directories
            if (Files.exists(launcherProfiles)) {
                try {
                    JsonNode profiles = objectMapper.readTree(launcherProfiles.toFile());
                    JsonNode profilesNode = profiles.get("profiles");
                    
                    if (profilesNode != null && profilesNode.isObject()) {
                        profilesNode.fields().forEachRemaining(entry -> {
                            String profileId = entry.getKey();
                            JsonNode profile = entry.getValue();
                            
                            String name = profile.has("name") ? profile.get("name").asText() : profileId;
                            String gameDir = profile.has("gameDir") ? profile.get("gameDir").asText() : null;
                            String version = profile.has("lastVersionId") ? profile.get("lastVersionId").asText() : "Unknown";
                            
                            if (gameDir != null && !gameDir.isEmpty()) {
                                Path gameDirPath = Paths.get(gameDir);
                                Path profileSavesDir = gameDirPath.resolve("saves");
                                
                                if (Files.exists(profileSavesDir) && Files.isDirectory(profileSavesDir)) {
                                    installations.add(new ModpackInstallation(
                                        "vanilla-" + profileId,
                                        name,
                                        LauncherType.VANILLA,
                                        gameDirPath,
                                        profileSavesDir,
                                        version,
                                        null,
                                        null,
                                        true,
                                        true
                                    ));
                                }
                            }
                        });
                    }
                } catch (IOException e) {
                    logger.warn("Could not parse launcher profiles for vanilla installations", e);
                }
            }
            
        } catch (Exception e) {
            logger.error("Error detecting vanilla profiles", e);
        }
        
        return installations;
    }

    /**
     * Detects CurseForge modpack instances
     */
    private List<ModpackInstallation> detectCurseForgeInstances() {
        List<ModpackInstallation> installations = new ArrayList<>();
        
        try {
            String os = System.getProperty("os.name").toLowerCase();
            Path curseforgeDir;
            
            if (os.contains("win")) {
                curseforgeDir = Paths.get(System.getProperty("user.home"), "Documents", "Curse", "Minecraft");
                if (!Files.exists(curseforgeDir)) {
                    curseforgeDir = Paths.get(System.getProperty("user.home"), "curseforge", "minecraft");
                }
            } else if (os.contains("mac")) {
                // Try Documents/curseforge/minecraft first (newer CurseForge installations)
                curseforgeDir = Paths.get(System.getProperty("user.home"), "Documents", "curseforge", "minecraft");
                if (!Files.exists(curseforgeDir)) {
                    // Fallback to Library/Application Support (older installations)
                    curseforgeDir = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "curseforge", "minecraft");
                }
            } else {
                curseforgeDir = Paths.get(System.getProperty("user.home"), ".local", "share", "curseforge", "minecraft");
            }
            
            if (!Files.exists(curseforgeDir)) {
                logger.debug("CurseForge directory not found for instances: {}", curseforgeDir);
                return installations;
            }
            
            logger.info("Found CurseForge directory for instances: {}", curseforgeDir);
            
            Path instancesDir = curseforgeDir.resolve("Instances");
            if (!Files.exists(instancesDir) || !Files.isDirectory(instancesDir)) {
                return installations;
            }
            
            try (Stream<Path> instanceStream = Files.list(instancesDir)) {
                instanceStream.filter(Files::isDirectory).forEach(instancePath -> {
                    try {
                        String instanceName = instancePath.getFileName().toString();
                        logger.debug("Processing CurseForge instance: {}", instanceName);
                        
                        Path savesDir = instancePath.resolve("saves");
                        Path minecraftDir = instancePath.resolve("minecraft");
                        
                        // Check if saves directory exists in instance or minecraft subdirectory
                        if (!Files.exists(savesDir) && Files.exists(minecraftDir)) {
                            savesDir = minecraftDir.resolve("saves");
                        }
                        
                        logger.debug("CurseForge instance {} - saves dir: {} (exists: {})", 
                                   instanceName, savesDir, Files.exists(savesDir));
                        
                        if (Files.exists(savesDir) && Files.isDirectory(savesDir)) {
                            // Try to read modpack info from minecraftinstance.json
                            String modpackName = instanceName;
                            String modpackVersion = null;
                            String minecraftVersion = "Unknown";
                            
                            Path instanceJson = instancePath.resolve("minecraftinstance.json");
                            if (Files.exists(instanceJson)) {
                                try {
                                    JsonNode instanceInfo = objectMapper.readTree(instanceJson.toFile());
                                    if (instanceInfo.has("name")) {
                                        modpackName = instanceInfo.get("name").asText();
                                    }
                                    if (instanceInfo.has("gameVersion")) {
                                        minecraftVersion = instanceInfo.get("gameVersion").asText();
                                    }
                                    if (instanceInfo.has("version")) {
                                        modpackVersion = instanceInfo.get("version").asText();
                                    }
                                    logger.debug("Parsed metadata for {}: modpack={}, version={}, mc={}", 
                                               instanceName, modpackName, modpackVersion, minecraftVersion);
                                } catch (IOException e) {
                                    logger.debug("Could not parse instance info for {}", instanceName, e);
                                }
                            }
                            
                            ModpackInstallation installation = new ModpackInstallation(
                                "curseforge-" + instanceName,
                                instanceName,
                                LauncherType.CURSEFORGE,
                                instancePath,
                                savesDir,
                                minecraftVersion,
                                modpackName,
                                modpackVersion,
                                false,
                                true
                            );
                            installations.add(installation);
                            logger.info("Added CurseForge installation: {}", installation.getDisplayName());
                        } else {
                            logger.debug("CurseForge instance {} has no saves directory", instanceName);
                        }
                    } catch (Exception e) {
                        logger.error("Error processing CurseForge instance: {}", instancePath, e);
                    }
                });
            }
            
        } catch (Exception e) {
            logger.error("Error detecting CurseForge instances", e);
        }
        
        return installations;
    }

    /**
     * Detects Prism Launcher instances
     */
    private List<ModpackInstallation> detectPrismInstances() {
        List<ModpackInstallation> installations = new ArrayList<>();
        
        try {
            String os = System.getProperty("os.name").toLowerCase();
            Path prismDir;
            
            if (os.contains("win")) {
                prismDir = Paths.get(System.getProperty("user.home"), "AppData", "Roaming", "PrismLauncher");
            } else if (os.contains("mac")) {
                prismDir = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "PrismLauncher");
            } else {
                prismDir = Paths.get(System.getProperty("user.home"), ".local", "share", "PrismLauncher");
            }
            
            if (!Files.exists(prismDir)) {
                return installations;
            }
            
            Path instancesDir = prismDir.resolve("instances");
            if (!Files.exists(instancesDir) || !Files.isDirectory(instancesDir)) {
                return installations;
            }
            
            try (Stream<Path> instanceStream = Files.list(instancesDir)) {
                instanceStream.filter(Files::isDirectory).forEach(instancePath -> {
                    try {
                        String instanceName = instancePath.getFileName().toString();
                        logger.debug("Processing Prism instance: {}", instanceName);
                        
                        // Check for minecraft directory (both .minecraft and minecraft)
                        Path dotMinecraftDir = instancePath.resolve(".minecraft");
                        Path minecraftDir = instancePath.resolve("minecraft");
                        Path actualMinecraftDir = null;
                        Path savesDir = null;
                        
                        if (Files.exists(dotMinecraftDir)) {
                            actualMinecraftDir = dotMinecraftDir;
                            savesDir = dotMinecraftDir.resolve("saves");
                        } else if (Files.exists(minecraftDir)) {
                            actualMinecraftDir = minecraftDir;
                            savesDir = minecraftDir.resolve("saves");
                        }
                        
                        logger.debug("Prism instance {} - minecraft dir: {} (exists: {}), saves dir: {} (exists: {})", 
                                   instanceName, actualMinecraftDir, actualMinecraftDir != null, 
                                   savesDir, savesDir != null && Files.exists(savesDir));
                        
                        if (savesDir != null && Files.exists(savesDir) && Files.isDirectory(savesDir)) {
                            // Try to read instance info from instance.cfg
                            String modpackName = instanceName;
                            String modpackVersion = null;
                            String minecraftVersion = "Unknown";
                            
                            Path instanceCfg = instancePath.resolve("instance.cfg");
                            if (Files.exists(instanceCfg)) {
                                try {
                                    List<String> lines = Files.readAllLines(instanceCfg);
                                    for (String line : lines) {
                                        if (line.startsWith("name=")) {
                                            modpackName = line.substring(5);
                                        } else if (line.startsWith("IntendedVersion=")) {
                                            minecraftVersion = line.substring(16);
                                        }
                                    }
                                    logger.debug("Parsed Prism config for {}: name={}, version={}", 
                                               instanceName, modpackName, minecraftVersion);
                                } catch (IOException e) {
                                    logger.debug("Could not parse instance config for {}", instanceName, e);
                                }
                            }
                            
                            // Check if it's a modpack by looking for mods directory
                            Path modsDir = actualMinecraftDir.resolve("mods");
                            boolean hasModsDir = Files.exists(modsDir) && Files.isDirectory(modsDir);
                            boolean hasMods = false;
                            
                            if (hasModsDir) {
                                try (Stream<Path> modsStream = Files.list(modsDir)) {
                                    hasMods = modsStream.anyMatch(path -> path.toString().toLowerCase().endsWith(".jar"));
                                } catch (IOException e) {
                                    logger.debug("Error checking mods directory for {}", instanceName, e);
                                }
                            }
                            
                            logger.debug("Prism instance {} - has mods dir: {}, has mods: {}", 
                                       instanceName, hasModsDir, hasMods);
                            
                            ModpackInstallation installation = new ModpackInstallation(
                                "prism-" + instanceName,
                                instanceName,
                                LauncherType.PRISM,
                                instancePath,
                                savesDir,
                                minecraftVersion,
                                hasMods ? modpackName : null,
                                modpackVersion,
                                !hasMods,
                                true
                            );
                            installations.add(installation);
                            logger.info("Added Prism installation: {}", installation.getDisplayName());
                        } else {
                            logger.debug("Prism instance {} has no saves directory", instanceName);
                        }
                    } catch (Exception e) {
                        logger.error("Error processing Prism instance: {}", instancePath, e);
                    }
                });
            }
            
        } catch (Exception e) {
            logger.error("Error detecting Prism instances", e);
        }
        
        return installations;
    }

    /**
     * Detects Technic Launcher instances
     */
    private List<ModpackInstallation> detectTechnicInstances() {
        List<ModpackInstallation> installations = new ArrayList<>();
        
        try {
            String os = System.getProperty("os.name").toLowerCase();
            Path technicDir;
            
            if (os.contains("win")) {
                technicDir = Paths.get(System.getProperty("user.home"), "AppData", "Roaming", ".technic");
            } else if (os.contains("mac")) {
                technicDir = Paths.get(System.getProperty("user.home"), "Library", "Application Support", "technic");
            } else {
                technicDir = Paths.get(System.getProperty("user.home"), ".technic");
            }
            
            if (!Files.exists(technicDir)) {
                return installations;
            }
            
            Path modpacksDir = technicDir.resolve("modpacks");
            Path installedPacksFile = technicDir.resolve("installedPacks");
            
            if (!Files.exists(modpacksDir) || !Files.isDirectory(modpacksDir) || !Files.exists(installedPacksFile)) {
                return installations;
            }
            
            // Parse installed packs JSON file
            try {
                JsonNode installedPacks = objectMapper.readTree(installedPacksFile.toFile());
                JsonNode packsNode = installedPacks.get("installedPacks");
                
                if (packsNode != null && packsNode.isObject()) {
                    packsNode.fieldNames().forEachRemaining(packName -> {
                        try {
                            logger.debug("Processing Technic modpack: {}", packName);
                            
                            Path modpackPath = modpacksDir.resolve(packName);
                            Path savesDir = modpackPath.resolve("saves");
                            
                            logger.debug("Technic modpack {} - path: {} (exists: {}), saves: {} (exists: {})", 
                                       packName, modpackPath, Files.exists(modpackPath),
                                       savesDir, Files.exists(savesDir));
                            
                            if (Files.exists(modpackPath) && Files.isDirectory(modpackPath)) {
                                // Get modpack info
                                JsonNode packInfo = packsNode.get(packName);
                                String displayName = packName;
                                String build = "Unknown";
                                
                                if (packInfo != null) {
                                    if (packInfo.has("name")) {
                                        displayName = packInfo.get("name").asText();
                                    }
                                    if (packInfo.has("build")) {
                                        build = packInfo.get("build").asText();
                                    }
                                }
                                
                                // Create saves directory if it doesn't exist
                                if (!Files.exists(savesDir)) {
                                    Files.createDirectories(savesDir);
                                    logger.debug("Created saves directory for Technic modpack: {}", packName);
                                }
                                
                                ModpackInstallation installation = new ModpackInstallation(
                                    "technic-" + packName,
                                    displayName,
                                    LauncherType.TECHNIC,
                                    modpackPath,
                                    savesDir,
                                    "Unknown", // Minecraft version would need to be parsed from modpack files
                                    packName,
                                    build,
                                    false,
                                    true
                                );
                                installations.add(installation);
                                logger.info("Added Technic installation: {}", installation.getDisplayName());
                            }
                        } catch (Exception e) {
                            logger.error("Error processing Technic modpack: {}", packName, e);
                        }
                    });
                }
            } catch (IOException e) {
                logger.error("Error reading Technic installedPacks file", e);
            }
            
        } catch (Exception e) {
            logger.error("Error detecting Technic instances", e);
        }
        
        return installations;
    }
}
