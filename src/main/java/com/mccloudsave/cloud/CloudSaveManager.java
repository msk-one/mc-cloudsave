package com.mccloudsave.cloud;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.api.client.http.FileContent;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.FileList;
import com.mccloudsave.auth.GoogleDriveAuth;
import com.mccloudsave.launcher.LauncherType;
import com.mccloudsave.util.CompressionUtils;
import com.mccloudsave.world.MinecraftWorld;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Manages uploading and downloading Minecraft worlds to/from Google Drive
 */
public class CloudSaveManager {
    private static final Logger logger = LoggerFactory.getLogger(CloudSaveManager.class);
    private static final String MINECRAFT_CLOUD_SAVE_FOLDER = "MCS_worlds";
    private static final String METADATA_FILE_NAME = "world_metadata.json";
    private final GoogleDriveAuth googleAuth;
    private final ObjectMapper objectMapper;
    private String cloudSaveFolderId;

    public CloudSaveManager(GoogleDriveAuth googleAuth) {
        this.googleAuth = googleAuth;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Uploads a Minecraft world to Google Drive
     * @param world The world to upload
     * @param progressCallback Optional progress callback (0.0 to 1.0)
     * @return true if upload was successful, false otherwise
     */
    public boolean uploadWorld(MinecraftWorld world, Consumer<Double> progressCallback) {
        if (!googleAuth.isAuthenticated()) {
            logger.error("Cannot upload world: not authenticated with Google Drive");
            return false;
        }

        try {
            logger.info("Starting upload of world: {}", world.getWorldName());
            
            // Ensure cloud save folder exists
            ensureCloudSaveFolderExists();
            
            // Create progress wrapper that reserves compression and upload phases
            Consumer<Double> wrappedProgress = progressCallback != null ? 
                progress -> progressCallback.accept(progress * 0.8) : null; // 80% for compression
            
            // Compress the world to a temporary file
            Path tempZipPath = CompressionUtils.createTempCompressedWorld(
                world.getWorldPath(), world.getWorldName());
            
            if (progressCallback != null) {
                progressCallback.accept(0.8); // Compression done
            }
            
            // Create metadata
            ObjectNode metadata = createWorldMetadata(world, tempZipPath);
            
            // Upload the compressed world
            String worldFileName = sanitizeFileName(world.getWorldName()) + "_" + 
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".zip";
            
            boolean uploadSuccess = uploadFileToFolder(tempZipPath, worldFileName, cloudSaveFolderId);
            
            if (uploadSuccess) {
                // Upload metadata
                String metadataFileName = sanitizeFileName(world.getWorldName()) + "_metadata.json";
                uploadMetadataToFolder(metadata, metadataFileName, cloudSaveFolderId);
                
                if (progressCallback != null) {
                    progressCallback.accept(1.0); // Upload complete
                }
                
                logger.info("Successfully uploaded world: {}", world.getWorldName());
                return true;
            } else {
                logger.error("Failed to upload world: {}", world.getWorldName());
                return false;
            }
            
        } catch (Exception e) {
            logger.error("Error uploading world: {}", world.getWorldName(), e);
            return false;
        }
    }

    /**
     * Lists all cloud saves available in Google Drive
     * @return List of cloud save metadata
     */
    public List<CloudSaveMetadata> listCloudSaves() {
        List<CloudSaveMetadata> cloudSaves = new ArrayList<>();
        
        if (!googleAuth.isAuthenticated()) {
            logger.error("Cannot list cloud saves: not authenticated with Google Drive");
            return cloudSaves;
        }

        try {
            Drive driveService = googleAuth.getDriveService();
            
            // Ensure cloud save folder exists
            ensureCloudSaveFolderExists();
            
            // List all ZIP files in the cloud save folder
            FileList result = driveService.files().list()
                .setQ("parents in '" + cloudSaveFolderId + "' and name contains '.zip' and trashed=false")
                .setFields("files(id,name,size,modifiedTime,description)")
                .execute();
            
            for (File file : result.getFiles()) {
                try {
                    CloudSaveMetadata metadata = createCloudSaveMetadata(file);
                    if (metadata != null) {
                        cloudSaves.add(metadata);
                    }
                } catch (Exception e) {
                    logger.warn("Error processing cloud save file: {}", file.getName(), e);
                }
            }
            
            logger.info("Found {} cloud saves", cloudSaves.size());
            
        } catch (Exception e) {
            logger.error("Error listing cloud saves", e);
        }
        
        return cloudSaves;
    }

    /**
     * Downloads a cloud save to a specified location
     * @param cloudSave The cloud save to download
     * @param targetPath The path where the world should be restored
     * @param progressCallback Optional progress callback (0.0 to 1.0)
     * @return true if download was successful, false otherwise
     */
    public boolean downloadWorld(CloudSaveMetadata cloudSave, Path targetPath, Consumer<Double> progressCallback) {
        if (!googleAuth.isAuthenticated()) {
            logger.error("Cannot download world: not authenticated with Google Drive");
            return false;
        }

        try {
            logger.info("Starting download of world: {} to {}", cloudSave.getWorldName(), targetPath);
            
            Drive driveService = googleAuth.getDriveService();
            
            // Download the ZIP file to a temporary location
            Path tempDir = Paths.get(System.getProperty("java.io.tmpdir"), "mc-cloudsave-download");
            Files.createDirectories(tempDir);
            Path tempZipPath = tempDir.resolve(cloudSave.getWorldName() + "_download.zip");
            
            // Download progress (50% of total)
            try (java.io.OutputStream outputStream = Files.newOutputStream(tempZipPath)) {
                driveService.files().get(cloudSave.getFileId())
                    .executeMediaAndDownloadTo(outputStream);
            }
            
            if (progressCallback != null) {
                progressCallback.accept(0.5); // Download complete
            }
            
            // Extract the world (remaining 50%)
            Consumer<Double> extractProgress = progressCallback != null ? 
                progress -> progressCallback.accept(0.5 + progress * 0.5) : null;
            
            CompressionUtils.decompressWorld(tempZipPath, targetPath, extractProgress);
            
            // Clean up temp file
            Files.deleteIfExists(tempZipPath);
            
            logger.info("Successfully downloaded world: {}", cloudSave.getWorldName());
            return true;
            
        } catch (Exception e) {
            logger.error("Error downloading world: {}", cloudSave.getWorldName(), e);
            return false;
        }
    }

    /**
     * Deletes a cloud save from Google Drive
     * @param cloudSave The cloud save to delete
     * @return true if deletion was successful, false otherwise
     */
    public boolean deleteCloudSave(CloudSaveMetadata cloudSave) {
        if (!googleAuth.isAuthenticated()) {
            logger.error("Cannot delete cloud save: not authenticated with Google Drive");
            return false;
        }

        try {
            Drive driveService = googleAuth.getDriveService();
            driveService.files().delete(cloudSave.getFileId()).execute();
            
            logger.info("Successfully deleted cloud save: {}", cloudSave.getWorldName());
            return true;
            
        } catch (Exception e) {
            logger.error("Error deleting cloud save: {}", cloudSave.getWorldName(), e);
            return false;
        }
    }

    /**
     * Ensures that the MinecraftCloudSave folder exists in Google Drive
     */
    private void ensureCloudSaveFolderExists() throws IOException {
        if (cloudSaveFolderId != null) {
            return; // Already found/created
        }

        Drive driveService = googleAuth.getDriveService();
        
        // Check if folder already exists
        FileList result = driveService.files().list()
            .setQ("name='" + MINECRAFT_CLOUD_SAVE_FOLDER + "' and mimeType='application/vnd.google-apps.folder' and trashed=false")
            .setFields("files(id,name)")
            .execute();
        
        if (!result.getFiles().isEmpty()) {
            cloudSaveFolderId = result.getFiles().get(0).getId();
            logger.info("Found existing cloud save folder with ID: {}", cloudSaveFolderId);
        } else {
            // Create the folder
            File folderMetadata = new File();
            folderMetadata.setName(MINECRAFT_CLOUD_SAVE_FOLDER);
            folderMetadata.setMimeType("application/vnd.google-apps.folder");
            
            File folder = driveService.files().create(folderMetadata)
                .setFields("id")
                .execute();
            
            cloudSaveFolderId = folder.getId();
            logger.info("Created cloud save folder with ID: {}", cloudSaveFolderId);
        }
    }

    /**
     * Uploads a file to the specified folder in Google Drive
     */
    private boolean uploadFileToFolder(Path filePath, String fileName, String folderId) throws IOException {
        Drive driveService = googleAuth.getDriveService();
        
        File fileMetadata = new File();
        fileMetadata.setName(fileName);
        fileMetadata.setParents(Collections.singletonList(folderId));
        
        FileContent mediaContent = new FileContent("application/zip", filePath.toFile());
        
        File file = driveService.files().create(fileMetadata, mediaContent)
            .setFields("id")
            .execute();
        
        return file.getId() != null;
    }

    /**
     * Uploads metadata as a JSON file to Google Drive
     */
    private boolean uploadMetadataToFolder(ObjectNode metadata, String fileName, String folderId) throws IOException {
        Drive driveService = googleAuth.getDriveService();
        
        File fileMetadata = new File();
        fileMetadata.setName(fileName);
        fileMetadata.setParents(Collections.singletonList(folderId));
        
        byte[] metadataBytes = objectMapper.writeValueAsBytes(metadata);
        
        com.google.api.client.http.InputStreamContent mediaContent = 
            new com.google.api.client.http.InputStreamContent("application/json", 
                new ByteArrayInputStream(metadataBytes));
        mediaContent.setLength(metadataBytes.length);
        
        File file = driveService.files().create(fileMetadata, mediaContent)
            .setFields("id")
            .execute();
        
        return file.getId() != null;
    }

    /**
     * Creates metadata for a world
     */
    private ObjectNode createWorldMetadata(MinecraftWorld world, Path zipPath) throws IOException {
        ObjectNode metadata = objectMapper.createObjectNode();
        metadata.put("worldName", world.getWorldName());
        metadata.put("gameMode", world.getGameMode());
        metadata.put("minecraftVersion", world.getMinecraftVersion());
        metadata.put("originalSize", world.getWorldSize());
        metadata.put("compressedSize", Files.size(zipPath));
        metadata.put("uploadDate", LocalDateTime.now().toString());
        metadata.put("lastPlayed", world.getLastPlayed().toString());
        
        // Add modpack/installation information
        if (world.getSourceInstallation() != null) {
            metadata.put("launcherType", world.getSourceInstallation().getLauncherType().name());
            metadata.put("modpackName", world.getSourceInstallation().getModpackName());
            metadata.put("modpackVersion", world.getSourceInstallation().getModpackVersion());
            metadata.put("isVanilla", world.getSourceInstallation().isVanilla());
            metadata.put("installationId", world.getSourceInstallation().getId());
        }
        
        // Add world icon if available
        String iconBase64 = world.getIconAsBase64();
        if (iconBase64 != null) {
            metadata.put("iconBase64", iconBase64);
        }
        
        return metadata;
    }

    /**
     * Creates cloud save metadata from a Google Drive file
     */
    private CloudSaveMetadata createCloudSaveMetadata(File file) {
        try {
            String worldName = extractWorldNameFromFileName(file.getName());
            
            // Try to find and read associated metadata file
            LauncherType launcherType = null;
            String modpackName = null;
            String modpackVersion = null;
            String minecraftVersion = null;
            String iconBase64 = null;
            
            try {
                String metadataFileName = worldName + "_metadata.json";
                JsonNode metadata = findAndReadMetadataFile(metadataFileName);
                
                if (metadata != null) {
                    if (metadata.has("launcherType")) {
                        String launcherTypeStr = metadata.get("launcherType").asText();
                        try {
                            launcherType = LauncherType.valueOf(launcherTypeStr);
                        } catch (IllegalArgumentException e) {
                            logger.debug("Unknown launcher type: {}", launcherTypeStr);
                        }
                    }
                    
                    modpackName = metadata.has("modpackName") && !metadata.get("modpackName").isNull() 
                        ? metadata.get("modpackName").asText() : null;
                    modpackVersion = metadata.has("modpackVersion") && !metadata.get("modpackVersion").isNull()
                        ? metadata.get("modpackVersion").asText() : null;
                    minecraftVersion = metadata.has("minecraftVersion") && !metadata.get("minecraftVersion").isNull()
                        ? metadata.get("minecraftVersion").asText() : null;
                    iconBase64 = metadata.has("iconBase64") && !metadata.get("iconBase64").isNull()
                        ? metadata.get("iconBase64").asText() : null;
                }
            } catch (Exception e) {
                logger.debug("Could not read metadata for world {}: {}", worldName, e.getMessage());
            }
            
            return new CloudSaveMetadata(
                file.getId(),
                worldName,
                file.getSize(),
                LocalDateTime.parse(file.getModifiedTime().toStringRfc3339().substring(0, 19)),
                file.getName(),
                launcherType,
                modpackName,
                modpackVersion,
                minecraftVersion,
                iconBase64
            );
        } catch (Exception e) {
            logger.error("Error creating cloud save metadata for file: {}", file.getName(), e);
            return null;
        }
    }

    /**
     * Finds and reads a metadata file from Google Drive
     */
    private JsonNode findAndReadMetadataFile(String metadataFileName) throws IOException {
        if (!googleAuth.isAuthenticated()) {
            return null;
        }
        
        ensureCloudSaveFolderExists();
        
        try {
            Drive drive = googleAuth.getDriveService();
            
            String query = String.format("name='%s' and parents in '%s' and trashed=false", 
                                        metadataFileName, cloudSaveFolderId);
            FileList result = drive.files().list()
                .setQ(query)
                .setSpaces("drive")
                .execute();
                
            List<File> files = result.getFiles();
            if (files.isEmpty()) {
                return null;
            }
            
            // Download and parse the metadata file
            File metadataFile = files.get(0);
            java.io.InputStream inputStream = drive.files().get(metadataFile.getId()).executeMediaAsInputStream();
            
            // Read all bytes using Java 8 compatible method
            java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
            int nRead;
            byte[] data = new byte[1024];
            while ((nRead = inputStream.read(data, 0, data.length)) != -1) {
                buffer.write(data, 0, nRead);
            }
            buffer.flush();
            
            ByteArrayInputStream metadataStream = new ByteArrayInputStream(buffer.toByteArray());
            return objectMapper.readTree(metadataStream);
            
        } catch (Exception e) {
            logger.debug("Error reading metadata file {}: {}", metadataFileName, e.getMessage());
            return null;
        }
    }

    /**
     * Extracts world name from uploaded file name
     */
    private String extractWorldNameFromFileName(String fileName) {
        // Remove .zip extension and timestamp suffix
        String nameWithoutExt = fileName.replaceAll("\\.zip$", "");
        return nameWithoutExt.replaceAll("_\\d{8}_\\d{6}$", "");
    }

    /**
     * Sanitizes a file name for Google Drive
     */
    private String sanitizeFileName(String fileName) {
        return fileName.replaceAll("[^a-zA-Z0-9.-]", "_");
    }
}
