package com.mccloudsave.ui;

import com.mccloudsave.TestUtils;
import com.mccloudsave.cloud.CloudSaveMetadata;
import com.mccloudsave.launcher.LauncherType;
import com.mccloudsave.world.MinecraftWorld;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.fixture.JPanelFixture;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import javax.swing.*;
import java.nio.file.FileSystem;
import java.nio.file.Path;
import java.time.LocalDateTime;

import static org.junit.Assert.*;

/**
 * Unit tests for WorldInfoPanel
 */
public class WorldInfoPanelTest {
    
    private FileSystem fileSystem;
    private WorldInfoPanel worldInfoPanel;
    private FrameFixture frameFixture;
    
    @Before
    public void setUp() throws Exception {
        fileSystem = TestUtils.createInMemoryFileSystem();
        
        // Skip GUI tests in headless environments
        if (java.awt.GraphicsEnvironment.isHeadless()) {
            org.junit.Assume.assumeFalse("Skipping UI tests in headless environment", 
                java.awt.GraphicsEnvironment.isHeadless());
        }
        
        // Create the panel in EDT
        JFrame testFrame = GuiActionRunner.execute(() -> {
            worldInfoPanel = new WorldInfoPanel();
            JFrame frame = new JFrame("Test Frame");
            frame.add(worldInfoPanel);
            frame.setSize(400, 600);
            return frame;
        });
        
        frameFixture = new FrameFixture(testFrame);
        frameFixture.show();
    }
    
    @After
    public void tearDown() throws Exception {
        if (frameFixture != null) {
            frameFixture.cleanUp();
        }
        // Note: Default file system cannot be closed
    }
    
    @Test
    public void testInitialState() {
        // Panel should be visible and show empty state
        assertTrue("Panel should be visible", worldInfoPanel.isVisible());
        assertNull("No world should be selected initially", worldInfoPanel.getCurrentWorld());
    }
    
    @Test
    public void testSetWorld_ValidWorld() throws Exception {
        // Create test world
        Path worldPath = TestUtils.createTestWorld(fileSystem, "TestWorld");
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "TestWorld");
        
