package com.mccloudsave.world;

import com.mccloudsave.TestUtils;
import com.mccloudsave.launcher.LauncherType;
import com.mccloudsave.launcher.ModpackInstallation;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.nio.file.FileSystem;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Unit tests for WorldScanner
 */
public class WorldScannerTest {
    
    private FileSystem fileSystem;
    private WorldScanner worldScanner;
    
    @Before
    public void setUp() {
        fileSystem = TestUtils.createInMemoryFileSystem();
        worldScanner = new WorldScanner();
    }
    
    @After
    public void tearDown() throws Exception {
        // Note: Default file system cannot be closed
    }
    
    @Test
    public void testScanWorlds_ValidModpackInstallation() throws Exception {
        // Create test modpack installation
        ModpackInstallation modpack = TestUtils.createTestModpackInstallation(
            fileSystem, LauncherType.CURSEFORGE, "TestModpack");
        
        // Create test worlds
        Path world1Path = TestUtils.createTestWorld(fileSystem, "World1");
        Path world2Path = TestUtils.createTestWorld(fileSystem, "World2");
        
        // Copy worlds to modpack saves directory
        Path savesDir = modpack.getSavesDirectory();
        
        copyDirectory(world1Path, savesDir.resolve("World1"));
        copyDirectory(world2Path, savesDir.resolve("World2"));
        
        List<MinecraftWorld> worlds = worldScanner.scanWorlds(modpack);
        
        assertNotNull("Worlds list should not be null", worlds);
        assertEquals("Should find 2 worlds", 2, worlds.size());
        
        // Verify world names
        assertTrue("Should contain World1", 
            worlds.stream().anyMatch(w -> "World1".equals(w.getWorldName())));
        assertTrue("Should contain World2", 
            worlds.stream().anyMatch(w -> "World2".equals(w.getWorldName())));
    }
    
    @Test
    public void testScanWorlds_EmptyModpack() throws Exception {
        // Create modpack with no worlds
        ModpackInstallation modpack = TestUtils.createTestModpackInstallation(
            fileSystem, LauncherType.VANILLA, "EmptyModpack");
        
        List<MinecraftWorld> worlds = worldScanner.scanWorlds(modpack);
        
        assertNotNull("Worlds list should not be null", worlds);
        assertTrue("Should find no worlds in empty modpack", worlds.isEmpty());
    }
    
    @Test
    public void testScanWorlds_InvalidModpack() {
        // Test with null modpack
        List<MinecraftWorld> worlds = worldScanner.scanWorlds((ModpackInstallation) null);
        
        assertNotNull("Worlds list should not be null", worlds);
        assertTrue("Should return empty list for null modpack", worlds.isEmpty());
    }
    
    @Test
    public void testScanWorlds_NonExistentSavesDirectory() throws Exception {
        // Create modpack with non-existent saves directory
        Path instanceDir = fileSystem.getPath("/instances/BrokenModpack");
        Files.createDirectories(instanceDir);
        Path nonExistentSaves = instanceDir.resolve("nonexistent");
        
        ModpackInstallation modpack = new ModpackInstallation(
            "broken", "Broken Modpack", LauncherType.CURSEFORGE,
            instanceDir, nonExistentSaves, "1.20.1", "Broken", "1.0", false, false);
        
        List<MinecraftWorld> worlds = worldScanner.scanWorlds(modpack);
        
        assertNotNull("Worlds list should not be null", worlds);
        assertTrue("Should return empty list for non-existent directory", worlds.isEmpty());
    }
    
    @Test
    public void testScanWorlds_WorldsWithoutLevelDat() throws Exception {
        // Create a completely clean modpack with unique name
        String uniqueModpackName = "InvalidWorldsTestModpack_" + System.currentTimeMillis();
        ModpackInstallation modpack = TestUtils.createTestModpackInstallation(
            fileSystem, LauncherType.PRISM, uniqueModpackName);
        
        // Ensure saves directory is completely empty
        Path savesDir = modpack.getSavesDirectory();
        if (Files.exists(savesDir)) {
            Files.walk(savesDir)
                 .sorted((a, b) -> b.compareTo(a)) // reverse order for deletion
                 .forEach(path -> {
                     try {
                         if (!path.equals(savesDir)) {
                             Files.deleteIfExists(path);
                         }
                     } catch (Exception e) {
                         // ignore deletion errors
                     }
                 });
        }
        
        // Create invalid world (no level.dat)
        Path invalidWorld = savesDir.resolve("InvalidWorld");
        Files.createDirectories(invalidWorld);
        Files.createFile(invalidWorld.resolve("some_other_file.txt"));
        
        // Create another invalid directory
        Path anotherInvalidWorld = savesDir.resolve("AnotherInvalidWorld");
        Files.createDirectories(anotherInvalidWorld);
        Files.createFile(anotherInvalidWorld.resolve("not_level_dat.txt"));
        
        List<MinecraftWorld> worlds = worldScanner.scanWorlds(modpack);
        
        assertNotNull("Worlds list should not be null", worlds);
        // The scanner should ignore directories without level.dat files
        assertEquals("Should find no valid worlds (only invalid directories)", 0, worlds.size());
    }
    
