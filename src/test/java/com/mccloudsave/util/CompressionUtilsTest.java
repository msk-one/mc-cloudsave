package com.mccloudsave.util;

import com.mccloudsave.TestUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.nio.file.FileSystem;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

/**
 * Unit tests for CompressionUtils
 */
public class CompressionUtilsTest {
    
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
    public void testCompressWorld_Success() throws Exception {
        // Create test world
        Path worldPath = TestUtils.createTestWorld(fileSystem, "TestWorld");
        
        // Add some content to make compression meaningful
        Files.write(worldPath.resolve("level.dat"), new byte[1024]);
        Files.write(worldPath.resolve("icon.png"), new byte[512]);
        
        Path outputZip = fileSystem.getPath("/output/world.zip");
        Files.createDirectories(outputZip.getParent());
        
        // Test compression
        CompressionUtils.compressWorld(worldPath, outputZip, null);
        
        assertTrue("ZIP file should be created", Files.exists(outputZip));
        assertTrue("ZIP file should have content", Files.size(outputZip) > 0);
    }
    
    @Test
    public void testCompressWorld_WithProgressCallback() throws Exception {
        // Create test world
        Path worldPath = TestUtils.createTestWorld(fileSystem, "ProgressTestWorld");
        
        Path outputZip = fileSystem.getPath("/output/progress_world.zip");
        Files.createDirectories(outputZip.getParent());
        
        AtomicInteger progressCallCount = new AtomicInteger(0);
        double[] lastProgress = {0.0};
        
        // Test compression with progress callback
        CompressionUtils.compressWorld(worldPath, outputZip, progress -> {
            progressCallCount.incrementAndGet();
            lastProgress[0] = progress;
            assertTrue("Progress should be between 0 and 1", progress >= 0.0 && progress <= 1.0);
        });
        
        assertTrue("ZIP file should be created", Files.exists(outputZip));
        assertTrue("Progress callback should be called", progressCallCount.get() > 0);
        assertEquals("Final progress should be 1.0", 1.0, lastProgress[0], 0.01);
    }
    
    @Test
    public void testDecompressWorld_Success() throws Exception {
        // First compress a world
        Path originalWorld = TestUtils.createTestWorld(fileSystem, "OriginalWorld");
        Files.write(originalWorld.resolve("level.dat"), "test level data".getBytes());
        Files.write(originalWorld.resolve("icon.png"), "test icon data".getBytes());
        
        Path zipPath = fileSystem.getPath("/temp/world.zip");
        Files.createDirectories(zipPath.getParent());
        CompressionUtils.compressWorld(originalWorld, zipPath, null);
        
        // Now decompress it
        Path extractedWorld = fileSystem.getPath("/extracted/RestoredWorld");
        CompressionUtils.decompressWorld(zipPath, extractedWorld, null);
        
        // Verify extraction
        assertTrue("Extracted world should exist", Files.exists(extractedWorld));
        assertTrue("Should have level.dat", Files.exists(extractedWorld.resolve("level.dat")));
        assertTrue("Should have icon.png", Files.exists(extractedWorld.resolve("icon.png")));
        
        // Verify content
        String levelContent = new String(Files.readAllBytes(extractedWorld.resolve("level.dat")));
        assertEquals("Level data should match", "test level data", levelContent);
        
        String iconContent = new String(Files.readAllBytes(extractedWorld.resolve("icon.png")));
        assertEquals("Icon data should match", "test icon data", iconContent);
    }
    
    @Test
    public void testDecompressWorld_WithProgressCallback() throws Exception {
        // Create and compress a world
        Path originalWorld = TestUtils.createTestWorld(fileSystem, "ProgressWorld");
        Path zipPath = fileSystem.getPath("/temp/progress_world.zip");
        Files.createDirectories(zipPath.getParent());
        CompressionUtils.compressWorld(originalWorld, zipPath, null);
        
        // Decompress with progress tracking
        Path extractedWorld = fileSystem.getPath("/extracted/ProgressWorld");
        
        AtomicInteger progressCallCount = new AtomicInteger(0);
        double[] lastProgress = {0.0};
        
        CompressionUtils.decompressWorld(zipPath, extractedWorld, progress -> {
            progressCallCount.incrementAndGet();
            lastProgress[0] = progress;
            assertTrue("Progress should be between 0 and 1", progress >= 0.0 && progress <= 1.0);
        });
        
        assertTrue("Extracted world should exist", Files.exists(extractedWorld));
        assertTrue("Progress callback should be called", progressCallCount.get() > 0);
        assertEquals("Final progress should be 1.0", 1.0, lastProgress[0], 0.01);
    }
    
    @Test
    public void testCreateTempCompressedWorld() throws Exception {
        // Create test world
        Path worldPath = TestUtils.createTestWorld(fileSystem, "TempTestWorld");
        Files.write(worldPath.resolve("level.dat"), "temp test data".getBytes());
        
        Path tempZip = CompressionUtils.createTempCompressedWorld(worldPath, "TempTestWorld");
        
        assertNotNull("Temp ZIP path should not be null", tempZip);
        assertTrue("Temp ZIP should exist", Files.exists(tempZip));
        assertTrue("Temp ZIP should have content", Files.size(tempZip) > 0);
        
        // Verify it's a proper ZIP by decompressing
        Path testExtraction = fileSystem.getPath("/test_extract/TempWorld");
        CompressionUtils.decompressWorld(tempZip, testExtraction, null);
        
        assertTrue("Should be able to extract temp ZIP", Files.exists(testExtraction.resolve("level.dat")));
    }
    