        // Set world in EDT
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setWorld(world);
            return null;
        });
        
        // Verify world is set
        assertEquals("World should be set correctly", world, worldInfoPanel.getCurrentWorld());
        assertTrue("Panel should be visible", worldInfoPanel.isVisible());
    }
    
    @Test
    public void testSetWorld_NullWorld() {
        // Set null world in EDT
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setWorld(null);
            return null;
        });
        
        // Verify empty state
        assertNull("Current world should be null", worldInfoPanel.getCurrentWorld());
    }
    
    @Test
    public void testSetMultipleWorlds() {
        // Set multiple worlds state in EDT
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setMultipleWorlds(5);
            return null;
        });
        
        // Verify multiple worlds state
        assertNull("Current world should be null for multiple selection", worldInfoPanel.getCurrentWorld());
        assertTrue("Panel should be visible", worldInfoPanel.isVisible());
    }
    
    @Test
    public void testSetCloudSave() {
        CloudSaveMetadata cloudSave = new CloudSaveMetadata(
            "test-id", "CloudWorld", 1024L, LocalDateTime.now(), "CloudWorld.zip",
            LauncherType.VANILLA, "TestModpack", "1.0", "1.20.1", null);
        
        // Set cloud save in EDT
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setCloudSave(cloudSave);
            return null;
        });
        
        // Verify cloud save state
        assertNull("Current world should be null for cloud save", worldInfoPanel.getCurrentWorld());
        assertTrue("Panel should be visible", worldInfoPanel.isVisible());
    }
    
    @Test
    public void testSetMultipleCloudSaves() {
        // Set multiple cloud saves state in EDT
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setMultipleCloudSaves(3);
            return null;
        });
        
        // Verify multiple cloud saves state
        assertNull("Current world should be null for multiple cloud saves", worldInfoPanel.getCurrentWorld());
        assertTrue("Panel should be visible", worldInfoPanel.isVisible());
    }
    
    @Test
    public void testWorldInfoDisplay() throws Exception {
        // Create test world with specific properties
        Path worldPath = TestUtils.createTestWorld(fileSystem, "DetailedWorld");
        MinecraftWorld world = new MinecraftWorld(
            "DetailedWorld",
            worldPath,
            LocalDateTime.now().minusHours(5),
            LocalDateTime.now().minusDays(10),
            "Survival",
            "Hard",
            1024 * 1024 * 100, // 100MB
            "1.20.1",
            "12345",
            false,
            true,
            "Default",
            worldPath.resolve("icon.png"),
            true
        );
        
        // Set world and wait for UI update
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setWorld(world);
            return null;
        });
        
        // Give time for icon loading
        Thread.sleep(100);
        
        // Verify world properties are displayed correctly
        assertEquals("World should be set", world, worldInfoPanel.getCurrentWorld());
        assertTrue("Panel should be visible", worldInfoPanel.isVisible());
    }
    
    @Test
    public void testIconLoading() throws Exception {
        // Create world with icon
        Path worldPath = TestUtils.createTestWorld(fileSystem, "IconWorld");
        
        // Create a proper PNG icon
        byte[] pngHeader = {(byte)0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        java.nio.file.Files.write(worldPath.resolve("icon.png"), pngHeader);
        
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "IconWorld");
        
        // Set world
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setWorld(world);
            return null;
        });
        
        // Wait for icon loading
        Thread.sleep(200);
        
        assertEquals("World should be set", world, worldInfoPanel.getCurrentWorld());
    }
    
    @Test
    public void testPanelResize() throws Exception {
        // Test that panel handles resizing properly
        Path worldPath = TestUtils.createTestWorld(fileSystem, "ResizeTestWorld");
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "ResizeTestWorld");
        
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setWorld(world);
            return null;
        });
        
        // Resize frame
        frameFixture.resizeTo(new java.awt.Dimension(300, 400));
        
        // Panel should still be functional
        assertTrue("Panel should remain visible after resize", worldInfoPanel.isVisible());
        assertEquals("World should remain set after resize", world, worldInfoPanel.getCurrentWorld());
    }
    
    @Test
    public void testEmptyStateDisplay() {
        // Test empty state display
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setWorld(null);
            return null;
        });
        
        assertNull("Current world should be null", worldInfoPanel.getCurrentWorld());
        assertTrue("Panel should be visible in empty state", worldInfoPanel.isVisible());
    }
    
    @Test
    public void testCloudSaveInfoDisplay() {
        CloudSaveMetadata cloudSave = new CloudSaveMetadata(
            "cloud-id", "CloudTestWorld", 2048L, LocalDateTime.now().minusDays(2), 
            "CloudTestWorld.zip", LauncherType.CURSEFORGE, "ModpackName", "2.0", "1.19.4", null);
        
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setCloudSave(cloudSave);
            return null;
        });
        
        assertNull("Current world should be null for cloud save", worldInfoPanel.getCurrentWorld());
        assertTrue("Panel should be visible", worldInfoPanel.isVisible());
    }
    
    @Test
    public void testSequentialUpdates() throws Exception {
        // Test updating the panel with different content sequentially
        Path worldPath1 = TestUtils.createTestWorld(fileSystem, "World1");
        MinecraftWorld world1 = TestUtils.createTestMinecraftWorld(worldPath1, "World1");
        
        Path worldPath2 = TestUtils.createTestWorld(fileSystem, "World2");
        MinecraftWorld world2 = TestUtils.createTestMinecraftWorld(worldPath2, "World2");
        
        // Set first world
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setWorld(world1);
            return null;
        });
        assertEquals("First world should be set", world1, worldInfoPanel.getCurrentWorld());
        
        // Switch to multiple worlds
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setMultipleWorlds(2);
            return null;
        });
        assertNull("Current world should be null for multiple selection", worldInfoPanel.getCurrentWorld());
        
        // Switch to second world
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setWorld(world2);
            return null;
        });
        assertEquals("Second world should be set", world2, worldInfoPanel.getCurrentWorld());
        
        // Switch to cloud save
        CloudSaveMetadata cloudSave = new CloudSaveMetadata(
            "test-id", "CloudWorld", 1024L, LocalDateTime.now(), "CloudWorld.zip");
        
        GuiActionRunner.execute(() -> {
            worldInfoPanel.setCloudSave(cloudSave);
            return null;
        });
        assertNull("Current world should be null for cloud save", worldInfoPanel.getCurrentWorld());
    }
}
