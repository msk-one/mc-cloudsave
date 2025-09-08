package com.mccloudsave.cloud;

import com.mccloudsave.launcher.LauncherType;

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
    private final LauncherType launcherType;
    private final String modpackName;
    private final String modpackVersion;
    private final String minecraftVersion;
    private final String iconBase64;

    public CloudSaveMetadata(String fileId, String worldName, long fileSize, 
                           LocalDateTime uploadDate, String originalFileName,
                           LauncherType launcherType, String modpackName, 
                           String modpackVersion, String minecraftVersion, String iconBase64) {
        this.fileId = fileId;
        this.worldName = worldName;
        this.fileSize = fileSize;
        this.uploadDate = uploadDate;
        this.originalFileName = originalFileName;
        this.launcherType = launcherType;
        this.modpackName = modpackName;
        this.modpackVersion = modpackVersion;
        this.minecraftVersion = minecraftVersion;
        this.iconBase64 = iconBase64;
    }

    // Constructor for backward compatibility  
    public CloudSaveMetadata(String fileId, String worldName, long fileSize, 
                           LocalDateTime uploadDate, String originalFileName,
                           LauncherType launcherType, String modpackName, 
                           String modpackVersion, String minecraftVersion) {
        this(fileId, worldName, fileSize, uploadDate, originalFileName, 
             launcherType, modpackName, modpackVersion, minecraftVersion, null);
    }

    // Constructor for even older backward compatibility
    public CloudSaveMetadata(String fileId, String worldName, long fileSize, 
                           LocalDateTime uploadDate, String originalFileName) {
        this(fileId, worldName, fileSize, uploadDate, originalFileName, 
             null, null, null, null, null);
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

    public LauncherType getLauncherType() {
        return launcherType;
    }

    public String getModpackName() {
        return modpackName;
    }

    public String getModpackVersion() {
        return modpackVersion;
    }

    public String getMinecraftVersion() {
        return minecraftVersion;
    }

    public String getIconBase64() {
        return iconBase64;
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
        StringBuilder sb = new StringBuilder();
        sb.append(worldName).append(" (").append(getFormattedSize()).append(")");
        
        if (launcherType != null) {
            sb.append(" [").append(launcherType.getDisplayName());
            if (modpackName != null && !modpackName.isEmpty()) {
                sb.append(" - ").append(modpackName);
                if (modpackVersion != null && !modpackVersion.isEmpty()) {
                    sb.append(" ").append(modpackVersion);
                }
            }
            if (minecraftVersion != null && !minecraftVersion.isEmpty()) {
                sb.append(" MC:").append(minecraftVersion);
            }
            sb.append("]");
        }
        
        sb.append(" - Uploaded: ").append(uploadDate.toLocalDate().toString());
        
        return sb.toString();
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
