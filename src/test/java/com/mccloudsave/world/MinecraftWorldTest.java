package com.mccloudsave.world;

import com.mccloudsave.TestUtils;
import com.mccloudsave.launcher.ModpackInstallation;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.nio.file.FileSystem;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.junit.Assert.*;

/**
 * Unit tests for MinecraftWorld model
 */
public class MinecraftWorldTest {
    
    private FileSystem fileSystem;
    
    @Before
    public void setUp() {
        fileSystem = TestUtils.createInMemoryFileSystem();
    }
    
    @After
    public void tearDown() throws Exception {
        // Note: Default file system cannot be closed
    }
    
    @Test
    public void testConstructor_WithSourceInstallation() throws Exception {
        Path worldPath = TestUtils.createTestWorld(fileSystem, "TestWorld");
        ModpackInstallation sourceInstallation = TestUtils.createTestModpackInstallation(
            fileSystem, com.mccloudsave.launcher.LauncherType.VANILLA, "TestModpack");
        
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime created = now.minusDays(7);
        
        MinecraftWorld world = new MinecraftWorld(
            "TestWorld",
            worldPath,
            now,
            created,
            "Survival",
            "Normal",
            1024 * 1024,
            "1.20.1",
            "12345",
            false,
            true,
            "Default",
            worldPath.resolve("icon.png"),
            true,
            sourceInstallation
        );
        
        assertEquals("World name should match", "TestWorld", world.getWorldName());
        assertEquals("World path should match", worldPath, world.getWorldPath());
        assertEquals("Last played should match", now, world.getLastPlayed());
        assertEquals("Creation date should match", created, world.getCreationDate());
        assertEquals("Game mode should match", "Survival", world.getGameMode());
        assertEquals("Difficulty should match", "Normal", world.getDifficulty());
        assertEquals("World size should match", 1024 * 1024, world.getWorldSize());
        assertEquals("Minecraft version should match", "1.20.1", world.getMinecraftVersion());
        assertEquals("Seed should match", "12345", world.getSeed());
        assertFalse("Should not be hardcore", world.isHardcore());
        assertTrue("Cheats should be enabled", world.isCheatsEnabled());
        assertEquals("Level type should match", "Default", world.getLevelType());
        assertEquals("Icon path should match", worldPath.resolve("icon.png"), world.getIconPath());
        assertTrue("World should be valid", world.isValid());
        assertEquals("Source installation should match", sourceInstallation, world.getSourceInstallation());
    }
    
    @Test
    public void testConstructor_WithoutSourceInstallation() throws Exception {
        Path worldPath = TestUtils.createTestWorld(fileSystem, "TestWorld");
        LocalDateTime now = LocalDateTime.now();
        
        MinecraftWorld world = new MinecraftWorld(
            "TestWorld",
            worldPath,
            now,
            now.minusDays(5),
            "Creative",
            "Peaceful",
            512 * 1024,
            "1.19.4",
            "67890",
            true,
            false,
            "Superflat",
            null,
            true
        );
        
        assertEquals("World name should match", "TestWorld", world.getWorldName());
        assertEquals("Game mode should match", "Creative", world.getGameMode());
        assertEquals("Difficulty should match", "Peaceful", world.getDifficulty());
        assertTrue("Should be hardcore", world.isHardcore());
        assertFalse("Cheats should be disabled", world.isCheatsEnabled());
        assertEquals("Level type should match", "Superflat", world.getLevelType());
        assertNull("Icon path should be null", world.getIconPath());
        assertNull("Source installation should be null", world.getSourceInstallation());
    }
    
    @Test
    public void testGetFormattedSize_Bytes() {
        Path worldPath = fileSystem.getPath("/test");
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "TestWorld");
        
        // Create world with size in bytes
        MinecraftWorld smallWorld = new MinecraftWorld(
            "SmallWorld", worldPath, LocalDateTime.now(), LocalDateTime.now(),
            "Survival", "Normal", 512, "1.20.1", "12345", false, false, "Default", null, true
        );
        