    @Test
    public void testScanWorlds_WorldWithIcon() throws Exception {
        // Create modpack
        ModpackInstallation modpack = TestUtils.createTestModpackInstallation(
            fileSystem, LauncherType.VANILLA, "TestModpack");
        
        // Create world with icon
        Path worldDir = modpack.getSavesDirectory().resolve("WorldWithIcon");
        Files.createDirectories(worldDir);
        Files.createFile(worldDir.resolve("level.dat"));
        
        // Create a test icon
        byte[] iconData = {(byte)0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}; // PNG header
        Files.write(worldDir.resolve("icon.png"), iconData);
        
        List<MinecraftWorld> worlds = worldScanner.scanWorlds(modpack);
        
        assertNotNull("Worlds list should not be null", worlds);
        assertEquals("Should find 1 world", 1, worlds.size());
        
        MinecraftWorld world = worlds.get(0);
        assertEquals("World name should match", "WorldWithIcon", world.getWorldName());
        assertNotNull("World should have icon path", world.getIconPath());
        assertTrue("Icon file should exist", Files.exists(world.getIconPath()));
    }
    
    @Test
    public void testScanWorlds_MultipleWorldTypes() throws Exception {
        // Create modpack
        ModpackInstallation modpack = TestUtils.createTestModpackInstallation(
            fileSystem, LauncherType.CURSEFORGE, "MultiWorldModpack");
        
        Path savesDir = modpack.getSavesDirectory();
        
        // Create world with playerdata (should be detected as Survival)
        Path survivalWorld = savesDir.resolve("SurvivalWorld");
        Files.createDirectories(survivalWorld);
        Files.createFile(survivalWorld.resolve("level.dat"));
        Files.createDirectories(survivalWorld.resolve("playerdata"));
        
        // Create world without playerdata (should be detected as Creative)
        Path creativeWorld = savesDir.resolve("CreativeWorld");
        Files.createDirectories(creativeWorld);
        Files.createFile(creativeWorld.resolve("level.dat"));
        
        // Create hardcore world (based on name)
        Path hardcoreWorld = savesDir.resolve("HardcoreWorld");
        Files.createDirectories(hardcoreWorld);
        Files.createFile(hardcoreWorld.resolve("level.dat"));
        
        List<MinecraftWorld> worlds = worldScanner.scanWorlds(modpack);
        
        assertNotNull("Worlds list should not be null", worlds);
        assertEquals("Should find 3 worlds", 3, worlds.size());
        
        // Verify world types are detected
        for (MinecraftWorld world : worlds) {
            if ("SurvivalWorld".equals(world.getWorldName())) {
                assertEquals("Should detect Survival mode", "Survival", world.getGameMode());
            } else if ("CreativeWorld".equals(world.getWorldName())) {
                assertEquals("Should detect Creative mode", "Creative", world.getGameMode());
            } else if ("HardcoreWorld".equals(world.getWorldName())) {
                assertEquals("Should detect Hardcore mode", "Hardcore", world.getGameMode());
            }
        }
    }
    
    @Test
    public void testScanWorlds_SourceInstallationTracking() throws Exception {
        // Create modpack
        ModpackInstallation modpack = TestUtils.createTestModpackInstallation(
            fileSystem, LauncherType.PRISM, "SourceTestModpack");
        
        // Create test world
        Path worldDir = modpack.getSavesDirectory().resolve("TestWorld");
        Files.createDirectories(worldDir);
        Files.createFile(worldDir.resolve("level.dat"));
        
        List<MinecraftWorld> worlds = worldScanner.scanWorlds(modpack);
        
        assertNotNull("Worlds list should not be null", worlds);
        assertEquals("Should find 1 world", 1, worlds.size());
        
        MinecraftWorld world = worlds.get(0);
        assertNotNull("World should have source installation", world.getSourceInstallation());
        assertEquals("Source installation should match", modpack, world.getSourceInstallation());
    }
    
    /**
     * Helper method to copy directories (simplified for testing)
     */
    private void copyDirectory(Path source, Path target) throws Exception {
        Files.createDirectories(target);
        
        if (Files.exists(source.resolve("level.dat"))) {
            Files.copy(source.resolve("level.dat"), target.resolve("level.dat"));
        }
        
        // Copy other important files
        if (Files.exists(source.resolve("icon.png"))) {
            Files.copy(source.resolve("icon.png"), target.resolve("icon.png"));
        }
        
        // Copy directories
        if (Files.exists(source.resolve("playerdata"))) {
            Files.createDirectories(target.resolve("playerdata"));
        }
        if (Files.exists(source.resolve("data"))) {
            Files.createDirectories(target.resolve("data"));
        }
        if (Files.exists(source.resolve("region"))) {
            Files.createDirectories(target.resolve("region"));
        }
    }
}
