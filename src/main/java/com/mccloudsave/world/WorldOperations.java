package com.mccloudsave.world;

import org.apache.commons.io.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;

/**
 * Utility class for performing operations on Minecraft worlds
 */
public class WorldOperations {
    private static final Logger logger = LoggerFactory.getLogger(WorldOperations.class);

    /**
     * Duplicates a world directory to a new location with a new name
     * @param sourceWorld The world to duplicate
     * @param newWorldName The name for the duplicated world
     * @return true if duplication was successful, false otherwise
     */
    public static boolean duplicateWorld(MinecraftWorld sourceWorld, String newWorldName) {
        try {
            Path sourceDir = sourceWorld.getWorldPath();
            Path parentDir = sourceDir.getParent();
            Path targetDir = parentDir.resolve(sanitizeWorldName(newWorldName));
            
            // Check if target already exists
            if (Files.exists(targetDir)) {
                logger.error("Target world directory already exists: {}", targetDir);
                return false;
            }
            
            logger.info("Duplicating world from {} to {}", sourceDir, targetDir);
            
            // Copy the entire world directory
            copyDirectory(sourceDir, targetDir);
            
            // Update the level.dat file to change the world name
            updateWorldName(targetDir, newWorldName);
            
            logger.info("Successfully duplicated world: {} -> {}", sourceWorld.getWorldName(), newWorldName);
            return true;
            
        } catch (Exception e) {
            logger.error("Failed to duplicate world: {}", sourceWorld.getWorldName(), e);
            return false;
        }
    }

    /**
     * Removes a world directory permanently
     * @param world The world to remove
     * @return true if removal was successful, false otherwise
     */
    public static boolean removeWorld(MinecraftWorld world) {
        try {
            Path worldDir = world.getWorldPath();
            
            if (!Files.exists(worldDir)) {
                logger.warn("World directory does not exist: {}", worldDir);
                return true; // Consider this success since the goal is achieved
            }
            
            logger.info("Removing world directory: {}", worldDir);
            
            // Use Apache Commons IO for robust directory deletion
            FileUtils.deleteDirectory(worldDir.toFile());
            
            logger.info("Successfully removed world: {}", world.getWorldName());
            return true;
            
        } catch (Exception e) {
            logger.error("Failed to remove world: {}", world.getWorldName(), e);
            return false;
        }
    }

    /**
     * Generates a unique world name by appending a number if necessary
     * @param baseName The base name for the world
     * @param parentDir The parent directory where worlds are stored
     * @return A unique world name
     */
    public static String generateUniqueWorldName(String baseName, Path parentDir) {
        String sanitizedBase = sanitizeWorldName(baseName);
        String uniqueName = sanitizedBase;
        int counter = 1;
        
        while (Files.exists(parentDir.resolve(uniqueName))) {
            uniqueName = sanitizedBase + " (" + counter + ")";
            counter++;
        }
        
        return uniqueName;
    }

    /**
     * Sanitizes a world name to be safe for file system use
     */
    private static String sanitizeWorldName(String name) {
        // Remove or replace characters that are problematic for file names
        return name.replaceAll("[<>:\"/\\\\|?*]", "_")
                   .replaceAll("\\s+", " ")
                   .trim();
    }

    /**
     * Recursively copies a directory
     */
    private static void copyDirectory(Path source, Path target) throws IOException {
        Files.createDirectories(target);
        
        try (Stream<Path> files = Files.walk(source)) {
            files.forEach(sourcePath -> {
                try {
                    Path targetPath = target.resolve(source.relativize(sourcePath));
                    if (Files.isDirectory(sourcePath)) {
                        Files.createDirectories(targetPath);
                    } else {
                        Files.copy(sourcePath, targetPath, StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (IOException e) {
                    throw new RuntimeException("Failed to copy: " + sourcePath, e);
                }
            });
        }
    }

    /**
     * Updates the world name in level.dat (simplified approach)
     * Note: This is a basic implementation. A full implementation would need NBT parsing.
     */
    private static void updateWorldName(Path worldDir, String newName) {
        try {
            // For now, we'll create a simple text file to indicate the intended name
            // In a full implementation, you would parse and modify the NBT data in level.dat
            Path nameFile = worldDir.resolve("world_name.txt");
            Files.write(nameFile, newName.getBytes());
            
            logger.debug("Created world name indicator file: {}", nameFile);
        } catch (IOException e) {
            logger.warn("Could not create world name file", e);
            // This is not critical for world duplication, so we don't fail the operation
        }
    }

    /**
     * Calculates the size of a directory
     */
    public static long getDirectorySize(Path directory) {
        try {
            return FileUtils.sizeOfDirectory(directory.toFile());
        } catch (Exception e) {
            logger.warn("Could not calculate directory size: {}", directory, e);
            return 0;
        }
    }
}
