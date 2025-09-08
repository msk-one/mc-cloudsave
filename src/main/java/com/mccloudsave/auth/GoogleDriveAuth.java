package com.mccloudsave.auth;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.DriveScopes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;

/**
 * Handles Google Drive API authentication and authorization
 */
public class GoogleDriveAuth {
    private static final Logger logger = LoggerFactory.getLogger(GoogleDriveAuth.class);
    private static final String APPLICATION_NAME = "Minecraft Cloud Save";
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();
    private static final String TOKENS_DIRECTORY_PATH = getTokensDirectoryPath();
    private static final List<String> SCOPES = Collections.singletonList(DriveScopes.DRIVE_FILE);
    private static final String CREDENTIALS_FILE_PATH = "/credentials.json";

    private Drive driveService;
    private boolean isAuthenticated = false;

    /**
     * Determines the appropriate directory for storing OAuth tokens
     * @return The path to the tokens directory
     */
    private static String getTokensDirectoryPath() {
        String osName = System.getProperty("os.name").toLowerCase();
        
        if (osName.contains("mac")) {
            // On macOS, use ~/Library/Application Support/Minecraft Cloud Save/tokens
            String homeDir = System.getProperty("user.home");
            return homeDir + "/Library/Application Support/Minecraft Cloud Save/tokens";
        } else if (osName.contains("win")) {
            // On Windows, use %APPDATA%/Minecraft Cloud Save/tokens
            String appData = System.getProperty("user.home") + "/AppData/Roaming";
            return appData + "/Minecraft Cloud Save/tokens";
        } else {
            // On Linux/Unix, use ~/.local/share/Minecraft Cloud Save/tokens
            String homeDir = System.getProperty("user.home");
            return homeDir + "/.local/share/Minecraft Cloud Save/tokens";
        }
    }

    /**
     * Ensures the tokens directory exists
     */
    private static void ensureTokensDirectoryExists() {
        try {
            java.io.File tokensDir = new java.io.File(TOKENS_DIRECTORY_PATH);
            if (!tokensDir.exists()) {
                boolean created = tokensDir.mkdirs();
                if (created) {
                    logger.info("Created tokens directory: {}", TOKENS_DIRECTORY_PATH);
                } else {
                    logger.warn("Failed to create tokens directory: {}", TOKENS_DIRECTORY_PATH);
                }
            }
        } catch (Exception e) {
            logger.error("Error creating tokens directory: {}", e.getMessage());
        }
    }