    @Test
    public void testIsValidWorldZip_ValidZip() throws Exception {
        // Create a valid world ZIP
        Path worldPath = TestUtils.createTestWorld(fileSystem, "ValidWorld");
        Path zipPath = fileSystem.getPath("/temp/valid_world.zip");
        Files.createDirectories(zipPath.getParent());
        CompressionUtils.compressWorld(worldPath, zipPath, null);
        
        boolean isValid = CompressionUtils.isValidWorldZip(zipPath);
        
        assertTrue("Should recognize valid world ZIP", isValid);
    }
    
    @Test
    public void testIsValidWorldZip_InvalidZip() throws Exception {
        // Create an invalid ZIP (no level.dat)
        Path invalidZipPath = fileSystem.getPath("/temp/invalid_world.zip");
        Files.createDirectories(invalidZipPath.getParent());
        
        // Create a simple file that's not a valid ZIP
        Files.write(invalidZipPath, "This is not a ZIP file".getBytes());
        
        boolean isValid = CompressionUtils.isValidWorldZip(invalidZipPath);
        
        assertFalse("Should not recognize invalid ZIP", isValid);
    }
    
    @Test
    public void testIsValidWorldZip_NonExistentFile() {
        Path nonExistentPath = fileSystem.getPath("/nonexistent/world.zip");
        
        boolean isValid = CompressionUtils.isValidWorldZip(nonExistentPath);
        
        assertFalse("Should return false for non-existent file", isValid);
    }
    
    @Test
    public void testCompressWorld_NonExistentSource() throws Exception {
        Path nonExistentWorld = fileSystem.getPath("/nonexistent/world");
        Path outputZip = fileSystem.getPath("/output/fail.zip");
        Files.createDirectories(outputZip.getParent());
        
        try {
            CompressionUtils.compressWorld(nonExistentWorld, outputZip, null);
            fail("Should throw exception for non-existent source");
        } catch (Exception e) {
            // Expected
            assertTrue("Should throw appropriate exception", e instanceof RuntimeException || e instanceof java.io.IOException);
        }
    }
    
    @Test
    public void testDecompressWorld_NonExistentZip() throws Exception {
        Path nonExistentZip = fileSystem.getPath("/nonexistent/world.zip");
        Path outputDir = fileSystem.getPath("/output/extracted");
        
        try {
            CompressionUtils.decompressWorld(nonExistentZip, outputDir, null);
            fail("Should throw exception for non-existent ZIP");
        } catch (Exception e) {
            // Expected
            assertTrue("Should throw appropriate exception", e instanceof java.io.IOException);
        }
    }
    
    @Test
    public void testCompressDecompress_PreservesDirectoryStructure() throws Exception {
        // Create complex world structure
        Path worldPath = TestUtils.createTestWorld(fileSystem, "ComplexWorld");
        
        // Add nested directories and files
        Path regionDir = worldPath.resolve("region");
        Files.createDirectories(regionDir);
        Files.write(regionDir.resolve("r.0.0.mca"), "region data".getBytes());
        
        Path dataDir = worldPath.resolve("data");
        Files.createDirectories(dataDir);
        Files.write(dataDir.resolve("villages.dat"), "village data".getBytes());
        
        Path nestedDir = dataDir.resolve("nested");
        Files.createDirectories(nestedDir);
        Files.write(nestedDir.resolve("deep_file.txt"), "deep content".getBytes());
        
        // Compress
        Path zipPath = fileSystem.getPath("/temp/complex_world.zip");
        Files.createDirectories(zipPath.getParent());
        CompressionUtils.compressWorld(worldPath, zipPath, null);
        
        // Decompress
        Path extractedPath = fileSystem.getPath("/extracted/ComplexWorld");
        CompressionUtils.decompressWorld(zipPath, extractedPath, null);
        
        // Verify structure preservation
        assertTrue("Should preserve region directory", Files.exists(extractedPath.resolve("region")));
        assertTrue("Should preserve region file", Files.exists(extractedPath.resolve("region/r.0.0.mca")));
        assertTrue("Should preserve data directory", Files.exists(extractedPath.resolve("data")));
        assertTrue("Should preserve villages file", Files.exists(extractedPath.resolve("data/villages.dat")));
        assertTrue("Should preserve nested directory", Files.exists(extractedPath.resolve("data/nested")));
        assertTrue("Should preserve deep file", Files.exists(extractedPath.resolve("data/nested/deep_file.txt")));
        
        // Verify content
        String deepContent = new String(Files.readAllBytes(extractedPath.resolve("data/nested/deep_file.txt")));
        assertEquals("Should preserve file content", "deep content", deepContent);
    }
    
    @Test
    public void testCreateTempCompressedWorld_SanitizesFileName() throws Exception {
        // Create world with problematic name
        Path worldPath = TestUtils.createTestWorld(fileSystem, "Test World");
        
        Path tempZip = CompressionUtils.createTempCompressedWorld(worldPath, "Test<>World|Name");
        
        assertNotNull("Temp ZIP path should not be null", tempZip);
        assertTrue("Temp ZIP should exist", Files.exists(tempZip));
        
        String fileName = tempZip.getFileName().toString();
        assertFalse("Should not contain problematic characters", fileName.contains("<"));
        assertFalse("Should not contain problematic characters", fileName.contains(">"));
        assertFalse("Should not contain problematic characters", fileName.contains("|"));
    }
}
