package com.mccloudsave;

import com.mccloudsave.ui.MainWindow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;

/**
 * Main application class for Minecraft Cloud Save
 * A Java application for syncing Minecraft worlds to Google Drive
 */
public class MinecraftCloudSaveApp {
    private static final Logger logger = LoggerFactory.getLogger(MinecraftCloudSaveApp.class);

    public static void main(String[] args) {
        logger.info("Starting Minecraft Cloud Save application");
        
        // Set look and feel to match the operating system
        setSystemLookAndFeel();
        
        // Create and show the main window on the EDT
        SwingUtilities.invokeLater(() -> {
            try {
                new MainWindow().setVisible(true);
            } catch (Exception e) {
                logger.error("Failed to start application", e);
                JOptionPane.showMessageDialog(null, 
                    "Failed to start the application: " + e.getMessage(),
                    "Error", 
                    JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    /**
     * Sets the Look and Feel to match the operating system
     */
    private static void setSystemLookAndFeel() {
        try {
            // Get the system look and feel class name
            String systemLF = UIManager.getSystemLookAndFeelClassName();
            UIManager.setLookAndFeel(systemLF);
            
            // Apply platform-specific enhancements
            String osName = System.getProperty("os.name").toLowerCase();
            if (osName.contains("mac")) {
                logger.info("Applied macOS Look and Feel: {}", systemLF);
                
                // Additional macOS-specific UI properties for modern appearance
                UIManager.put("Button.defaultButtonFollowsFocus", Boolean.FALSE);
                UIManager.put("TabbedPane.contentBorderInsets", new java.awt.Insets(8, 8, 8, 8));
                UIManager.put("TabbedPane.tabAreaInsets", new java.awt.Insets(4, 4, 0, 4));
                UIManager.put("TabbedPane.selectedTabPadInsets", new java.awt.Insets(2, 2, 2, 2));
                UIManager.put("ComboBox.background", UIManager.getColor("control"));
                UIManager.put("ComboBox.selectionBackground", UIManager.getColor("textHighlight"));
                UIManager.put("List.selectionBackground", UIManager.getColor("textHighlight"));
                UIManager.put("List.selectionForeground", UIManager.getColor("textHighlightText"));
                
                // Modern macOS font rendering
                System.setProperty("apple.awt.textantialiasing", "on");
                System.setProperty("apple.awt.graphics.UseQuartz", "true");
                
                logger.info("Applied additional macOS UI enhancements");
                
            } else if (osName.contains("win")) {
                logger.info("Applied Windows Look and Feel: {}", systemLF);
            } else if (osName.contains("nix") || osName.contains("nux")) {
                logger.info("Applied Linux Look and Feel: {}", systemLF);
            } else {
                logger.info("Applied system Look and Feel: {}", systemLF);
            }
            
        } catch (Exception e) {
            logger.warn("Could not set system look and feel, using default: {}", e.getMessage());
            // Fallback to cross-platform look and feel
            try {
                String crossPlatformLF = UIManager.getCrossPlatformLookAndFeelClassName();
                UIManager.setLookAndFeel(crossPlatformLF);
                logger.info("Applied cross-platform Look and Feel as fallback: {}", crossPlatformLF);
            } catch (Exception fallbackException) {
                logger.error("Failed to set any look and feel", fallbackException);
            }
        }
    }
}
