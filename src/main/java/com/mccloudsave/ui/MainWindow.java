package com.mccloudsave.ui;

import com.mccloudsave.auth.GoogleDriveAuth;
import com.mccloudsave.cloud.CloudSaveManager;
import com.mccloudsave.cloud.CloudSaveMetadata;
import com.mccloudsave.launcher.LauncherDetector;
import com.mccloudsave.launcher.LauncherInstallation;
import com.mccloudsave.launcher.LauncherType;
import com.mccloudsave.launcher.ModpackInstallation;
import com.mccloudsave.world.MinecraftWorld;
import com.mccloudsave.world.WorldOperations;
import com.mccloudsave.world.WorldScanner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import java.awt.Dimension;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Main application window
 */
public class MainWindow extends JFrame {
    private static final Logger logger = LoggerFactory.getLogger(MainWindow.class);
    
    private final LauncherDetector launcherDetector;
    private final WorldScanner worldScanner;
    private final GoogleDriveAuth googleAuth;
    private final CloudSaveManager cloudSaveManager;
    
    private JTabbedPane tabbedPane;
    private JPanel localWorldsPanel;
    private JPanel cloudSavesPanel;
    private JPanel settingsPanel;
    
    private JList<MinecraftWorld> localWorldsList;
    private DefaultListModel<MinecraftWorld> localWorldsModel;
    private JComboBox<LauncherInstallation> launcherComboBox;
    private DefaultComboBoxModel<LauncherInstallation> launcherComboModel;
    private JComboBox<ModpackInstallation> modpackComboBox;
    private DefaultComboBoxModel<ModpackInstallation> modpackComboModel;
    
    private JList<CloudSaveMetadata> cloudSavesList;
    private DefaultListModel<CloudSaveMetadata> cloudSavesModel;
    private JLabel cloudStatusLabel;
    
    private WorldInfoPanel localWorldInfoPanel;
    
    private JLabel authStatusLabel;
    private JButton authenticateButton;
    private JLabel userInfoLabel;
    
    private List<LauncherInstallation> detectedLaunchers;
    private List<ModpackInstallation> detectedModpacks;

    public MainWindow() {
        this.launcherDetector = new LauncherDetector();
        this.worldScanner = new WorldScanner();
        this.googleAuth = new GoogleDriveAuth();
        this.cloudSaveManager = new CloudSaveManager(googleAuth);
        
        configureForPlatform();
        initializeComponents();
        setupLayout();
        loadLaunchers();
        initializeAuthentication();
        setupTabChangeListener();
    }

    private void initializeComponents() {
        setTitle("Minecraft Cloud Save");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 700);
        setLocationRelativeTo(null);
        
        // Set minimum size for better usability
        setMinimumSize(new Dimension(720, 560));
        
        // Try to set an application icon (optional)
        try {
            setIconImage(createDefaultIcon());
        } catch (Exception e) {
            logger.debug("Could not set application icon: {}", e.getMessage());
        }
        
        // Create tabbed pane
        tabbedPane = new JTabbedPane();
        
        // Initialize panels
        localWorldsPanel = createLocalWorldsPanel();
        cloudSavesPanel = createCloudSavesPanel();
        settingsPanel = createSettingsPanel();
        
