package com.mccloudsave.util;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveInputStream;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Utility class for compressing and decompressing Minecraft worlds
 */
public class CompressionUtils {
    private static final Logger logger = LoggerFactory.getLogger(CompressionUtils.class);
    private static final int BUFFER_SIZE = 8192;

    /**
     * Compresses a world directory into a ZIP file
     * @param worldPath Path to the world directory
     * @param outputZipPath Path where the ZIP file should be created
     * @param progressCallback Optional callback to report progress (0.0 to 1.0)
     * @throws IOException if compression fails
     */
    public static void compressWorld(Path worldPath, Path outputZipPath, Consumer<Double> progressCallback) throws IOException {
        logger.info("Compressing world {} to {}", worldPath, outputZipPath);
        
        // Ensure output directory exists
        Files.createDirectories(outputZipPath.getParent());
        
        // Count total files for progress tracking
        long totalFiles = 0;
        try (Stream<Path> files = Files.walk(worldPath)) {
            totalFiles = files.filter(Files::isRegularFile).count();
        }
        
        try (FileOutputStream fos = new FileOutputStream(outputZipPath.toFile());
             ZipArchiveOutputStream zos = new ZipArchiveOutputStream(fos)) {
            
            final long finalTotalFiles = totalFiles;
            final long[] processedFiles = {0};
            
            // Add all files to the ZIP
            Files.walk(worldPath)
                .filter(Files::isRegularFile)
                .forEach(filePath -> {
                    try {
                        String relativePath = worldPath.relativize(filePath).toString().replace('\\', '/');
                        ZipArchiveEntry entry = new ZipArchiveEntry(relativePath);
                        entry.setSize(Files.size(filePath));
                        zos.putArchiveEntry(entry);
                        
                        try (FileInputStream fis = new FileInputStream(filePath.toFile())) {
                            copyStream(fis, zos);
                        }
                        
                        zos.closeArchiveEntry();
                        
                        // Update progress
                        processedFiles[0]++;
                        if (progressCallback != null && finalTotalFiles > 0) {
                            double progress = (double) processedFiles[0] / finalTotalFiles;
                            progressCallback.accept(progress);
                        }
                        
                    } catch (IOException e) {
                        logger.error("Failed to add file to ZIP: {}", filePath, e);
                        throw new RuntimeException(e);
                    }
                });
        }
        
        logger.info("Successfully compressed world to {} (size: {})", outputZipPath, Files.size(outputZipPath));
    }

    /**
     * Decompresses a ZIP file to a world directory
     * @param zipPath Path to the ZIP file
     * @param outputWorldPath Path where the world should be extracted
     * @param progressCallback Optional callback to report progress (0.0 to 1.0)
     * @throws IOException if decompression fails
     */
    public static void decompressWorld(Path zipPath, Path outputWorldPath, Consumer<Double> progressCallback) throws IOException {
        logger.info("Decompressing world from {} to {}", zipPath, outputWorldPath);
        
        // Ensure output directory exists
        Files.createDirectories(outputWorldPath);
        
        // First pass: count entries for progress tracking
        long totalEntries = 0;
        try (FileInputStream fis = new FileInputStream(zipPath.toFile());
             ZipArchiveInputStream zis = new ZipArchiveInputStream(fis)) {
            
            while (zis.getNextZipEntry() != null) {
                totalEntries++;
            }
        }
        
        // Second pass: extract files
        try (FileInputStream fis = new FileInputStream(zipPath.toFile());
             ZipArchiveInputStream zis = new ZipArchiveInputStream(fis)) {
            
            final long finalTotalEntries = totalEntries;
            long processedEntries = 0;
            
            ZipArchiveEntry entry;
            while ((entry = zis.getNextZipEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                
                Path filePath = outputWorldPath.resolve(entry.getName());
                Files.createDirectories(filePath.getParent());
                
                try (FileOutputStream fos = new FileOutputStream(filePath.toFile())) {
                    copyStream(zis, fos);
                }
                
                // Preserve file timestamps
                if (entry.getLastModifiedDate() != null) {
                    Files.setLastModifiedTime(filePath, 
                        java.nio.file.attribute.FileTime.from(entry.getLastModifiedDate().toInstant()));
                }
                
                // Update progress
                processedEntries++;
                if (progressCallback != null && finalTotalEntries > 0) {
                    double progress = (double) processedEntries / finalTotalEntries;
                    progressCallback.accept(progress);
                }
            }
        }
        
        logger.info("Successfully decompressed world to {}", outputWorldPath);
    }

    /**
     * Creates a temporary compressed world file
     * @param worldPath Path to the world directory
     * @param worldName Name of the world (used for temp file naming)
     * @return Path to the temporary ZIP file
     * @throws IOException if compression fails
     */
    public static Path createTempCompressedWorld(Path worldPath, String worldName) throws IOException {
        Path tempDir = Paths.get(System.getProperty("java.io.tmpdir"), "mc-cloudsave");
        Files.createDirectories(tempDir);
        
        String sanitizedName = worldName.replaceAll("[^a-zA-Z0-9.-]", "_");
        Path tempZipPath = tempDir.resolve(sanitizedName + "_" + System.currentTimeMillis() + ".zip");
        
        compressWorld(worldPath, tempZipPath, null);
        
        // Schedule for deletion on exit
        tempZipPath.toFile().deleteOnExit();
        
        return tempZipPath;
    }

    /**
     * Copies data from input stream to output stream
     */
    private static void copyStream(InputStream input, OutputStream output) throws IOException {
        byte[] buffer = new byte[BUFFER_SIZE];
        int bytesRead;
        while ((bytesRead = input.read(buffer)) != -1) {
            output.write(buffer, 0, bytesRead);
        }
    }

    /**
     * Validates that a ZIP file contains a valid Minecraft world
     * @param zipPath Path to the ZIP file to validate
     * @return true if the ZIP contains a valid world, false otherwise
     */
    public static boolean isValidWorldZip(Path zipPath) {
        try (FileInputStream fis = new FileInputStream(zipPath.toFile());
             ZipArchiveInputStream zis = new ZipArchiveInputStream(fis)) {
            
            boolean hasLevelDat = false;
            ZipArchiveEntry entry;
            
            while ((entry = zis.getNextZipEntry()) != null) {
                String entryName = entry.getName().toLowerCase();
                if (entryName.equals("level.dat") || entryName.endsWith("/level.dat")) {
                    hasLevelDat = true;
                    break;
                }
            }
            
            return hasLevelDat;
            
        } catch (IOException e) {
            logger.error("Error validating world ZIP: {}", zipPath, e);
            return false;
        }
    }
}
