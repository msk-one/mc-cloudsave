package com.mccloudsave.cloud;

import java.time.LocalDateTime;

/**
 * Represents metadata for a cloud-saved Minecraft world
 */
public class CloudSaveMetadata {
    private final String fileId;
    private final String worldName;
    private final long fileSize;
    private final LocalDateTime uploadDate;
    private final String originalFileName;

    public CloudSaveMetadata(String fileId, String worldName, long fileSize, 
                           LocalDateTime uploadDate, String originalFileName) {
        this.fileId = fileId;
        this.worldName = worldName;
        this.fileSize = fileSize;
        this.uploadDate = uploadDate;
        this.originalFileName = originalFileName;
    }

    public String getFileId() {
        return fileId;
    }

    public String getWorldName() {
        return worldName;
    }

    public long getFileSize() {
        return fileSize;
    }

    public LocalDateTime getUploadDate() {
        return uploadDate;
    }

    public String getOriginalFileName() {
        return originalFileName;
    }

    public String getFormattedSize() {
        if (fileSize < 1024) {
            return fileSize + " B";
        } else if (fileSize < 1024 * 1024) {
            return String.format("%.1f KB", fileSize / 1024.0);
        } else if (fileSize < 1024 * 1024 * 1024) {
            return String.format("%.1f MB", fileSize / (1024.0 * 1024.0));
        } else {
            return String.format("%.1f GB", fileSize / (1024.0 * 1024.0 * 1024.0));
        }
    }

    @Override
    public String toString() {
        return String.format("%s (%s) - Uploaded: %s", 
            worldName, getFormattedSize(), uploadDate.toLocalDate().toString());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        CloudSaveMetadata that = (CloudSaveMetadata) obj;
        return fileId.equals(that.fileId);
    }

    @Override
    public int hashCode() {
        return fileId.hashCode();
    }
}