        // Add tabs
        tabbedPane.addTab("Local Worlds", localWorldsPanel);
        tabbedPane.addTab("Cloud Saves", cloudSavesPanel);
        tabbedPane.addTab("Settings", settingsPanel);
    }

    private JPanel createLocalWorldsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        
        // Top panel with launcher and modpack selection
        JPanel topPanel = new JPanel(new BorderLayout());
        
        // Left side - controls using GridBagLayout for better control
        JPanel controlsPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2, 2, 2, 2);
        gbc.anchor = GridBagConstraints.WEST;
        
        // Launcher label and combo box
        gbc.gridx = 0; gbc.gridy = 0;
        controlsPanel.add(new JLabel("Launcher:"), gbc);
        
        launcherComboModel = new DefaultComboBoxModel<>();
        launcherComboBox = new JComboBox<>(launcherComboModel);
        launcherComboBox.addActionListener(e -> loadModpacksForSelectedLauncher());
        gbc.gridx = 1; gbc.gridy = 0;
        controlsPanel.add(launcherComboBox, gbc);
        
        // Modpack label and combo box
        gbc.gridx = 0; gbc.gridy = 1;
        controlsPanel.add(new JLabel("Instance/Modpack:"), gbc);
        
        modpackComboModel = new DefaultComboBoxModel<>();
        modpackComboBox = new JComboBox<>(modpackComboModel);
        modpackComboBox.setPreferredSize(new Dimension(300, 25));
        modpackComboBox.setVisible(true);
        modpackComboBox.setEnabled(true);
        modpackComboBox.addActionListener(e -> loadWorldsForSelectedModpack());
        
        
        gbc.gridx = 1; gbc.gridy = 1;
        controlsPanel.add(modpackComboBox, gbc);
        
        // Force the controls panel to be visible and properly laid out
        controlsPanel.setVisible(true);
        controlsPanel.revalidate();
        controlsPanel.repaint();
        
        // Right side - buttons
        JPanel buttonPanel = new JPanel(new FlowLayout());
        
        JButton refreshButton = new JButton("Refresh");
        refreshButton.addActionListener(e -> {
            refreshLaunchers();
        });
        buttonPanel.add(refreshButton);
        
        JButton addLauncherButton = new JButton("Add Custom Launcher/Path");
        addLauncherButton.addActionListener(e -> showAddLauncherDialog());
        buttonPanel.add(addLauncherButton);
        
        topPanel.add(controlsPanel, BorderLayout.CENTER);
        topPanel.add(buttonPanel, BorderLayout.EAST);
        
        panel.add(topPanel, BorderLayout.NORTH);
        
        // Create split pane for worlds list and info panel
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setResizeWeight(0.7); // Give 70% to worlds list, max 30% to info panel
        
        // Left side - worlds list
        localWorldsModel = new DefaultListModel<>();
        localWorldsList = new JList<>(localWorldsModel);
        localWorldsList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        localWorldsList.setCellRenderer(new WorldListCellRenderer());
        
        // Add selection listener for world info panel
        localWorldsList.addListSelectionListener(new ListSelectionListener() {
            @Override
            public void valueChanged(ListSelectionEvent e) {
                if (!e.getValueIsAdjusting()) {
                    updateLocalWorldInfoPanel();
                }
            }
        });
        
        JScrollPane worldsScrollPane = new JScrollPane(localWorldsList);
        worldsScrollPane.setBorder(BorderFactory.createTitledBorder("Worlds"));
        worldsScrollPane.setMinimumSize(new Dimension(350, 250));
        
        // Right side - local world info panel
        localWorldInfoPanel = new WorldInfoPanel();
        localWorldInfoPanel.setMinimumSize(new Dimension(350, 250));
        localWorldInfoPanel.setMaximumSize(new Dimension(400, Integer.MAX_VALUE)); // Max 30% of typical 1200px window
        
        splitPane.setLeftComponent(worldsScrollPane);
        splitPane.setRightComponent(localWorldInfoPanel);
        
        panel.add(splitPane, BorderLayout.CENTER);
        
        // Bottom panel with action buttons
        JPanel bottomPanel = new JPanel(new FlowLayout());
        
        JButton uploadButton = new JButton("Upload to Cloud");
        uploadButton.addActionListener(e -> uploadSelectedWorlds());
        bottomPanel.add(uploadButton);
        
        JButton duplicateButton = new JButton("Duplicate");
        duplicateButton.addActionListener(e -> duplicateSelectedWorlds());
        bottomPanel.add(duplicateButton);
        
        JButton removeButton = new JButton("Remove");
        removeButton.addActionListener(e -> removeSelectedWorlds());
        bottomPanel.add(removeButton);
        
        JButton openLocationButton = new JButton("Open Location");
        openLocationButton.addActionListener(e -> openSelectedWorldLocations());
        bottomPanel.add(openLocationButton);
        
        panel.add(bottomPanel, BorderLayout.SOUTH);
        
        return panel;
    }

    private JPanel createCloudSavesPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        
        // Top panel with refresh button
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton refreshCloudButton = new JButton("Refresh");
        refreshCloudButton.addActionListener(e -> loadCloudSavesWithSpinner());
        topPanel.add(refreshCloudButton);
        
        cloudStatusLabel = new JLabel("Click to load cloud saves");
        topPanel.add(cloudStatusLabel);
        
        panel.add(topPanel, BorderLayout.NORTH);
        
        // Cloud saves list (full width, no sidebar)
        cloudSavesModel = new DefaultListModel<>();
        cloudSavesList = new JList<>(cloudSavesModel);
        cloudSavesList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        cloudSavesList.setCellRenderer(new CloudSaveListCellRenderer());
        
        JScrollPane cloudSavesScrollPane = new JScrollPane(cloudSavesList);
        cloudSavesScrollPane.setBorder(BorderFactory.createTitledBorder("Cloud Saves"));
        
        panel.add(cloudSavesScrollPane, BorderLayout.CENTER);
        
        // Bottom panel with action buttons
        JPanel bottomPanel = new JPanel(new FlowLayout());
        
        JButton downloadButton = new JButton("Download World");
        downloadButton.addActionListener(e -> downloadSelectedCloudSaves());
        bottomPanel.add(downloadButton);
        
        JButton deleteCloudButton = new JButton("Delete from Cloud");
        deleteCloudButton.addActionListener(e -> deleteSelectedCloudSaves());
        bottomPanel.add(deleteCloudButton);
        
        panel.add(bottomPanel, BorderLayout.SOUTH);
        
        return panel;
    }

    private JPanel createSettingsPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        
        // Authentication section
        gbc.gridx = 0; gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(10, 10, 5, 10);
        panel.add(new JLabel("Google Drive Authentication:"), gbc);
        
        gbc.gridy = 1;
        authStatusLabel = new JLabel("Not authenticated");
        panel.add(authStatusLabel, gbc);
        
        gbc.gridy = 2;
        authenticateButton = new JButton("Authenticate");
        authenticateButton.addActionListener(new AuthenticateActionListener());
        panel.add(authenticateButton, gbc);
        
        gbc.gridy = 3;
        userInfoLabel = new JLabel("");
        panel.add(userInfoLabel, gbc);
        
        return panel;
    }

    private void setupLayout() {
        setLayout(new BorderLayout());
        add(tabbedPane, BorderLayout.CENTER);
        
        // Create status bar
        JPanel statusBar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        statusBar.setBorder(BorderFactory.createLoweredBevelBorder());
        JLabel statusLabel = new JLabel("Ready");
        statusBar.add(statusLabel);
        add(statusBar, BorderLayout.SOUTH);
    }

    private void initializeAuthentication() {
        SwingWorker<Boolean, Void> authWorker = new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return googleAuth.initializeFromStoredCredentials();
            }
            
            @Override
            protected void done() {
                try {
                    boolean restored = get();
                    if (restored) {
                        logger.info("Authentication restored from previous session");
                    } else {
                        logger.debug("No previous authentication found");
                    }
                } catch (Exception e) {
                    logger.error("Error initializing authentication", e);
                } finally {
                    updateAuthStatus();
                }
            }
        };
        
        authWorker.execute();
    }

    private void setupTabChangeListener() {
        tabbedPane.addChangeListener(e -> {
            int selectedIndex = tabbedPane.getSelectedIndex();
            if (selectedIndex == 1) { // Cloud Saves tab (index 1)
                loadCloudSavesWithSpinner();
            }
        });
    }

    private void loadLaunchers() {
        SwingUtilities.invokeLater(() -> {
            logger.info("Loading Minecraft launchers and modpacks...");
            detectedLaunchers = launcherDetector.detectLaunchers();
            detectedModpacks = launcherDetector.detectModpackInstallations();
            
            launcherComboModel.removeAllElements();
            for (LauncherInstallation launcher : detectedLaunchers) {
                launcherComboModel.addElement(launcher);
            }
            
            if (!detectedLaunchers.isEmpty()) {
                launcherComboBox.setSelectedIndex(0);
                loadModpacksForSelectedLauncher();
            }
            
            logger.info("Loaded {} launchers and {} modpack installations", 
                       detectedLaunchers.size(), detectedModpacks.size());
        });
    }

    private void refreshLaunchers() {
        logger.info("Refreshing launchers and modpacks...");
        loadLaunchers();
        
        // Force refresh of modpack dropdown for currently selected launcher
        SwingUtilities.invokeLater(() -> {
            if (launcherComboBox.getSelectedItem() != null) {
                logger.info("Refreshing modpacks for currently selected launcher: {}", 
                           ((LauncherInstallation) launcherComboBox.getSelectedItem()).getType());
                loadModpacksForSelectedLauncher();
            }
        });
    }

    private void showAddLauncherDialog() {
        JDialog dialog = new JDialog(this, "Add Manual Launcher", true);
        dialog.setSize(500, 300);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout());
        
        JPanel mainPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.anchor = GridBagConstraints.WEST;
        
        // Launcher type selection
        gbc.gridx = 0; gbc.gridy = 0;
        mainPanel.add(new JLabel("Launcher Type:"), gbc);
        
        JComboBox<LauncherType> typeCombo = new JComboBox<>(LauncherType.values());
        gbc.gridx = 1; gbc.gridy = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        mainPanel.add(typeCombo, gbc);
        
        // Directory selection
        gbc.gridx = 0; gbc.gridy = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        mainPanel.add(new JLabel("Installation Directory:"), gbc);
        
        JTextField directoryField = new JTextField(30);
        directoryField.setEditable(false);
        gbc.gridx = 1; gbc.gridy = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        mainPanel.add(directoryField, gbc);
        
        JButton browseButton = new JButton("Browse...");
        browseButton.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            chooser.setDialogTitle("Select Launcher Installation Directory");
            
            if (chooser.showOpenDialog(dialog) == JFileChooser.APPROVE_OPTION) {
                directoryField.setText(chooser.getSelectedFile().getAbsolutePath());
            }
        });
        gbc.gridx = 2; gbc.gridy = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        mainPanel.add(browseButton, gbc);
        
        // Description
        gbc.gridx = 0; gbc.gridy = 2;
        gbc.gridwidth = 3;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;
        JTextArea descriptionArea = new JTextArea(5, 30);
        descriptionArea.setEditable(false);
        descriptionArea.setOpaque(false);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.setLineWrap(true);
        descriptionArea.setText("Select a launcher type and browse to its installation directory. " +
                               "The directory should contain the launcher's data files (e.g., 'Instances' folder for CurseForge, 'instances' folder for Prism Launcher).");
        mainPanel.add(descriptionArea, gbc);
        
        dialog.add(mainPanel, BorderLayout.CENTER);
        
        // Buttons
        JPanel buttonPanel = new JPanel(new FlowLayout());
        JButton addButton = new JButton("Add Launcher");
        JButton cancelButton = new JButton("Cancel");
        
        addButton.addActionListener(e -> {
            LauncherType selectedType = (LauncherType) typeCombo.getSelectedItem();
            String directoryPath = directoryField.getText().trim();
            
            if (directoryPath.isEmpty()) {
                JOptionPane.showMessageDialog(dialog, "Please select a directory.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            
            try {
                Path directory = Paths.get(directoryPath);
                if (!Files.exists(directory) || !Files.isDirectory(directory)) {
                    JOptionPane.showMessageDialog(dialog, "Selected path is not a valid directory.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                
                // Validate directory structure based on launcher type
                if (!validateLauncherDirectory(selectedType, directory)) {
                    JOptionPane.showMessageDialog(dialog, 
                        "Selected directory doesn't appear to contain a valid " + selectedType + " installation.\n" +
                        "Please ensure the directory contains the expected subdirectories.", 
                        "Warning", JOptionPane.WARNING_MESSAGE);
                }
                
                // Create manual launcher installation
                LauncherInstallation manualInstallation = createManualLauncherInstallation(selectedType, directory);
                
                // Add to detected launchers
                detectedLaunchers.add(manualInstallation);
                
                // Refresh the launcher combo box
                refreshLauncherComboBox();
                
                dialog.dispose();
                
                JOptionPane.showMessageDialog(this, 
                    "Manual launcher added successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);
                
                logger.info("Added manual launcher: {} at {}", selectedType, directory);
                
            } catch (Exception ex) {
                logger.error("Error adding manual launcher", ex);
                JOptionPane.showMessageDialog(dialog, 
                    "Error adding launcher: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        
        cancelButton.addActionListener(e -> dialog.dispose());
        
        buttonPanel.add(addButton);
        buttonPanel.add(cancelButton);
        dialog.add(buttonPanel, BorderLayout.SOUTH);
        
        dialog.setVisible(true);
    }

    private boolean validateLauncherDirectory(LauncherType type, Path directory) {
        try {
            switch (type) {
                case CURSEFORGE:
                    return Files.exists(directory.resolve("Instances"));
                case PRISM:
                    return Files.exists(directory.resolve("instances"));
                case TECHNIC:
                    return Files.exists(directory.resolve("modpacks")) && Files.exists(directory.resolve("installedPacks"));
                case VANILLA:
                    return Files.exists(directory.resolve("saves"));
                default:
                    return true; // Allow unknown types
            }
        } catch (Exception e) {
            logger.debug("Error validating launcher directory", e);
            return false;
        }
    }

    private LauncherInstallation createManualLauncherInstallation(LauncherType type, Path directory) {
        Path savesDir = directory.resolve("saves"); // Default saves location
        
        // Try to determine a better saves directory based on launcher type
        switch (type) {
            case CURSEFORGE:
                // CurseForge saves are per-instance, so we'll use the main directory
                savesDir = directory.resolve("saves");
                break;
            case PRISM:
                // Prism saves are per-instance, so we'll use the main directory
                savesDir = directory.resolve("saves");
                break;
            case TECHNIC:
                // Technic saves are in modpacks directory
                savesDir = directory.resolve("modpacks");
                break;
            case VANILLA:
                // Vanilla saves are in saves directory
                savesDir = directory.resolve("saves");
                break;
        }
        
        return new LauncherInstallation(type, directory, savesDir, "Manual (" + type + ")", true);
    }

    private void refreshLauncherComboBox() {
        SwingUtilities.invokeLater(() -> {
            launcherComboModel.removeAllElements();
            for (LauncherInstallation launcher : detectedLaunchers) {
                launcherComboModel.addElement(launcher);
            }
            
            if (launcherComboModel.getSize() > 0) {
                launcherComboBox.setSelectedIndex(0);
                loadModpacksForSelectedLauncher();
            }
            
            launcherComboBox.revalidate();
            launcherComboBox.repaint();
        });
    }

    private void loadModpacksForSelectedLauncher() {
        LauncherInstallation selectedLauncher = (LauncherInstallation) launcherComboBox.getSelectedItem();
        if (selectedLauncher == null) {
            logger.debug("No launcher selected");
            return;
        }
        
        SwingUtilities.invokeLater(() -> {
            logger.info("Loading modpacks for {} (total detected: {})", selectedLauncher.getType(), detectedModpacks.size());
            
            // Create a completely new model to force UI refresh
            DefaultComboBoxModel<ModpackInstallation> newModel = new DefaultComboBoxModel<>();
            
            int matchedCount = 0;
            for (ModpackInstallation modpack : detectedModpacks) {
                logger.debug("Checking modpack: {} (launcher: {}) vs selected launcher: {}", 
                           modpack.getName(), modpack.getLauncherType(), selectedLauncher.getType());
                if (modpack.getLauncherType() == selectedLauncher.getType()) {
                    newModel.addElement(modpack);
                    matchedCount++;
                    logger.debug("Added modpack: {}", modpack.getDisplayName());
                }
            }
            
            logger.info("Matched {} modpacks for {}", matchedCount, selectedLauncher.getType());
            
            // Clear and repopulate the existing combo box
            modpackComboBox.removeAllItems();
            for (int i = 0; i < newModel.getSize(); i++) {
                modpackComboBox.addItem(newModel.getElementAt(i));
            }
            modpackComboModel = newModel;
            
            // Force UI refresh
            modpackComboBox.revalidate();
            modpackComboBox.repaint();
            modpackComboBox.updateUI();
            
            // Also refresh the parent panel
            modpackComboBox.getParent().revalidate();
            modpackComboBox.getParent().repaint();
            
            
            // Load worlds for the selected modpack (if any)
            if (newModel.getSize() > 0) {
                modpackComboBox.setSelectedIndex(0);
                loadWorldsForSelectedModpack();
            } else {
                // Clear worlds if no modpacks available
                localWorldsModel.removeAllElements();
                logger.warn("No modpacks found for launcher {}", selectedLauncher.getType());
            }
            
            logger.info("Loaded {} modpacks for {}", newModel.getSize(), selectedLauncher.getType());
        });
    }

    private void loadWorldsForSelectedModpack() {
        ModpackInstallation selectedModpack = (ModpackInstallation) modpackComboBox.getSelectedItem();
        if (selectedModpack == null) {
            localWorldsModel.removeAllElements();
            return;
        }
        
        SwingUtilities.invokeLater(() -> {
            logger.info("Loading worlds for {}", selectedModpack.getName());
            List<MinecraftWorld> worlds = worldScanner.scanWorlds(selectedModpack);
            
            localWorldsModel.removeAllElements();
            for (MinecraftWorld world : worlds) {
                localWorldsModel.addElement(world);
            }
            
            // Force UI update
            localWorldsList.revalidate();
            localWorldsList.repaint();
            localWorldsList.updateUI();
            
            logger.info("Loaded {} worlds for {}", worlds.size(), selectedModpack.getName());
        });
    }

    private void loadCloudSavesWithSpinner() {
        if (!googleAuth.isAuthenticated()) {
            logger.debug("Not authenticated - prompting user");
            cloudStatusLabel.setText("Authentication required");
            promptForAuthentication("To view cloud saves, you need to authenticate with Google Drive.");
            return;
        }
        
        cloudStatusLabel.setText("🔄 Loading cloud saves...");
        cloudSavesModel.removeAllElements(); // Clear existing items
        
        SwingWorker<List<CloudSaveMetadata>, Void> cloudSaveLoader = new SwingWorker<List<CloudSaveMetadata>, Void>() {
            @Override
            protected List<CloudSaveMetadata> doInBackground() throws Exception {
                return cloudSaveManager.listCloudSaves();
            }
            
            @Override
            protected void done() {
                try {
                    List<CloudSaveMetadata> cloudSaves = get();
                    
                    cloudSavesModel.removeAllElements();
                    for (CloudSaveMetadata cloudSave : cloudSaves) {
                        cloudSavesModel.addElement(cloudSave);
                    }
                    
                    cloudStatusLabel.setText(String.format("✓ %d cloud saves loaded", cloudSaves.size()));
                    logger.info("Loaded {} cloud saves", cloudSaves.size());
                } catch (Exception e) {
                    logger.error("Error loading cloud saves", e);
                    cloudSavesModel.removeAllElements();
                    cloudStatusLabel.setText("❌ Failed to load cloud saves");
                }
            }
        };
        
        cloudSaveLoader.execute();
    }

    private void loadCloudSaves() {
        loadCloudSavesWithSpinner();
    }

    private void updateLocalWorldInfoPanel() {
        List<MinecraftWorld> selectedWorlds = localWorldsList.getSelectedValuesList();
        
        if (selectedWorlds.isEmpty()) {
            localWorldInfoPanel.setWorld(null);
        } else if (selectedWorlds.size() == 1) {
            localWorldInfoPanel.setWorld(selectedWorlds.get(0));
        } else {
            localWorldInfoPanel.setMultipleWorlds(selectedWorlds.size());
        }
    }


    private void downloadSelectedCloudSaves() {
        List<CloudSaveMetadata> selectedCloudSaves = cloudSavesList.getSelectedValuesList();
        if (selectedCloudSaves.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "Please select one or more cloud saves to download.", 
                "No Cloud Saves Selected", 
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        if (!googleAuth.isAuthenticated()) {
            promptForAuthentication("To download worlds from Google Drive, you need to authenticate first.");
            return;
        }
        
        // Show modpack installation selection dialog
        ModpackInstallation targetModpack = selectTargetModpack();
        if (targetModpack == null) {
            return; // User cancelled
        }
        
        // Show confirmation dialog
        String confirmMessage = selectedCloudSaves.size() == 1 
            ? String.format("Download world '%s' to %s?", selectedCloudSaves.get(0).getWorldName(), targetModpack.getDisplayName())
            : String.format("Download %d selected worlds to %s?", selectedCloudSaves.size(), targetModpack.getDisplayName());
            
        int result = JOptionPane.showConfirmDialog(this, confirmMessage, "Confirm Download", 
            JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            
        if (result != JOptionPane.YES_OPTION) {
            return;
        }
        
        // Create progress dialog
        JProgressBar progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setString("Preparing download...");
        
        JDialog progressDialog = new JDialog(this, "Downloading Worlds", true);
        progressDialog.setLayout(new BorderLayout());
        progressDialog.add(new JLabel("Downloading worlds from Google Drive..."), BorderLayout.NORTH);
        progressDialog.add(progressBar, BorderLayout.CENTER);
        
        JButton cancelButton = new JButton("Cancel");
        progressDialog.add(cancelButton, BorderLayout.SOUTH);
        progressDialog.setSize(400, 120);
        progressDialog.setLocationRelativeTo(this);
        
        // Perform download in background
        SwingWorker<Void, String> downloadWorker = new SwingWorker<Void, String>() {
            private volatile boolean cancelled = false;
            
            @Override
            protected Void doInBackground() throws Exception {
                int successCount = 0;
                int totalCount = selectedCloudSaves.size();
                
                for (int i = 0; i < selectedCloudSaves.size() && !cancelled; i++) {
                    CloudSaveMetadata cloudSave = selectedCloudSaves.get(i);
                    final int currentIndex = i;
                    
                    SwingUtilities.invokeLater(() -> {
                        progressBar.setString(String.format("Downloading %s (%d/%d)", 
                            cloudSave.getWorldName(), currentIndex + 1, totalCount));
                    });
                    
                    // Create progress callback for individual world download
                    final int finalI = i;
                    Consumer<Double> worldProgress = progress -> {
                        if (!cancelled) {
                            int overallProgress = (int) ((finalI * 100 + progress * 100) / totalCount);
                            SwingUtilities.invokeLater(() -> progressBar.setValue(overallProgress));
                        }
                    };
                    
                    // Generate unique world name to avoid conflicts
                    String targetWorldName = generateUniqueWorldName(cloudSave.getWorldName(), targetModpack.getSavesDirectory());
                    java.nio.file.Path targetPath = targetModpack.getSavesDirectory().resolve(targetWorldName);
                    
                    boolean success = cloudSaveManager.downloadWorld(cloudSave, targetPath, worldProgress);
                    if (success) {
                        successCount++;
                    }
                }
                
                final int finalSuccessCount = successCount;
                SwingUtilities.invokeLater(() -> {
                    progressDialog.dispose();
                    
                    String resultMessage;
                    int messageType;
                    
                    if (cancelled) {
                        resultMessage = "Download cancelled by user.";
                        messageType = JOptionPane.WARNING_MESSAGE;
                    } else if (finalSuccessCount == totalCount) {
                        resultMessage = totalCount == 1 
                            ? "World downloaded successfully!"
                            : String.format("All %d worlds downloaded successfully!", totalCount);
                        messageType = JOptionPane.INFORMATION_MESSAGE;
                        
                        // Refresh local worlds list to show downloaded worlds
                        loadWorldsForSelectedModpack();
                    } else if (finalSuccessCount > 0) {
                        resultMessage = String.format("Downloaded %d out of %d worlds successfully.", finalSuccessCount, totalCount);
                        messageType = JOptionPane.WARNING_MESSAGE;
                        
                        // Refresh local worlds list to show downloaded worlds
                        loadWorldsForSelectedModpack();
                    } else {
                        resultMessage = "Failed to download any worlds. Check the logs for details.";
                        messageType = JOptionPane.ERROR_MESSAGE;
                    }
                    
                    JOptionPane.showMessageDialog(MainWindow.this, resultMessage, "Download Complete", messageType);
                });
                
                return null;
            }
            
            @Override
            protected void process(List<String> chunks) {
                for (String message : chunks) {
                    logger.info(message);
                }
            }
        };
        
        // Handle cancel button
        cancelButton.addActionListener(e -> {
            downloadWorker.cancel(true);
            progressDialog.dispose();
        });
        
        downloadWorker.execute();
        progressDialog.setVisible(true);
    }

    private void deleteSelectedCloudSaves() {
        List<CloudSaveMetadata> selectedCloudSaves = cloudSavesList.getSelectedValuesList();
        if (selectedCloudSaves.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "Please select one or more cloud saves to delete.", 
                "No Cloud Saves Selected", 
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        String message;
        String title;
        if (selectedCloudSaves.size() == 1) {
            message = String.format("Are you sure you want to permanently delete the cloud save '%s'?\n\nThis action cannot be undone.", 
                selectedCloudSaves.get(0).getWorldName());
            title = "Confirm Cloud Save Deletion";
        } else {
            message = String.format("Are you sure you want to permanently delete %d cloud saves?\n\nThis action cannot be undone.", 
                selectedCloudSaves.size());
            title = "Confirm Multiple Cloud Save Deletion";
        }
        
        int result = JOptionPane.showConfirmDialog(this, message, title, 
            JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            
        if (result == JOptionPane.YES_OPTION) {
            SwingWorker<Void, String> deleteWorker = new SwingWorker<Void, String>() {
                @Override
                protected Void doInBackground() throws Exception {
                    int successCount = 0;
                    int totalCount = selectedCloudSaves.size();
                    
                    for (CloudSaveMetadata cloudSave : selectedCloudSaves) {
                        publish("Deleting: " + cloudSave.getWorldName());
                        
                        boolean success = cloudSaveManager.deleteCloudSave(cloudSave);
                        if (success) {
                            successCount++;
                        }
                    }
                    
                    final int finalSuccessCount = successCount;
                    SwingUtilities.invokeLater(() -> {
                        String resultMessage;
                        int messageType;
                        
                        if (finalSuccessCount == totalCount) {
                            resultMessage = totalCount == 1 
                                ? "Cloud save deleted successfully!"
                                : String.format("All %d cloud saves deleted successfully!", totalCount);
                            messageType = JOptionPane.INFORMATION_MESSAGE;
                        } else if (finalSuccessCount > 0) {
                            resultMessage = String.format("Deleted %d out of %d cloud saves successfully.", finalSuccessCount, totalCount);
                            messageType = JOptionPane.WARNING_MESSAGE;
                        } else {
                            resultMessage = "Failed to delete any cloud saves. Check the logs for details.";
                            messageType = JOptionPane.ERROR_MESSAGE;
                        }
                        
                        JOptionPane.showMessageDialog(MainWindow.this, resultMessage, "Deletion Complete", messageType);
                        
                        // Refresh the cloud saves list
                        loadCloudSaves();
                    });
                    
                    return null;
                }
                
                @Override
                protected void process(List<String> chunks) {
                    for (String logMessage : chunks) {
                        logger.info(logMessage);
                    }
                }
            };
            
            deleteWorker.execute();
        }
    }

    private LauncherInstallation selectTargetLauncher() {
        if (detectedLaunchers.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "No launchers detected. Please refresh the launcher list first.", 
                "No Launchers Available", 
                JOptionPane.ERROR_MESSAGE);
            return null;
        }
        
        LauncherInstallation[] launchers = detectedLaunchers.toArray(new LauncherInstallation[0]);
        LauncherInstallation selected = (LauncherInstallation) JOptionPane.showInputDialog(
            this,
            "Select the launcher where you want to download the world(s):",
            "Choose Target Launcher",
            JOptionPane.QUESTION_MESSAGE,
            null,
            launchers,
            launchers[0]
        );
        
        return selected;
    }

    private ModpackInstallation selectTargetModpack() {
        if (detectedModpacks.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "No modpack installations detected. Please refresh the launcher list first.", 
                "No Modpack Installations Available", 
                JOptionPane.ERROR_MESSAGE);
            return null;
        }
        
        ModpackInstallation[] modpacks = detectedModpacks.toArray(new ModpackInstallation[0]);
        ModpackInstallation selected = (ModpackInstallation) JOptionPane.showInputDialog(
            this,
            "Select the modpack/instance where you want to download the world(s):",
            "Choose Target Installation",
            JOptionPane.QUESTION_MESSAGE,
            null,
            modpacks,
            modpacks[0]
        );
        
        return selected;
    }

    private String generateUniqueWorldName(String baseName, java.nio.file.Path savesDirectory) {
        String uniqueName = baseName;
        int counter = 1;
        
        while (Files.exists(savesDirectory.resolve(uniqueName))) {
            uniqueName = baseName + " (" + counter + ")";
            counter++;
        }
        
        return uniqueName;
    }

    private void promptForAuthentication(String reason) {
        int result = JOptionPane.showConfirmDialog(this,
            reason + "\n\nWould you like to authenticate now?",
            "Authentication Required",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE);
            
        if (result == JOptionPane.YES_OPTION) {
            // Switch to Settings tab
            tabbedPane.setSelectedIndex(2); // Settings tab is index 2
            
            // Trigger authentication
            SwingUtilities.invokeLater(() -> {
                if (!googleAuth.isAuthenticated()) {
                    // Simulate click on authenticate button
                    authenticateButton.doClick();
                }
            });
        }
    }

    private void uploadSelectedWorlds() {
        List<MinecraftWorld> selectedWorlds = localWorldsList.getSelectedValuesList();
        if (selectedWorlds.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "Please select one or more worlds to upload.", 
                "No Worlds Selected", 
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        if (!googleAuth.isAuthenticated()) {
            promptForAuthentication("To upload worlds to Google Drive, you need to authenticate first.");
            return;
        }
        
        // Show confirmation dialog
        String confirmMessage = selectedWorlds.size() == 1 
            ? String.format("Upload world '%s' to Google Drive?", selectedWorlds.get(0).getWorldName())
            : String.format("Upload %d selected worlds to Google Drive?", selectedWorlds.size());
            
        int result = JOptionPane.showConfirmDialog(this, confirmMessage, "Confirm Upload", 
            JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            
        if (result != JOptionPane.YES_OPTION) {
            return;
        }
        
        // Create progress dialog
        JProgressBar progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setString("Preparing upload...");
        
        JDialog progressDialog = new JDialog(this, "Uploading Worlds", true);
        progressDialog.setLayout(new BorderLayout());
        progressDialog.add(new JLabel("Uploading worlds to Google Drive..."), BorderLayout.NORTH);
        progressDialog.add(progressBar, BorderLayout.CENTER);
        
        JButton cancelButton = new JButton("Cancel");
        progressDialog.add(cancelButton, BorderLayout.SOUTH);
        progressDialog.setSize(400, 120);
        progressDialog.setLocationRelativeTo(this);
        
        // Perform upload in background
        SwingWorker<Void, String> uploadWorker = new SwingWorker<Void, String>() {
            private volatile boolean cancelled = false;
            
            @Override
            protected Void doInBackground() throws Exception {
                int successCount = 0;
                int totalCount = selectedWorlds.size();
                
                for (int i = 0; i < selectedWorlds.size() && !cancelled; i++) {
                    MinecraftWorld world = selectedWorlds.get(i);
                    final int currentIndex = i;
                    
                    SwingUtilities.invokeLater(() -> {
                        progressBar.setString(String.format("Uploading %s (%d/%d)", 
                            world.getWorldName(), currentIndex + 1, totalCount));
                    });
                    
                    // Create progress callback for individual world upload
                    final int finalI = i;
                    Consumer<Double> worldProgress = progress -> {
                        if (!cancelled) {
                            int overallProgress = (int) ((finalI * 100 + progress * 100) / totalCount);
                            SwingUtilities.invokeLater(() -> progressBar.setValue(overallProgress));
                        }
                    };
                    
                    boolean success = cloudSaveManager.uploadWorld(world, worldProgress);
                    if (success) {
                        successCount++;
                    }
                }
                
                final int finalSuccessCount = successCount;
                SwingUtilities.invokeLater(() -> {
                    progressDialog.dispose();
                    
                    String resultMessage;
                    int messageType;
                    
                    if (cancelled) {
                        resultMessage = "Upload cancelled by user.";
                        messageType = JOptionPane.WARNING_MESSAGE;
                    } else if (finalSuccessCount == totalCount) {
                        resultMessage = totalCount == 1 
                            ? "World uploaded successfully!"
                            : String.format("All %d worlds uploaded successfully!", totalCount);
                        messageType = JOptionPane.INFORMATION_MESSAGE;
                    } else if (finalSuccessCount > 0) {
                        resultMessage = String.format("Uploaded %d out of %d worlds successfully.", finalSuccessCount, totalCount);
                        messageType = JOptionPane.WARNING_MESSAGE;
                    } else {
                        resultMessage = "Failed to upload any worlds. Check the logs for details.";
                        messageType = JOptionPane.ERROR_MESSAGE;
                    }
                    
                    JOptionPane.showMessageDialog(MainWindow.this, resultMessage, "Upload Complete", messageType);
                });
                
                return null;
            }
            
            @Override
            protected void process(List<String> chunks) {
                for (String message : chunks) {
                    logger.info(message);
                }
            }
        };
        
        // Handle cancel button
        cancelButton.addActionListener(e -> {
            uploadWorker.cancel(true);
            progressDialog.dispose();
        });
        
        uploadWorker.execute();
        progressDialog.setVisible(true);
    }

    private void duplicateSelectedWorlds() {
        List<MinecraftWorld> selectedWorlds = localWorldsList.getSelectedValuesList();
        if (selectedWorlds.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "Please select one or more worlds to duplicate.", 
                "No Worlds Selected", 
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        SwingWorker<Void, String> duplicateWorker = new SwingWorker<Void, String>() {
            @Override
            protected Void doInBackground() throws Exception {
                int successCount = 0;
                int totalCount = selectedWorlds.size();
                
                for (MinecraftWorld world : selectedWorlds) {
                    publish("Duplicating: " + world.getWorldName());
                    
                    // Generate unique name for the duplicate
                    String baseName = world.getWorldName() + " - Copy";
                    String uniqueName = WorldOperations.generateUniqueWorldName(baseName, world.getWorldPath().getParent());
                    
                    boolean success = WorldOperations.duplicateWorld(world, uniqueName);
                    if (success) {
                        successCount++;
                    }
                }
                
                final int finalSuccessCount = successCount;
                SwingUtilities.invokeLater(() -> {
                    String message;
                    int messageType;
                    
                    if (finalSuccessCount == totalCount) {
                        message = totalCount == 1 
                            ? "World duplicated successfully!"
                            : String.format("All %d worlds duplicated successfully!", totalCount);
                        messageType = JOptionPane.INFORMATION_MESSAGE;
                    } else if (finalSuccessCount > 0) {
                        message = String.format("Duplicated %d out of %d worlds successfully.", finalSuccessCount, totalCount);
                        messageType = JOptionPane.WARNING_MESSAGE;
                    } else {
                        message = "Failed to duplicate any worlds. Check the logs for details.";
                        messageType = JOptionPane.ERROR_MESSAGE;
                    }
                    
                    JOptionPane.showMessageDialog(MainWindow.this, message, "Duplication Complete", messageType);
                    
                    // Refresh the world list to show new duplicates
                    loadWorldsForSelectedModpack();
                });
                
                return null;
            }
            
            @Override
            protected void process(List<String> chunks) {
                // Could show progress in status bar if we had one
                for (String message : chunks) {
                    logger.info(message);
                }
            }
        };
        
        duplicateWorker.execute();
    }

    private void removeSelectedWorlds() {
        List<MinecraftWorld> selectedWorlds = localWorldsList.getSelectedValuesList();
        if (selectedWorlds.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "Please select one or more worlds to remove.", 
                "No Worlds Selected", 
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        String message;
        String title;
        if (selectedWorlds.size() == 1) {
            message = String.format("Are you sure you want to permanently delete the world '%s'?\n\nThis action cannot be undone.", 
                selectedWorlds.get(0).getWorldName());
            title = "Confirm World Deletion";
        } else {
            message = String.format("Are you sure you want to permanently delete %d worlds?\n\nThis action cannot be undone.", 
                selectedWorlds.size());
            title = "Confirm Multiple World Deletion";
        }
        
        int result = JOptionPane.showConfirmDialog(this, message, title, 
            JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            
        if (result == JOptionPane.YES_OPTION) {
            SwingWorker<Void, String> removeWorker = new SwingWorker<Void, String>() {
                @Override
                protected Void doInBackground() throws Exception {
                    int successCount = 0;
                    int totalCount = selectedWorlds.size();
                    
                    for (MinecraftWorld world : selectedWorlds) {
                        publish("Removing: " + world.getWorldName());
                        
                        boolean success = WorldOperations.removeWorld(world);
                        if (success) {
                            successCount++;
                        }
                    }
                    
                    final int finalSuccessCount = successCount;
                    SwingUtilities.invokeLater(() -> {
                        String resultMessage;
                        int messageType;
                        
                        if (finalSuccessCount == totalCount) {
                            resultMessage = totalCount == 1 
                                ? "World removed successfully!"
                                : String.format("All %d worlds removed successfully!", totalCount);
                            messageType = JOptionPane.INFORMATION_MESSAGE;
                        } else if (finalSuccessCount > 0) {
                            resultMessage = String.format("Removed %d out of %d worlds successfully.", finalSuccessCount, totalCount);
                            messageType = JOptionPane.WARNING_MESSAGE;
                        } else {
                            resultMessage = "Failed to remove any worlds. Check the logs for details.";
                            messageType = JOptionPane.ERROR_MESSAGE;
                        }
                        
                        JOptionPane.showMessageDialog(MainWindow.this, resultMessage, "Removal Complete", messageType);
                        
                        // Refresh the world list to remove deleted worlds
                        loadWorldsForSelectedModpack();
                    });
                    
                    return null;
                }
                
                @Override
                protected void process(List<String> chunks) {
                    // Could show progress in status bar if we had one
                    for (String logMessage : chunks) {
                        logger.info(logMessage);
                    }
                }
            };
            
            removeWorker.execute();
        }
    }

    private void openSelectedWorldLocations() {
        List<MinecraftWorld> selectedWorlds = localWorldsList.getSelectedValuesList();
        if (selectedWorlds.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "Please select one or more worlds to open their locations.", 
                "No Worlds Selected", 
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        SwingWorker<Void, String> openWorker = new SwingWorker<Void, String>() {
            @Override
            protected Void doInBackground() throws Exception {
                int successCount = 0;
                int totalCount = selectedWorlds.size();
                
                for (MinecraftWorld world : selectedWorlds) {
                    publish("Opening location for: " + world.getWorldName());
                    
                    boolean success = openWorldLocationInExplorer(world);
                    if (success) {
                        successCount++;
                    }
                }
                
                final int finalSuccessCount = successCount;
                SwingUtilities.invokeLater(() -> {
                    if (finalSuccessCount < totalCount) {
                        String message = finalSuccessCount == 0 
                            ? "Failed to open any world locations. Check the logs for details."
                            : String.format("Opened %d out of %d world locations successfully.", finalSuccessCount, totalCount);
                        int messageType = finalSuccessCount == 0 ? JOptionPane.ERROR_MESSAGE : JOptionPane.WARNING_MESSAGE;
                        JOptionPane.showMessageDialog(MainWindow.this, message, "Open Location Results", messageType);
                    }
                    // If all succeeded, no need to show a message - the explorer windows speak for themselves
                });
                
                return null;
            }
            
            @Override
            protected void process(List<String> chunks) {
                for (String message : chunks) {
                    logger.info(message);
                }
            }
        };
        
        openWorker.execute();
    }

    private boolean openWorldLocationInExplorer(MinecraftWorld world) {
        try {
            String os = System.getProperty("os.name").toLowerCase();
            String worldPath = world.getWorldPath().toString();
            
            // Check if the path exists
            if (!Files.exists(world.getWorldPath())) {
                logger.error("World path does not exist: {}", worldPath);
                return false;
            }
            
            ProcessBuilder processBuilder;
            
            if (os.contains("win")) {
                // Windows - use cmd with start command for better reliability
                processBuilder = new ProcessBuilder("cmd", "/c", "start", "\"\"", "\"" + worldPath + "\"");
            } else if (os.contains("mac")) {
                // macOS - open in Finder
                processBuilder = new ProcessBuilder("open", worldPath);
            } else {
                // Linux - try various file managers
                processBuilder = new ProcessBuilder("xdg-open", worldPath);
            }
            
            Process process = processBuilder.start();
            
            // Wait for the process to complete or timeout
            boolean finished = process.waitFor(2, TimeUnit.SECONDS);
            
            boolean success;
            if (finished) {
                // Process completed - check exit code
                int exitCode = process.exitValue();
                success = (exitCode == 0);
                if (success) {
                    logger.info("Successfully opened world location: {}", worldPath);
                } else {
                    logger.error("Failed to open world location: {} (exit code: {})", worldPath, exitCode);
                }
            } else {
                // Process is still running after timeout - this is actually good for some file managers
                // that spawn and continue running. We'll assume success.
                logger.info("World location opened (process still running): {}", worldPath);
                success = true;
            }
            
            return success;
            
        } catch (Exception e) {
            logger.error("Error opening world location for: {}", world.getWorldName(), e);
            return false;
        }
    }

    private void updateAuthStatus() {
        boolean isAuthenticated = googleAuth.isAuthenticated();
        
        authStatusLabel.setText(isAuthenticated ? "Authenticated" : "Not authenticated");
        authStatusLabel.setForeground(isAuthenticated ? Color.GREEN : Color.RED);
        
        authenticateButton.setText(isAuthenticated ? "Disconnect" : "Authenticate");
        
        String userInfo = googleAuth.getUserInfo();
        userInfoLabel.setText(userInfo != null ? userInfo : "");
    }

    private class AuthenticateActionListener implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            if (googleAuth.isAuthenticated()) {
                // Disconnect
                int result = JOptionPane.showConfirmDialog(MainWindow.this,
                    "Are you sure you want to disconnect from Google Drive?",
                    "Confirm Disconnect",
                    JOptionPane.YES_NO_OPTION);
                    
                if (result == JOptionPane.YES_OPTION) {
                    googleAuth.revokeAuthentication();
                    updateAuthStatus();
                }
            } else {
                // Authenticate
                authenticateButton.setEnabled(false);
                authenticateButton.setText("Authenticating...");
                
                SwingWorker<Boolean, Void> authWorker = new SwingWorker<Boolean, Void>() {
                    @Override
                    protected Boolean doInBackground() throws Exception {
                        return googleAuth.authenticate();
                    }
                    
                    @Override
                    protected void done() {
                        try {
                            boolean success = get();
                            if (!success) {
                                JOptionPane.showMessageDialog(MainWindow.this,
                                    "Failed to authenticate with Google Drive. Please check your credentials.",
                                    "Authentication Failed",
                                    JOptionPane.ERROR_MESSAGE);
                            }
                        } catch (Exception ex) {
                            logger.error("Error during authentication", ex);
                            JOptionPane.showMessageDialog(MainWindow.this,
                                "An error occurred during authentication: " + ex.getMessage(),
                                "Authentication Error",
                                JOptionPane.ERROR_MESSAGE);
                        } finally {
                            authenticateButton.setEnabled(true);
                            updateAuthStatus();
                        }
                    }
                };
                
                authWorker.execute();
            }
        }
    }

    private static class CloudSaveListCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                     boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            
            if (value instanceof CloudSaveMetadata) {
                CloudSaveMetadata cloudSave = (CloudSaveMetadata) value;
                
                // Build the text with modpack information
                StringBuilder textBuilder = new StringBuilder();
                textBuilder.append("<html><b>").append(cloudSave.getWorldName()).append("</b>");
                
                if (cloudSave.getLauncherType() != null) {
                    textBuilder.append("<br><small>").append(cloudSave.getLauncherType().getDisplayName());
                    if (cloudSave.getModpackName() != null) {
                        textBuilder.append(" - ").append(cloudSave.getModpackName());
                        if (cloudSave.getModpackVersion() != null) {
                            textBuilder.append(" ").append(cloudSave.getModpackVersion());
                        }
                    }
                    if (cloudSave.getMinecraftVersion() != null) {
                        textBuilder.append(" (MC: ").append(cloudSave.getMinecraftVersion()).append(")");
                    }
                    textBuilder.append("</small>");
                }
                
                textBuilder.append("<br><small>").append(cloudSave.getFormattedSize())
                          .append(" - Uploaded: ").append(cloudSave.getUploadDate().toLocalDate().toString())
                          .append("</small></html>");
                
                setText(textBuilder.toString());
                
                // Set the icon from base64 data
                if (cloudSave.getIconBase64() != null && !cloudSave.getIconBase64().isEmpty()) {
                    try {
                        byte[] imageData = java.util.Base64.getDecoder().decode(cloudSave.getIconBase64());
                        ImageIcon icon = new ImageIcon(imageData);
                        // Scale icon to appropriate size
                        Image scaledImage = icon.getImage().getScaledInstance(48, 48, Image.SCALE_SMOOTH);
                        setIcon(new ImageIcon(scaledImage));
                    } catch (Exception e) {
                        // If decoding fails, use default icon
                        setIcon(createDefaultWorldIcon());
                    }
                } else {
                    // Use default icon if no custom icon available
                    setIcon(createDefaultWorldIcon());
                }
            }
            
            return this;
        }
        
        private ImageIcon createDefaultWorldIcon() {
            // Create a simple default world icon
            BufferedImage image = new BufferedImage(48, 48, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = image.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            
            // Blue gradient background
            GradientPaint gradient = new GradientPaint(0, 0, new Color(135, 206, 250), 
                                                     0, 48, new Color(70, 130, 180));
            g2d.setPaint(gradient);
            g2d.fillRect(0, 0, 48, 48);
            
            // White "world" icon in center
            g2d.setColor(Color.WHITE);
            g2d.setFont(new Font("SansSerif", Font.BOLD, 20));
            FontMetrics fm = g2d.getFontMetrics();
            String text = "W";
            int x = (48 - fm.stringWidth(text)) / 2;
            int y = (48 + fm.getAscent() - fm.getDescent()) / 2;
            g2d.drawString(text, x, y);
            
            g2d.dispose();
            return new ImageIcon(image);
        }
    }

    private static class WorldListCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                     boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            
            if (value instanceof MinecraftWorld) {
                MinecraftWorld world = (MinecraftWorld) value;
                setText(String.format("<html><b>%s</b><br><small>%s - Last played: %s</small></html>",
                    world.getWorldName(),
                    world.getFormattedSize(),
                    world.getLastPlayed().toLocalDate().toString()));
            }
            
            return this;
        }
    }

    /**
     * Configures the application for the current platform
     */
    private void configureForPlatform() {
        String osName = System.getProperty("os.name").toLowerCase();
        
        if (osName.contains("mac")) {
            // macOS specific configurations
            System.setProperty("apple.laf.useScreenMenuBar", "true");
            System.setProperty("com.apple.mrj.application.apple.menu.about.name", "Minecraft Cloud Save");
            System.setProperty("apple.awt.application.name", "Minecraft Cloud Save");
            
            // Modern macOS appearance
            System.setProperty("apple.awt.application.appearance", "NSAppearanceNameDarkAqua");
            System.setProperty("apple.awt.application.appearance", "NSAppearanceNameAqua");
            
            // Enable full screen mode on macOS
            try {
                Class<?> fullScreenUtilities = Class.forName("com.apple.eawt.FullScreenUtilities");
                java.lang.reflect.Method setWindowCanFullScreen = fullScreenUtilities.getMethod(
                    "setWindowCanFullScreen", java.awt.Window.class, Boolean.TYPE);
                setWindowCanFullScreen.invoke(null, this, true);
                logger.info("Enabled macOS full screen support");
            } catch (Exception e) {
                // Ignore if not available
                logger.debug("macOS full screen support not available");
            }
            
            // Apply macOS-specific UI enhancements
            try {
                UIManager.put("Button.defaultButtonFollowsFocus", Boolean.FALSE);
                UIManager.put("TabbedPane.contentBorderInsets", new java.awt.Insets(8, 8, 8, 8));
                UIManager.put("TabbedPane.tabAreaInsets", new java.awt.Insets(4, 4, 0, 4));
                UIManager.put("TabbedPane.selectedTabPadInsets", new java.awt.Insets(2, 2, 2, 2));
                UIManager.put("ComboBox.background", UIManager.getColor("control"));
                UIManager.put("ComboBox.selectionBackground", UIManager.getColor("textHighlight"));
                UIManager.put("List.selectionBackground", UIManager.getColor("textHighlight"));
                UIManager.put("List.selectionForeground", UIManager.getColor("textHighlightText"));
                logger.info("Applied macOS-specific UI enhancements");
            } catch (Exception e) {
                logger.debug("macOS UI enhancements not applied: {}", e.getMessage());
            }
            
        } else if (osName.contains("win")) {
            // Windows specific configurations
            try {
                // Set Windows-specific UI properties
                UIManager.put("Button.defaultButtonFollowsFocus", Boolean.TRUE);
                UIManager.put("TabbedPane.contentBorderInsets", new java.awt.Insets(4, 4, 4, 4));
                logger.info("Applied Windows-specific UI enhancements");
            } catch (Exception e) {
                logger.debug("Windows UI enhancements not applied: {}", e.getMessage());
            }
            
        } else {
            // Linux/Unix specific configurations
            try {
                // Set consistent font rendering
                System.setProperty("awt.useSystemAAFontSettings", "on");
                System.setProperty("swing.aatext", "true");
                logger.info("Applied Linux-specific UI enhancements");
            } catch (Exception e) {
                logger.debug("Linux UI enhancements not applied: {}", e.getMessage());
            }
        }
        
        // Universal enhancements
        try {
            // Enable high-DPI support
            System.setProperty("sun.java2d.uiScale.enabled", "true");
            System.setProperty("sun.java2d.win.uiScaleX", "1.0");
            System.setProperty("sun.java2d.win.uiScaleY", "1.0");
        } catch (Exception e) {
            // Ignore if not supported
        }
    }

    /**
     * Creates a simple default icon for the application
     * @return A simple generated icon
     */
    private java.awt.Image createDefaultIcon() {
        // Create a simple 32x32 icon
        java.awt.image.BufferedImage icon = new java.awt.image.BufferedImage(32, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g2d = icon.createGraphics();
        
        // Enable anti-aliasing
        g2d.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        
        // Draw a simple Minecraft-inspired icon
        // Background - grass green
        g2d.setColor(new Color(102, 153, 51));
        g2d.fillRect(0, 0, 32, 32);
        
        // Add a cloud shape for "Cloud Save"
        g2d.setColor(Color.WHITE);
        g2d.fillOval(6, 8, 12, 8);
        g2d.fillOval(10, 6, 12, 8);
        g2d.fillOval(14, 8, 12, 8);
        
        // Add a simple border
        g2d.setColor(Color.DARK_GRAY);
        g2d.setStroke(new java.awt.BasicStroke(1));
        g2d.drawRect(0, 0, 31, 31);
        
        g2d.dispose();
        return icon;
    }
}