        assertEquals("Should format bytes correctly", "512 B", smallWorld.getFormattedSize());
    }
    
    @Test
    public void testGetFormattedSize_Kilobytes() {
        Path worldPath = fileSystem.getPath("/test");
        
        MinecraftWorld world = new MinecraftWorld(
            "MediumWorld", worldPath, LocalDateTime.now(), LocalDateTime.now(),
            "Survival", "Normal", 2048, "1.20.1", "12345", false, false, "Default", null, true
        );
        
        assertEquals("Should format kilobytes correctly", "2.0 KB", world.getFormattedSize());
    }
    
    @Test
    public void testGetFormattedSize_Megabytes() {
        Path worldPath = fileSystem.getPath("/test");
        
        MinecraftWorld world = new MinecraftWorld(
            "LargeWorld", worldPath, LocalDateTime.now(), LocalDateTime.now(),
            "Survival", "Normal", 5 * 1024 * 1024, "1.20.1", "12345", false, false, "Default", null, true
        );
        
        assertEquals("Should format megabytes correctly", "5.0 MB", world.getFormattedSize());
    }
    
    @Test
    public void testGetFormattedSize_Gigabytes() {
        Path worldPath = fileSystem.getPath("/test");
        
        MinecraftWorld world = new MinecraftWorld(
            "HugeWorld", worldPath, LocalDateTime.now(), LocalDateTime.now(),
            "Survival", "Normal", 3L * 1024 * 1024 * 1024, "1.20.1", "12345", false, false, "Default", null, true
        );
        
        assertEquals("Should format gigabytes correctly", "3.0 GB", world.getFormattedSize());
    }
    
    @Test
    public void testGetIconAsBase64_WithIcon() throws Exception {
        Path worldPath = TestUtils.createTestWorld(fileSystem, "IconWorld");
        
        // Create a test icon
        byte[] iconData = {(byte)0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}; // PNG header
        Path iconPath = worldPath.resolve("icon.png");
        Files.write(iconPath, iconData);
        
        MinecraftWorld world = new MinecraftWorld(
            "IconWorld", worldPath, LocalDateTime.now(), LocalDateTime.now(),
            "Survival", "Normal", 1024, "1.20.1", "12345", false, false, "Default", iconPath, true
        );
        
        String base64Icon = world.getIconAsBase64();
        
        assertNotNull("Should return base64 encoded icon", base64Icon);
        assertFalse("Base64 string should not be empty", base64Icon.isEmpty());
        
        // Decode and verify
        byte[] decodedIcon = java.util.Base64.getDecoder().decode(base64Icon);
        assertArrayEquals("Decoded icon should match original", iconData, decodedIcon);
    }
    
    @Test
    public void testGetIconAsBase64_NoIcon() {
        Path worldPath = fileSystem.getPath("/test");
        
        MinecraftWorld world = new MinecraftWorld(
            "NoIconWorld", worldPath, LocalDateTime.now(), LocalDateTime.now(),
            "Survival", "Normal", 1024, "1.20.1", "12345", false, false, "Default", null, true
        );
        
        String base64Icon = world.getIconAsBase64();
        
        assertNull("Should return null when no icon", base64Icon);
    }
    
    @Test
    public void testGetIconAsBase64_NonExistentIcon() throws Exception {
        Path worldPath = TestUtils.createTestWorld(fileSystem, "MissingIconWorld");
        Path nonExistentIcon = worldPath.resolve("missing_icon.png");
        
        MinecraftWorld world = new MinecraftWorld(
            "MissingIconWorld", worldPath, LocalDateTime.now(), LocalDateTime.now(),
            "Survival", "Normal", 1024, "1.20.1", "12345", false, false, "Default", nonExistentIcon, true
        );
        
        String base64Icon = world.getIconAsBase64();
        
        assertNull("Should return null for non-existent icon", base64Icon);
    }
    
    @Test
    public void testToString_WithSourceInstallation() throws Exception {
        Path worldPath = fileSystem.getPath("/test");
        ModpackInstallation sourceInstallation = TestUtils.createTestModpackInstallation(
            fileSystem, com.mccloudsave.launcher.LauncherType.CURSEFORGE, "TestModpack");
        
        MinecraftWorld world = new MinecraftWorld(
            "TestWorld", worldPath, LocalDateTime.now(), LocalDateTime.now(),
            "Survival", "Normal", 1024 * 1024, "1.20.1", "12345", false, false, "Default", null, true, sourceInstallation
        );
        
        String toString = world.toString();
        
        assertTrue("Should contain world name", toString.contains("TestWorld"));
        assertTrue("Should contain game mode", toString.contains("Survival"));
        assertTrue("Should contain formatted size", toString.contains("1.0 MB"));
        assertTrue("Should contain source installation info", toString.contains("CurseForge"));
    }
    
    @Test
    public void testToString_WithoutSourceInstallation() {
        Path worldPath = fileSystem.getPath("/test");
        
        MinecraftWorld world = new MinecraftWorld(
            "TestWorld", worldPath, LocalDateTime.now(), LocalDateTime.now(),
            "Creative", "Peaceful", 512 * 1024, "1.20.1", "12345", false, false, "Default", null, true
        );
        
        String toString = world.toString();
        
        assertTrue("Should contain world name", toString.contains("TestWorld"));
        assertTrue("Should contain game mode", toString.contains("Creative"));
        assertTrue("Should contain formatted size", toString.contains("512.0 KB"));
        assertFalse("Should not contain source installation info", toString.contains("["));
    }
    
    @Test
    public void testEquals_SamePath() {
        Path worldPath = fileSystem.getPath("/test/world");
        LocalDateTime now = LocalDateTime.now();
        
        MinecraftWorld world1 = new MinecraftWorld(
            "World1", worldPath, now, now, "Survival", "Normal", 1024, "1.20.1", "12345", false, false, "Default", null, true
        );
        
        MinecraftWorld world2 = new MinecraftWorld(
            "World2", worldPath, now.minusHours(1), now.minusDays(1), "Creative", "Peaceful", 2048, "1.19.4", "67890", true, true, "Superflat", null, false
        );
        
        assertEquals("Worlds with same path should be equal", world1, world2);
        assertEquals("Hash codes should be equal", world1.hashCode(), world2.hashCode());
    }
    
    @Test
    public void testEquals_DifferentPath() {
        Path worldPath1 = fileSystem.getPath("/test/world1");
        Path worldPath2 = fileSystem.getPath("/test/world2");
        LocalDateTime now = LocalDateTime.now();
        
        MinecraftWorld world1 = new MinecraftWorld(
            "World1", worldPath1, now, now, "Survival", "Normal", 1024, "1.20.1", "12345", false, false, "Default", null, true
        );
        
        MinecraftWorld world2 = new MinecraftWorld(
            "World1", worldPath2, now, now, "Survival", "Normal", 1024, "1.20.1", "12345", false, false, "Default", null, true
        );
        
        assertNotEquals("Worlds with different paths should not be equal", world1, world2);
    }
    
    @Test
    public void testEquals_Null() {
        Path worldPath = fileSystem.getPath("/test");
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "TestWorld");
        
        assertNotEquals("World should not equal null", world, null);
    }
    
    @Test
    public void testEquals_DifferentClass() {
        Path worldPath = fileSystem.getPath("/test");
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "TestWorld");
        
        assertNotEquals("World should not equal string", world, "not a world");
    }
    
    @Test
    public void testEquals_SameInstance() {
        Path worldPath = fileSystem.getPath("/test");
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "TestWorld");
        
        assertEquals("World should equal itself", world, world);
    }
}
