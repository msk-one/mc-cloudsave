package com.mccloudsave;

import com.mccloudsave.launcher.LauncherInstallation;
import com.mccloudsave.launcher.LauncherType;
import com.mccloudsave.launcher.ModpackInstallation;
import com.mccloudsave.world.MinecraftWorld;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Utility class for creating test data and temporary file systems
 */
public class TestUtils {
    
    /**
     * Creates a temporary directory for testing
     */
    public static FileSystem createInMemoryFileSystem() {
        return FileSystems.getDefault();
    }
    
    /**
     * Creates a temporary directory prefix for testing
     */
    public static Path createTempTestDirectory() throws IOException {
        return Files.createTempDirectory("mc-cloudsave-test");
    }
    
    /**
     * Creates a test Minecraft world directory structure
     */
    public static Path createTestWorld(FileSystem fileSystem, String worldName) throws Exception {
        Path tempBase = createTempTestDirectory();
        Path worldDir = tempBase.resolve(worldName);
        Files.createDirectories(worldDir);
        
        // Create level.dat file
        Files.createFile(worldDir.resolve("level.dat"));
        
        // Create basic world structure
        Files.createDirectories(worldDir.resolve("data"));
        Files.createDirectories(worldDir.resolve("playerdata"));
        Files.createDirectories(worldDir.resolve("region"));
        
        // Create a simple icon
        Files.write(worldDir.resolve("icon.png"), new byte[]{(byte)0x89, 0x50, 0x4E, 0x47});
        
        return worldDir;
    }
    
    /**
     * Creates a test launcher installation
     */
    public static LauncherInstallation createTestLauncherInstallation(FileSystem fileSystem, LauncherType type) throws Exception {
        Path tempBase = createTempTestDirectory();
        Path launcherDir = tempBase.resolve("launchers").resolve(type.name().toLowerCase());
        Files.createDirectories(launcherDir);
        
        Path savesDir = launcherDir.resolve("saves");
        Files.createDirectories(savesDir);
        
        return new LauncherInstallation(type, launcherDir, savesDir, "Test " + type.getDisplayName(), true);
    }
    
    /**
     * Creates a test modpack installation
     */
    public static ModpackInstallation createTestModpackInstallation(FileSystem fileSystem, LauncherType type, String modpackName) throws Exception {
        Path tempBase = createTempTestDirectory();
        Path instanceDir = tempBase.resolve("instances").resolve(modpackName);
        Files.createDirectories(instanceDir);
        
        Path savesDir = instanceDir.resolve("saves");
        Files.createDirectories(savesDir);
        
        return new ModpackInstallation(
            "test-" + modpackName,
            modpackName,
            type,
            instanceDir,
            savesDir,
            "1.20.1",
            modpackName,
            "1.0.0",
            false,
            true
        );
    }
    
    /**
     * Creates a test Minecraft world
     */
    public static MinecraftWorld createTestMinecraftWorld(Path worldPath, String worldName) {
        return new MinecraftWorld(
            worldName,
            worldPath,
            LocalDateTime.now().minusHours(2),
            LocalDateTime.now().minusDays(7),
            "Survival",
            "Normal",
            1024 * 1024 * 50, // 50MB
            "1.20.1",
            "12345",
            false,
            false,
            "Default",
            worldPath.resolve("icon.png"),
            true
        );
    }
    
    /**
     * Creates a test CurseForge directory structure
     */
    public static Path createCurseForgeStructure(FileSystem fileSystem) throws Exception {
        Path tempBase = createTempTestDirectory();
        Path curseForgeDir = tempBase.resolve("curseforge").resolve("minecraft");
        Files.createDirectories(curseForgeDir);
        
        Path instancesDir = curseForgeDir.resolve("Instances");
        Files.createDirectories(instancesDir);
        
        // Create test instance
        Path testInstance = instancesDir.resolve("Test Modpack");
        Files.createDirectories(testInstance);
        Files.createDirectories(testInstance.resolve("saves"));
        
        // Create instance metadata
        String instanceJson = "{\n" +
            "  \"name\": \"Test Modpack\",\n" +
            "  \"gameVersion\": \"1.20.1\",\n" +
            "  \"version\": \"1.0.0\"\n" +
            "}";
        Files.write(testInstance.resolve("minecraftinstance.json"), instanceJson.getBytes());
        
        return curseForgeDir;
    }
    
