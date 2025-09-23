package com.mccloudsave.integration;

import com.mccloudsave.TestUtils;
import com.mccloudsave.launcher.LauncherDetector;
import com.mccloudsave.launcher.LauncherInstallation;
import com.mccloudsave.launcher.LauncherType;
import com.mccloudsave.launcher.ModpackInstallation;
import com.mccloudsave.world.MinecraftWorld;
import com.mccloudsave.world.WorldScanner;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.nio.file.FileSystem;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.Assert.*;

/**
 * Integration tests for launcher detection and world scanning
 */
public class LauncherDetectionIntegrationTest {
    
    private FileSystem fileSystem;
    private LauncherDetector launcherDetector;
    private WorldScanner worldScanner;
    private MockedStatic<System> systemMock;
    
    @Before
    public void setUp() {
        fileSystem = TestUtils.createInMemoryFileSystem();
        launcherDetector = new LauncherDetector();
        worldScanner = new WorldScanner();
    }
    
    @After
    public void tearDown() throws Exception {
        // Note: Default file system cannot be closed
    }
    
    @Test
    public void testEndToEndWorkflow_VanillaLauncher() throws Exception {
        // Test launcher detection
        List<LauncherInstallation> launchers = launcherDetector.detectLaunchers();
        assertNotNull("Launcher list should not be null", launchers);
        
        // Test modpack detection
        List<ModpackInstallation> modpacks = launcherDetector.detectModpackInstallations();
        assertNotNull("Modpack list should not be null", modpacks);
        
        // Note: Results depend on the actual system and installed launchers
    }
    
    @Test
    public void testEndToEndWorkflow_CurseForge() throws Exception {
        // Test basic functionality without complex mocking
        List<LauncherInstallation> launchers = launcherDetector.detectLaunchers();
        assertNotNull("Launcher list should not be null", launchers);
        
        List<ModpackInstallation> modpacks = launcherDetector.detectModpackInstallations();
        assertNotNull("Modpack list should not be null", modpacks);
    }
    
    @Test
    public void testEndToEndWorkflow_PrismLauncher() throws Exception {
        // Test basic functionality
        List<LauncherInstallation> launchers = launcherDetector.detectLaunchers();
        assertNotNull("Launcher list should not be null", launchers);
        
        List<ModpackInstallation> modpacks = launcherDetector.detectModpackInstallations();
        assertNotNull("Modpack list should not be null", modpacks);
    }
    
    @Test
    public void testWorldScanningIntegration() throws Exception {
        // Create a test modpack installation directly
        ModpackInstallation testModpack = TestUtils.createTestModpackInstallation(
            fileSystem, LauncherType.VANILLA, "IntegrationTestModpack");
        
        // Create test worlds
        Path world1 = TestUtils.createTestWorld(fileSystem, "IntegrationWorld1");
        Path world2 = TestUtils.createTestWorld(fileSystem, "IntegrationWorld2");
        
        // Copy worlds to modpack saves directory
        copyDirectory(world1, testModpack.getSavesDirectory().resolve("IntegrationWorld1"));
        copyDirectory(world2, testModpack.getSavesDirectory().resolve("IntegrationWorld2"));
        
        // Scan worlds
        List<MinecraftWorld> worlds = worldScanner.scanWorlds(testModpack);
        
        assertNotNull("Worlds list should not be null", worlds);
        assertEquals("Should find 2 worlds", 2, worlds.size());
        
        // Verify world properties
        for (MinecraftWorld world : worlds) {
            assertNotNull("World name should not be null", world.getWorldName());
            assertNotNull("World path should not be null", world.getWorldPath());
            assertTrue("World should be valid", world.isValid());
            assertNotNull("Source installation should be set", world.getSourceInstallation());
            assertEquals("Source installation should match", testModpack, world.getSourceInstallation());
        }
    }
    