    /**
     * Creates an authorized Credential object.
     * @param HTTP_TRANSPORT The network HTTP Transport.
     * @return An authorized Credential object.
     * @throws IOException If the credentials.json file cannot be found.
     */
    private Credential getCredentials(final NetHttpTransport HTTP_TRANSPORT) throws IOException {
        // Ensure tokens directory exists
        ensureTokensDirectoryExists();
        
        // Load client secrets
        InputStream in = GoogleDriveAuth.class.getResourceAsStream(CREDENTIALS_FILE_PATH);
        if (in == null) {
            throw new FileNotFoundException("Resource not found: " + CREDENTIALS_FILE_PATH);
        }
        GoogleClientSecrets clientSecrets = GoogleClientSecrets.load(JSON_FACTORY, new InputStreamReader(in));

        // Build flow and trigger user authorization request
        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                HTTP_TRANSPORT, JSON_FACTORY, clientSecrets, SCOPES)
                .setDataStoreFactory(new FileDataStoreFactory(new java.io.File(TOKENS_DIRECTORY_PATH)))
                .setAccessType("offline")
                .build();
        LocalServerReceiver receiver = new LocalServerReceiver.Builder().setPort(8888).build();
        return new AuthorizationCodeInstalledApp(flow, receiver).authorize("user");
    }

    /**
     * Attempts to load stored credentials without triggering OAuth flow
     * @param HTTP_TRANSPORT The network HTTP Transport.
     * @return An existing Credential object, or null if none exists.
     * @throws IOException If there's an error loading credentials.
     */
    private Credential getStoredCredentials(final NetHttpTransport HTTP_TRANSPORT) throws IOException {
        // Ensure tokens directory exists
        ensureTokensDirectoryExists();
        
        // Load client secrets
        InputStream in = GoogleDriveAuth.class.getResourceAsStream(CREDENTIALS_FILE_PATH);
        if (in == null) {
            throw new FileNotFoundException("Resource not found: " + CREDENTIALS_FILE_PATH);
        }
        GoogleClientSecrets clientSecrets = GoogleClientSecrets.load(JSON_FACTORY, new InputStreamReader(in));

        // Build flow but don't authorize - just try to load existing credentials
        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
                HTTP_TRANSPORT, JSON_FACTORY, clientSecrets, SCOPES)
                .setDataStoreFactory(new FileDataStoreFactory(new java.io.File(TOKENS_DIRECTORY_PATH)))
                .setAccessType("offline")
                .build();
        
        // Try to load existing credential for the user
        return flow.loadCredential("user");
    }

    /**
     * Authenticates with Google Drive and initializes the Drive service
     * @return true if authentication was successful, false otherwise
     */
    public boolean authenticate() {
        try {
            logger.info("Attempting to authenticate with Google Drive");
            
            final NetHttpTransport HTTP_TRANSPORT = GoogleNetHttpTransport.newTrustedTransport();
            Credential credential = getCredentials(HTTP_TRANSPORT);
            
            driveService = new Drive.Builder(HTTP_TRANSPORT, JSON_FACTORY, credential)
                    .setApplicationName(APPLICATION_NAME)
                    .build();
            
            // Test the connection
            driveService.about().get().setFields("user").execute();
            
            isAuthenticated = true;
            logger.info("Successfully authenticated with Google Drive");
            return true;
            
        } catch (Exception e) {
            logger.error("Failed to authenticate with Google Drive", e);
            isAuthenticated = false;
            return false;
        }
    }

    /**
     * Attempts to initialize authentication from stored credentials
     * @return true if existing authentication was found and validated, false otherwise
     */
    public boolean initializeFromStoredCredentials() {
        try {
            logger.info("Checking for existing Google Drive authentication");
            
            final NetHttpTransport HTTP_TRANSPORT = GoogleNetHttpTransport.newTrustedTransport();
            
            // Try to load existing credentials without triggering OAuth flow
            Credential credential = getStoredCredentials(HTTP_TRANSPORT);
            
            if (credential != null) {
                driveService = new Drive.Builder(HTTP_TRANSPORT, JSON_FACTORY, credential)
                        .setApplicationName(APPLICATION_NAME)
                        .build();
                
                // Test the connection to verify credentials are still valid
                driveService.about().get().setFields("user").execute();
                
                isAuthenticated = true;
                logger.info("Successfully restored authentication from stored credentials");
                return true;
            }
            
        } catch (Exception e) {
            logger.debug("Could not restore authentication from stored credentials: {}", e.getMessage());
            isAuthenticated = false;
        }
        
        return false;
    }

    /**
     * Checks if the user is currently authenticated
     * @return true if authenticated, false otherwise
     */
    public boolean isAuthenticated() {
        return isAuthenticated && driveService != null;
    }

    /**
     * Gets the Google Drive service instance
     * @return Drive service instance, or null if not authenticated
     */
    public Drive getDriveService() {
        return driveService;
    }

    /**
     * Revokes authentication and clears stored credentials
     */
    public void revokeAuthentication() {
        try {
            logger.info("Revoking Google Drive authentication");
            
            // Clear stored credentials
            Path tokensPath = Paths.get(TOKENS_DIRECTORY_PATH);
            if (Files.exists(tokensPath)) {
                Files.walk(tokensPath)
                        .sorted((path1, path2) -> path2.compareTo(path1)) // Delete files before directories
                        .forEach(path -> {
                            try {
                                Files.delete(path);
                            } catch (IOException e) {
                                logger.warn("Failed to delete credential file: {}", path, e);
                            }
                        });
            }
            
            driveService = null;
            isAuthenticated = false;
            
            logger.info("Authentication revoked successfully");
            
        } catch (Exception e) {
            logger.error("Error revoking authentication", e);
        }
    }

    /**
     * Gets information about the authenticated user
     * @return User information string, or null if not authenticated
     */
    public String getUserInfo() {
        if (!isAuthenticated()) {
            return null;
        }
        
        try {
            com.google.api.services.drive.model.About about = driveService.about().get().setFields("user").execute();
            com.google.api.services.drive.model.User user = about.getUser();
            return user.getDisplayName() + " (" + user.getEmailAddress() + ")";
            
        } catch (Exception e) {
            logger.error("Failed to get user info", e);
            return null;
        }
    }
}
