package com.mccloudsave.world;

import com.mccloudsave.TestUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.nio.file.FileSystem;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.*;

/**
 * Unit tests for WorldOperations
 */
public class WorldOperationsTest {
    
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
    public void testDuplicateWorld_Success() throws Exception {
        // Create test world
        Path worldPath = TestUtils.createTestWorld(fileSystem, "OriginalWorld");
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "OriginalWorld");
        
        boolean result = WorldOperations.duplicateWorld(world, "DuplicatedWorld");
        
        assertTrue("Duplication should succeed", result);
        
        // Verify duplicate exists
        Path duplicatePath = worldPath.getParent().resolve("DuplicatedWorld");
        assertTrue("Duplicate directory should exist", Files.exists(duplicatePath));
        assertTrue("Duplicate should have level.dat", Files.exists(duplicatePath.resolve("level.dat")));
        assertTrue("Duplicate should have icon", Files.exists(duplicatePath.resolve("icon.png")));
    }
    
    @Test
    public void testDuplicateWorld_TargetExists() throws Exception {
        // Create test world
        Path worldPath = TestUtils.createTestWorld(fileSystem, "OriginalWorld");
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "OriginalWorld");
        
        // Create target directory that already exists
        Path targetPath = worldPath.getParent().resolve("ExistingWorld");
        Files.createDirectories(targetPath);
        
        boolean result = WorldOperations.duplicateWorld(world, "ExistingWorld");
        
        assertFalse("Duplication should fail when target exists", result);
    }
    
    @Test
    public void testDuplicateWorld_InvalidSourceWorld() throws Exception {
        // Create world with non-existent path
        Path nonExistentPath = fileSystem.getPath("/nonexistent/world");
        MinecraftWorld invalidWorld = TestUtils.createTestMinecraftWorld(nonExistentPath, "InvalidWorld");
        
        boolean result = WorldOperations.duplicateWorld(invalidWorld, "DuplicatedWorld");
        
        assertFalse("Duplication should fail for invalid source world", result);
    }
    
    @Test
    public void testRemoveWorld_Success() throws Exception {
        // Create test world
        Path worldPath = TestUtils.createTestWorld(fileSystem, "WorldToRemove");
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "WorldToRemove");
        
        // Verify world exists
        assertTrue("World should exist before removal", Files.exists(worldPath));
        
        boolean result = WorldOperations.removeWorld(world);
        
        assertTrue("Removal should succeed", result);
        assertFalse("World should not exist after removal", Files.exists(worldPath));
    }
    
    @Test
    public void testRemoveWorld_NonExistentWorld() throws Exception {
        // Create world with non-existent path
        Path nonExistentPath = fileSystem.getPath("/nonexistent/world");
        MinecraftWorld nonExistentWorld = TestUtils.createTestMinecraftWorld(nonExistentPath, "NonExistentWorld");
        
        boolean result = WorldOperations.removeWorld(nonExistentWorld);
        
        assertTrue("Removal should succeed even for non-existent world", result);
    }
    
    @Test
    public void testGenerateUniqueWorldName_NoConflict() throws Exception {
        Path parentDir = fileSystem.getPath("/worlds");
        Files.createDirectories(parentDir);
        
        String uniqueName = WorldOperations.generateUniqueWorldName("NewWorld", parentDir);
        
        assertEquals("Should return original name when no conflict", "NewWorld", uniqueName);
    }
    
    @Test
    public void testGenerateUniqueWorldName_WithConflict() throws Exception {
        Path parentDir = fileSystem.getPath("/worlds");
        Files.createDirectories(parentDir);
        
        // Create existing world
        Files.createDirectories(parentDir.resolve("ExistingWorld"));
        
        String uniqueName = WorldOperations.generateUniqueWorldName("ExistingWorld", parentDir);
        
        assertEquals("Should append number for conflicting name", "ExistingWorld (1)", uniqueName);
    }
    
    @Test
    public void testGenerateUniqueWorldName_MultipleConflicts() throws Exception {
        Path parentDir = fileSystem.getPath("/worlds");
        Files.createDirectories(parentDir);
        
        // Create multiple existing worlds
        Files.createDirectories(parentDir.resolve("PopularWorld"));
        Files.createDirectories(parentDir.resolve("PopularWorld (1)"));
        Files.createDirectories(parentDir.resolve("PopularWorld (2)"));
        
        String uniqueName = WorldOperations.generateUniqueWorldName("PopularWorld", parentDir);
        
        assertEquals("Should find next available number", "PopularWorld (3)", uniqueName);
    }
    
    @Test
    public void testGenerateUniqueWorldName_SanitizedName() throws Exception {
        Path parentDir = fileSystem.getPath("/worlds");
        Files.createDirectories(parentDir);
        
        String uniqueName = WorldOperations.generateUniqueWorldName("Invalid<Name>", parentDir);
        
        assertEquals("Should sanitize invalid characters", "Invalid_Name_", uniqueName);
    }
    
    @Test
    public void testGetDirectorySize() throws Exception {
        // Create test world with some content
        Path worldPath = TestUtils.createTestWorld(fileSystem, "SizeTestWorld");
        
        // Add some content to files
        Files.write(worldPath.resolve("level.dat"), new byte[1024]); // 1KB
        Files.write(worldPath.resolve("icon.png"), new byte[2048]); // 2KB
        
        long size = WorldOperations.getDirectorySize(worldPath);
        
        assertTrue("Directory size should be greater than 0", size > 0);
        // Note: Exact size comparison might vary due to file system overhead
    }
    
    @Test
    public void testGetDirectorySize_NonExistentDirectory() {
        Path nonExistentPath = fileSystem.getPath("/nonexistent");
        
        long size = WorldOperations.getDirectorySize(nonExistentPath);
        
        assertEquals("Should return 0 for non-existent directory", 0, size);
    }
    
    @Test
    public void testDuplicateWorld_PreservesStructure() throws Exception {
        // Create complex world structure
        Path worldPath = TestUtils.createTestWorld(fileSystem, "ComplexWorld");
        
        // Add additional subdirectories and files
        Path regionDir = worldPath.resolve("region");
        Files.createDirectories(regionDir);
        Files.write(regionDir.resolve("r.0.0.mca"), new byte[1024]);
        
        Path dataDir = worldPath.resolve("data");
        Files.createDirectories(dataDir);
        Files.write(dataDir.resolve("villages.dat"), new byte[512]);
        
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "ComplexWorld");
        
        boolean result = WorldOperations.duplicateWorld(world, "ComplexWorldCopy");
        
        assertTrue("Duplication should succeed", result);
        
        Path duplicatePath = worldPath.getParent().resolve("ComplexWorldCopy");
        
        // Verify structure is preserved
        assertTrue("Should preserve region directory", Files.exists(duplicatePath.resolve("region")));
        assertTrue("Should preserve region file", Files.exists(duplicatePath.resolve("region/r.0.0.mca")));
        assertTrue("Should preserve data directory", Files.exists(duplicatePath.resolve("data")));
        assertTrue("Should preserve data file", Files.exists(duplicatePath.resolve("data/villages.dat")));
        assertTrue("Should preserve level.dat", Files.exists(duplicatePath.resolve("level.dat")));
        assertTrue("Should preserve icon", Files.exists(duplicatePath.resolve("icon.png")));
    }
    
    @Test
    public void testDuplicateWorld_CreatesWorldNameFile() throws Exception {
        // Create test world
        Path worldPath = TestUtils.createTestWorld(fileSystem, "NameTestWorld");
        MinecraftWorld world = TestUtils.createTestMinecraftWorld(worldPath, "NameTestWorld");
        
        boolean result = WorldOperations.duplicateWorld(world, "NewNameWorld");
        
        assertTrue("Duplication should succeed", result);
        
        Path duplicatePath = worldPath.getParent().resolve("NewNameWorld");
        Path nameFile = duplicatePath.resolve("world_name.txt");
        
        assertTrue("Should create world name file", Files.exists(nameFile));
        
        String nameContent = new String(Files.readAllBytes(nameFile));
        assertEquals("Name file should contain new world name", "NewNameWorld", nameContent);
    }
}
