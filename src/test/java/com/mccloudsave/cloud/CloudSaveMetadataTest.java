package com.mccloudsave.cloud;

import com.mccloudsave.launcher.LauncherType;
import org.junit.Test;

import java.time.LocalDateTime;

import static org.junit.Assert.*;

/**
 * Unit tests for CloudSaveMetadata model
 */
public class CloudSaveMetadataTest {
    
    @Test
    public void testConstructor_FullParameters() {
        LocalDateTime uploadDate = LocalDateTime.now();
        
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-file-id",
            "TestWorld",
            1048576L, // 1MB
            uploadDate,
            "TestWorld_20240101_120000.zip",
            LauncherType.CURSEFORGE,
            "Test Modpack",
            "1.2.3",
            "1.20.1",
            "base64icondata"
        );
        
        assertEquals("File ID should match", "test-file-id", metadata.getFileId());
        assertEquals("World name should match", "TestWorld", metadata.getWorldName());
        assertEquals("File size should match", 1048576L, metadata.getFileSize());
        assertEquals("Upload date should match", uploadDate, metadata.getUploadDate());
        assertEquals("Original filename should match", "TestWorld_20240101_120000.zip", metadata.getOriginalFileName());
        assertEquals("Launcher type should match", LauncherType.CURSEFORGE, metadata.getLauncherType());
        assertEquals("Modpack name should match", "Test Modpack", metadata.getModpackName());
        assertEquals("Modpack version should match", "1.2.3", metadata.getModpackVersion());
        assertEquals("Minecraft version should match", "1.20.1", metadata.getMinecraftVersion());
        assertEquals("Icon should match", "base64icondata", metadata.getIconBase64());
    }
    
    @Test
    public void testConstructor_BackwardCompatibility() {
        LocalDateTime uploadDate = LocalDateTime.now();
        
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-file-id",
            "TestWorld",
            1048576L,
            uploadDate,
            "TestWorld.zip",
            LauncherType.VANILLA,
            "Test Modpack",
            "1.0.0",
            "1.19.4"
        );
        
        assertEquals("File ID should match", "test-file-id", metadata.getFileId());
        assertEquals("World name should match", "TestWorld", metadata.getWorldName());
        assertEquals("Launcher type should match", LauncherType.VANILLA, metadata.getLauncherType());
        assertNull("Icon should be null in backward compatibility constructor", metadata.getIconBase64());
    }
    
    @Test
    public void testConstructor_MinimalParameters() {
        LocalDateTime uploadDate = LocalDateTime.now();
        
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-file-id",
            "TestWorld",
            1048576L,
            uploadDate,
            "TestWorld.zip"
        );
        
        assertEquals("File ID should match", "test-file-id", metadata.getFileId());
        assertEquals("World name should match", "TestWorld", metadata.getWorldName());
        assertEquals("File size should match", 1048576L, metadata.getFileSize());
        assertEquals("Upload date should match", uploadDate, metadata.getUploadDate());
        assertEquals("Original filename should match", "TestWorld.zip", metadata.getOriginalFileName());
        assertNull("Launcher type should be null", metadata.getLauncherType());
        assertNull("Modpack name should be null", metadata.getModpackName());
        assertNull("Modpack version should be null", metadata.getModpackVersion());
        assertNull("Minecraft version should be null", metadata.getMinecraftVersion());
        assertNull("Icon should be null", metadata.getIconBase64());
    }
    
    @Test
    public void testGetFormattedSize_Bytes() {
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-id", "TestWorld", 512L, LocalDateTime.now(), "test.zip"
        );
        
        assertEquals("Should format bytes correctly", "512 B", metadata.getFormattedSize());
    }
    
    @Test
    public void testGetFormattedSize_Kilobytes() {
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-id", "TestWorld", 2048L, LocalDateTime.now(), "test.zip"
        );
        
        assertEquals("Should format kilobytes correctly", "2.0 KB", metadata.getFormattedSize());
    }
    
    @Test
    public void testGetFormattedSize_Megabytes() {
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-id", "TestWorld", 5 * 1024 * 1024L, LocalDateTime.now(), "test.zip"
        );
        
        assertEquals("Should format megabytes correctly", "5.0 MB", metadata.getFormattedSize());
    }
    
    @Test
    public void testGetFormattedSize_Gigabytes() {
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-id", "TestWorld", 3L * 1024 * 1024 * 1024, LocalDateTime.now(), "test.zip"
        );
        
        assertEquals("Should format gigabytes correctly", "3.0 GB", metadata.getFormattedSize());
    }
    
    @Test
    public void testToString_FullMetadata() {
        LocalDateTime uploadDate = LocalDateTime.of(2024, 1, 15, 14, 30);
        
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-id",
            "TestWorld",
            1048576L,
            uploadDate,
            "TestWorld.zip",
            LauncherType.CURSEFORGE,
            "Amazing Modpack",
            "2.1.0",
            "1.20.1",
            "icondata"
        );
        
        String toString = metadata.toString();
        
        assertTrue("Should contain world name", toString.contains("TestWorld"));
        assertTrue("Should contain formatted size", toString.contains("1.0 MB"));
        assertTrue("Should contain launcher type", toString.contains("CurseForge"));
        assertTrue("Should contain modpack name", toString.contains("Amazing Modpack"));
        assertTrue("Should contain modpack version", toString.contains("2.1.0"));
        assertTrue("Should contain minecraft version", toString.contains("MC:1.20.1"));
        assertTrue("Should contain upload date", toString.contains("2024-01-15"));
    }
    
    @Test
    public void testToString_MinimalMetadata() {
        LocalDateTime uploadDate = LocalDateTime.of(2024, 1, 15, 14, 30);
        
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-id",
            "SimpleWorld",
            2048L,
            uploadDate,
            "SimpleWorld.zip"
        );
        
        String toString = metadata.toString();
        
        assertTrue("Should contain world name", toString.contains("SimpleWorld"));
        assertTrue("Should contain formatted size", toString.contains("2.0 KB"));
        assertTrue("Should contain upload date", toString.contains("2024-01-15"));
        assertFalse("Should not contain launcher info brackets", toString.contains("["));
    }
    
    @Test
    public void testToString_VanillaWorld() {
        LocalDateTime uploadDate = LocalDateTime.of(2024, 1, 15, 14, 30);
        
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-id",
            "VanillaWorld",
            1024L,
            uploadDate,
            "VanillaWorld.zip",
            LauncherType.VANILLA,
            null,
            null,
            "1.20.1",
            null
        );
        
        String toString = metadata.toString();
        
        assertTrue("Should contain world name", toString.contains("VanillaWorld"));
        assertTrue("Should contain launcher type", toString.contains("Minecraft Launcher"));
        assertTrue("Should contain minecraft version", toString.contains("MC:1.20.1"));
        // Note: Vanilla worlds may still show launcher info
    }
    
    @Test
    public void testEquals_SameFileId() {
        LocalDateTime uploadDate = LocalDateTime.now();
        
        CloudSaveMetadata metadata1 = new CloudSaveMetadata(
            "same-id", "World1", 1024L, uploadDate, "world1.zip"
        );
        
        CloudSaveMetadata metadata2 = new CloudSaveMetadata(
            "same-id", "World2", 2048L, uploadDate.minusDays(1), "world2.zip"
        );
        
        assertEquals("Should be equal with same file ID", metadata1, metadata2);
        assertEquals("Hash codes should be equal", metadata1.hashCode(), metadata2.hashCode());
    }
    
    @Test
    public void testEquals_DifferentFileId() {
        LocalDateTime uploadDate = LocalDateTime.now();
        
        CloudSaveMetadata metadata1 = new CloudSaveMetadata(
            "id1", "World1", 1024L, uploadDate, "world1.zip"
        );
        
        CloudSaveMetadata metadata2 = new CloudSaveMetadata(
            "id2", "World1", 1024L, uploadDate, "world1.zip"
        );
        
        assertNotEquals("Should not be equal with different file IDs", metadata1, metadata2);
    }
    
    @Test
    public void testEquals_Null() {
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-id", "TestWorld", 1024L, LocalDateTime.now(), "test.zip"
        );
        
        assertNotEquals("Should not equal null", metadata, null);
    }
    
    @Test
    public void testEquals_DifferentClass() {
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-id", "TestWorld", 1024L, LocalDateTime.now(), "test.zip"
        );
        
        assertNotEquals("Should not equal string", metadata, "not metadata");
    }
    
    @Test
    public void testEquals_SameInstance() {
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-id", "TestWorld", 1024L, LocalDateTime.now(), "test.zip"
        );
        
        assertEquals("Should equal itself", metadata, metadata);
    }
    
    @Test
    public void testToString_EmptyModpackInfo() {
        LocalDateTime uploadDate = LocalDateTime.of(2024, 1, 15, 14, 30);
        
        CloudSaveMetadata metadata = new CloudSaveMetadata(
            "test-id",
            "TestWorld",
            1024L,
            uploadDate,
            "TestWorld.zip",
            LauncherType.PRISM,
            "",
            "",
            "",
            null
        );
        
        String toString = metadata.toString();
        
        assertTrue("Should contain world name", toString.contains("TestWorld"));
        assertTrue("Should contain launcher type", toString.contains("Prism Launcher"));
        // Note: Empty strings in metadata may still appear in toString
    }
}