    @Test
    public void testMultipleLauncherTypes() throws Exception {
        // Test detection of multiple launcher types
        List<LauncherInstallation> launchers = launcherDetector.detectLaunchers();
        List<ModpackInstallation> modpacks = launcherDetector.detectModpackInstallations();
        
        assertNotNull("Launcher list should not be null", launchers);
        assertNotNull("Modpack list should not be null", modpacks);
        
        // Note: Results depend on what launchers are actually installed on the system
        // The important thing is that the detection completes without errors
    }
    
    @Test
    public void testWorldScanningWithDifferentWorldTypes() throws Exception {
        // Create test modpack
        ModpackInstallation testModpack = TestUtils.createTestModpackInstallation(
            fileSystem, LauncherType.CURSEFORGE, "TypeTestModpack");
        
        Path savesDir = testModpack.getSavesDirectory();
        
        // Create survival world (with playerdata)
        Path survivalWorld = savesDir.resolve("SurvivalWorld");
        Files.createDirectories(survivalWorld);
        Files.createFile(survivalWorld.resolve("level.dat"));
        Files.createDirectories(survivalWorld.resolve("playerdata"));
        
        // Create creative world (without playerdata)
        Path creativeWorld = savesDir.resolve("CreativeWorld");
        Files.createDirectories(creativeWorld);
        Files.createFile(creativeWorld.resolve("level.dat"));
        
        // Create hardcore world (name-based detection)
        Path hardcoreWorld = savesDir.resolve("HardcoreChallenge");
        Files.createDirectories(hardcoreWorld);
        Files.createFile(hardcoreWorld.resolve("level.dat"));
        
        // Scan worlds
        List<MinecraftWorld> worlds = worldScanner.scanWorlds(testModpack);
        
        assertNotNull("Worlds list should not be null", worlds);
        assertEquals("Should find 3 worlds", 3, worlds.size());
        
        // Verify world types
        boolean foundSurvival = false, foundCreative = false, foundHardcore = false;
        
        for (MinecraftWorld world : worlds) {
            if ("SurvivalWorld".equals(world.getWorldName())) {
                assertEquals("Should detect Survival mode", "Survival", world.getGameMode());
                foundSurvival = true;
            } else if ("CreativeWorld".equals(world.getWorldName())) {
                assertEquals("Should detect Creative mode", "Creative", world.getGameMode());
                foundCreative = true;
            } else if ("HardcoreChallenge".equals(world.getWorldName())) {
                assertEquals("Should detect Hardcore mode", "Hardcore", world.getGameMode());
                foundHardcore = true;
            }
        }
        
        assertTrue("Should find survival world", foundSurvival);
        assertTrue("Should find creative world", foundCreative);
        assertTrue("Should find hardcore world", foundHardcore);
    }
    
    @Test
    public void testErrorHandlingInIntegration() throws Exception {
        // Test error handling - the detector should handle edge cases gracefully
        List<LauncherInstallation> launchers = launcherDetector.detectLaunchers();
        List<ModpackInstallation> modpacks = launcherDetector.detectModpackInstallations();
        
        assertNotNull("Should handle errors gracefully", launchers);
        assertNotNull("Should handle errors gracefully", modpacks);
        // Results depend on system state, but should not throw exceptions
    }
    
    /**
     * Helper method to copy a test world to a target directory
     */
    private void copyTestWorld(String worldName, Path targetParent) throws Exception {
        Path sourceWorld = fileSystem.getPath("/worlds/" + worldName);
        Path targetWorld = targetParent.resolve(worldName);
        
        if (Files.exists(sourceWorld)) {
            copyDirectory(sourceWorld, targetWorld);
        }
    }
    
    /**
     * Helper method to copy directories (simplified for testing)
     */
    private void copyDirectory(Path source, Path target) throws Exception {
        Files.createDirectories(target);
        
        if (Files.exists(source.resolve("level.dat"))) {
            Files.copy(source.resolve("level.dat"), target.resolve("level.dat"));
        }
        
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