    /**
     * Creates a test Prism Launcher directory structure
     */
    public static Path createPrismStructure(FileSystem fileSystem) throws Exception {
        Path tempBase = createTempTestDirectory();
        Path prismDir = tempBase.resolve("PrismLauncher");
        Files.createDirectories(prismDir);
        
        Path instancesDir = prismDir.resolve("instances");
        Files.createDirectories(instancesDir);
        
        // Create test instance
        Path testInstance = instancesDir.resolve("TestInstance");
        Files.createDirectories(testInstance);
        
        Path minecraftDir = testInstance.resolve(".minecraft");
        Files.createDirectories(minecraftDir);
        Files.createDirectories(minecraftDir.resolve("saves"));
        
        // Create instance config
        String instanceConfig = "name=Test Instance\n" +
            "IntendedVersion=1.20.1\n" +
            "iconKey=default\n";
        Files.write(testInstance.resolve("instance.cfg"), instanceConfig.getBytes());
        
        return prismDir;
    }
    
    /**
     * Creates a test vanilla Minecraft directory structure
     */
    public static Path createVanillaStructure(FileSystem fileSystem) throws Exception {
        Path tempBase = createTempTestDirectory();
        Path minecraftDir = tempBase.resolve(".minecraft");
        Files.createDirectories(minecraftDir);
        
        Path savesDir = minecraftDir.resolve("saves");
        Files.createDirectories(savesDir);
        
        // Create launcher profiles
        String launcherProfiles = "{\n" +
            "  \"clientToken\": \"test-token\",\n" +
            "  \"profiles\": {\n" +
            "    \"default\": {\n" +
            "      \"name\": \"Default\",\n" +
            "      \"lastVersionId\": \"1.20.1\"\n" +
            "    }\n" +
            "  }\n" +
            "}";
        Files.write(minecraftDir.resolve("launcher_profiles.json"), launcherProfiles.getBytes());
        
        return minecraftDir;
    }
    
    /**
     * Creates multiple test worlds for testing
     */
    public static List<MinecraftWorld> createTestWorlds(FileSystem fileSystem, int count) throws Exception {
        List<MinecraftWorld> worlds = new ArrayList<>();
        
        for (int i = 1; i <= count; i++) {
            String worldName = "TestWorld" + i;
            Path worldPath = createTestWorld(fileSystem, worldName);
            MinecraftWorld world = createTestMinecraftWorld(worldPath, worldName);
            worlds.add(world);
        }
        
        return worlds;
    }
    
    /**
     * Creates a temporary directory for testing
     */
    public static Path createTempDirectory(FileSystem fileSystem, String prefix) throws Exception {
        return Files.createTempDirectory(prefix + System.currentTimeMillis());
    }
    
    /**
     * Utility method to wait for asynchronous operations in tests
     */
    public static void waitForAsyncOperation(long timeoutMs) throws InterruptedException {
        Thread.sleep(timeoutMs);
    }
    
    /**
     * Creates a test ZIP file with world data
     */
    public static Path createTestWorldZip(FileSystem fileSystem, String worldName) throws Exception {
        Path zipPath = Files.createTempFile(worldName, ".zip");
        
        // Write minimal ZIP file header (simplified for testing)
        byte[] zipHeader = {0x50, 0x4B, 0x03, 0x04}; // ZIP file signature
        Files.write(zipPath, zipHeader);
        
        return zipPath;
    }
    
    /**
     * Validates that a world directory has the expected structure
     */
    public static boolean isValidWorldDirectory(Path worldDir) {
        try {
            return Files.exists(worldDir) &&
                   Files.isDirectory(worldDir) &&
                   Files.exists(worldDir.resolve("level.dat"));
        } catch (Exception e) {
            return false;
        }
    }
}
