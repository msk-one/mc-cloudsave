package com.mccloudsave.ui;

import com.mccloudsave.cloud.CloudSaveMetadata;
import com.mccloudsave.world.MinecraftWorld;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;

/**
 * Panel that displays detailed information about a selected Minecraft world
 */
public class WorldInfoPanel extends JPanel {
    private static final Logger logger = LoggerFactory.getLogger(WorldInfoPanel.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");
    private static final int THUMBNAIL_SIZE = 128;
    
    private JLabel worldIconLabel;
    private JLabel worldNameLabel;
    private JLabel worldSizeLabel;
    private JLabel gameModeLabel;
    private JLabel minecraftVersionLabel;
    private JLabel lastPlayedLabel;
    private JLabel creationDateLabel;
    private JLabel hardcoreLabel;
    private JLabel cheatsLabel;
    private JLabel worldPathLabel;
    
    private MinecraftWorld currentWorld;

    public WorldInfoPanel() {
        initializeComponents();
        setupLayout();
        showEmptyState();
    }

    private void initializeComponents() {
        setPreferredSize(new Dimension(300, 600));
        setBorder(new EmptyBorder(10, 10, 10, 10));
        setBackground(Color.WHITE);

        // Create all labels
        worldIconLabel = new JLabel();
        worldIconLabel.setHorizontalAlignment(SwingConstants.CENTER);
        worldIconLabel.setPreferredSize(new Dimension(THUMBNAIL_SIZE, THUMBNAIL_SIZE));
        worldIconLabel.setBorder(BorderFactory.createLoweredBevelBorder());

        worldNameLabel = new JLabel();
        worldNameLabel.setFont(worldNameLabel.getFont().deriveFont(Font.BOLD, 16f));

        worldSizeLabel = new JLabel();
        gameModeLabel = new JLabel();
        minecraftVersionLabel = new JLabel();
        lastPlayedLabel = new JLabel();
        creationDateLabel = new JLabel();
        hardcoreLabel = new JLabel();
        cheatsLabel = new JLabel();
        worldPathLabel = new JLabel();
        worldPathLabel.setFont(worldPathLabel.getFont().deriveFont(Font.ITALIC, 11f));
    }

    private void setupLayout() {
        setLayout(new BorderLayout());

        // Top section - Icon and name
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(worldIconLabel, BorderLayout.CENTER);
        
        JPanel namePanel = new JPanel();
        namePanel.add(worldNameLabel);
        topPanel.add(namePanel, BorderLayout.SOUTH);
        topPanel.setBorder(new EmptyBorder(0, 0, 20, 0));

        // Middle section - Details
        JPanel detailsPanel = new JPanel();
        detailsPanel.setLayout(new BoxLayout(detailsPanel, BoxLayout.Y_AXIS));
        detailsPanel.setBackground(Color.WHITE);

        addDetailRow(detailsPanel, "Size:", worldSizeLabel);
        addDetailRow(detailsPanel, "Game Mode:", gameModeLabel);
        addDetailRow(detailsPanel, "Version:", minecraftVersionLabel);
        addSeparator(detailsPanel);
        addDetailRow(detailsPanel, "Last Played:", lastPlayedLabel);
        addDetailRow(detailsPanel, "Created:", creationDateLabel);
        addSeparator(detailsPanel);
        addDetailRow(detailsPanel, "Hardcore:", hardcoreLabel);
        addDetailRow(detailsPanel, "Cheats:", cheatsLabel);

        JScrollPane detailsScroll = new JScrollPane(detailsPanel);
        detailsScroll.setBorder(null);
        detailsScroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        detailsScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

        // Bottom section - Path
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setBorder(new EmptyBorder(10, 0, 0, 0));
        bottomPanel.add(new JLabel("Path:"), BorderLayout.NORTH);
        bottomPanel.add(worldPathLabel, BorderLayout.CENTER);

        add(topPanel, BorderLayout.NORTH);
        add(detailsScroll, BorderLayout.CENTER);
        add(bottomPanel, BorderLayout.SOUTH);
    }

    private void addDetailRow(JPanel parent, String label, JLabel valueLabel) {
        JPanel rowPanel = new JPanel(new BorderLayout());
        rowPanel.setBackground(Color.WHITE);
        rowPanel.setBorder(new EmptyBorder(2, 0, 2, 0));

        JLabel labelComponent = new JLabel(label);
        labelComponent.setFont(labelComponent.getFont().deriveFont(Font.BOLD));
        labelComponent.setPreferredSize(new Dimension(80, labelComponent.getPreferredSize().height));

        rowPanel.add(labelComponent, BorderLayout.WEST);
        rowPanel.add(valueLabel, BorderLayout.CENTER);

        parent.add(rowPanel);
    }

    private void addSeparator(JPanel parent) {
        parent.add(Box.createVerticalStrut(8));
        parent.add(new JSeparator());
        parent.add(Box.createVerticalStrut(8));
    }

    /**
     * Updates the panel to display information about the specified world
     */
    public void setWorld(MinecraftWorld world) {
        this.currentWorld = world;
        
        if (world == null) {
            showEmptyState();
            return;
        }

        updateWorldInfo(world);
        setVisible(true); // Show the panel when a world is selected
        revalidate();
        repaint();
    }

    /**
     * Updates the panel to display a special state for multiple selected worlds
     */
    public void setMultipleWorlds(int count) {
        this.currentWorld = null;
        showMultipleWorldsState(count);
        setVisible(true);
        revalidate();
        repaint();
    }

    /**
     * Updates the panel to display information about a cloud save
     */
    public void setCloudSave(CloudSaveMetadata cloudSave) {
        this.currentWorld = null;
        
        if (cloudSave == null) {
            showEmptyState();
            return;
        }

        updateCloudSaveInfo(cloudSave);
        setVisible(true);
        revalidate();
        repaint();
    }

    /**
     * Updates the panel to display a special state for multiple selected cloud saves
     */
    public void setMultipleCloudSaves(int count) {
        this.currentWorld = null;
        showMultipleCloudSavesState(count);
        setVisible(true);
        revalidate();
        repaint();
    }

    private void updateWorldInfo(MinecraftWorld world) {
        // Update basic info
        worldNameLabel.setText(world.getWorldName());
        worldSizeLabel.setText(world.getFormattedSize());
        gameModeLabel.setText(world.getGameMode());
        minecraftVersionLabel.setText(world.getMinecraftVersion());
        
        // Update dates
        if (world.getLastPlayed() != null) {
            lastPlayedLabel.setText(world.getLastPlayed().format(DATE_FORMATTER));
        } else {
            lastPlayedLabel.setText("Unknown");
        }
        
        if (world.getCreationDate() != null) {
            creationDateLabel.setText(world.getCreationDate().format(DATE_FORMATTER));
        } else {
            creationDateLabel.setText("Unknown");
        }

        // Update world-specific details
        hardcoreLabel.setText(world.isHardcore() ? "Yes" : "No");
        cheatsLabel.setText(world.isCheatsEnabled() ? "Enabled" : "Disabled");
        
        // Update path
        worldPathLabel.setText("<html><div style='width: 250px;'>" + world.getWorldPath().toString() + "</div></html>");

        // Update icon
        loadWorldIcon(world);
    }

    private void loadWorldIcon(MinecraftWorld world) {
        SwingWorker<ImageIcon, Void> iconLoader = new SwingWorker<ImageIcon, Void>() {
            @Override
            protected ImageIcon doInBackground() throws Exception {
                ImageIcon icon = loadWorldThumbnail(world.getWorldPath());
                if (icon == null) {
                    icon = createDefaultWorldIcon(world);
                }
                return icon;
            }

            @Override
            protected void done() {
                try {
                    ImageIcon icon = get();
                    worldIconLabel.setIcon(icon);
                } catch (Exception e) {
                    logger.debug("Failed to load world icon: {}", e.getMessage());
                    worldIconLabel.setIcon(createDefaultWorldIcon(world));
                }
            }
        };
        
        iconLoader.execute();
    }

    private ImageIcon loadWorldThumbnail(Path worldPath) {
        try {
            Path iconPath = worldPath.resolve("icon.png");
            if (Files.exists(iconPath)) {
                BufferedImage image = ImageIO.read(iconPath.toFile());
                if (image != null) {
                    Image scaledImage = image.getScaledInstance(THUMBNAIL_SIZE, THUMBNAIL_SIZE, Image.SCALE_SMOOTH);
                    return new ImageIcon(scaledImage);
                }
            }
        } catch (Exception e) {
            logger.debug("Could not load world thumbnail from icon.png: {}", e.getMessage());
        }
        return null;
    }

    private ImageIcon createDefaultWorldIcon(MinecraftWorld world) {
        BufferedImage image = new BufferedImage(THUMBNAIL_SIZE, THUMBNAIL_SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        
        // Enable anti-aliasing
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        // Create gradient background based on game mode
        Color color1, color2;
        if ("Creative".equalsIgnoreCase(world.getGameMode())) {
            color1 = new Color(135, 206, 250); // Light sky blue
            color2 = new Color(70, 130, 180);  // Steel blue
        } else if ("Hardcore".equalsIgnoreCase(world.getGameMode()) || world.isHardcore()) {
            color1 = new Color(220, 20, 60);   // Crimson
            color2 = new Color(139, 0, 0);     // Dark red
        } else {
            color1 = new Color(144, 238, 144); // Light green
            color2 = new Color(34, 139, 34);   // Forest green
        }
        
        GradientPaint gradient = new GradientPaint(0, 0, color1, THUMBNAIL_SIZE, THUMBNAIL_SIZE, color2);
        g2d.setPaint(gradient);
        g2d.fillRect(0, 0, THUMBNAIL_SIZE, THUMBNAIL_SIZE);
        
        // Draw world name initial or icon
        g2d.setColor(Color.WHITE);
        g2d.setFont(new Font("SansSerif", Font.BOLD, 48));
        
        String initial = world.getWorldName().substring(0, 1).toUpperCase();
        FontMetrics fm = g2d.getFontMetrics();
        int x = (THUMBNAIL_SIZE - fm.stringWidth(initial)) / 2;
        int y = (THUMBNAIL_SIZE - fm.getHeight()) / 2 + fm.getAscent();
        g2d.drawString(initial, x, y);
        
        // Draw border
        g2d.setColor(Color.DARK_GRAY);
        g2d.setStroke(new BasicStroke(2));
        g2d.drawRect(0, 0, THUMBNAIL_SIZE - 1, THUMBNAIL_SIZE - 1);
        
        g2d.dispose();
        return new ImageIcon(image);
    }

    private void showEmptyState() {
        worldNameLabel.setText("No world selected");
        worldSizeLabel.setText("-");
        gameModeLabel.setText("-");
        minecraftVersionLabel.setText("-");
        lastPlayedLabel.setText("-");
        creationDateLabel.setText("-");
        hardcoreLabel.setText("-");
        cheatsLabel.setText("-");
        worldPathLabel.setText("");
        worldIconLabel.setIcon(null);
        // Keep the panel visible but show empty state
    }

    private void updateCloudSaveInfo(CloudSaveMetadata cloudSave) {
        // Update basic info
        worldNameLabel.setText(cloudSave.getWorldName());
        worldSizeLabel.setText(cloudSave.getFormattedSize());
        gameModeLabel.setText("Cloud Save");
        minecraftVersionLabel.setText("Unknown");
        
        // Update dates - cloud saves only have upload date
        lastPlayedLabel.setText("Unknown");
        if (cloudSave.getUploadDate() != null) {
            creationDateLabel.setText(cloudSave.getUploadDate().format(DATE_FORMATTER));
        } else {
            creationDateLabel.setText("Unknown");
        }

        // Update cloud save specific details
        hardcoreLabel.setText("Unknown");
        cheatsLabel.setText("Unknown");
        
        // Update path to show it's a cloud save
        worldPathLabel.setText("<html><div style='width: 250px;'><i>Stored in Google Drive (MCS_worlds folder)</i></div></html>");

        // Use cloud save icon
        worldIconLabel.setIcon(createCloudSaveIcon());
    }

    private void showMultipleWorldsState(int count) {
        worldNameLabel.setText("Multiple worlds selected");
        worldSizeLabel.setText(count + " worlds");
        gameModeLabel.setText("Various");
        minecraftVersionLabel.setText("Various");
        lastPlayedLabel.setText("Various");
        creationDateLabel.setText("Various");
        hardcoreLabel.setText("Various");
        cheatsLabel.setText("Various");
        worldPathLabel.setText("<html><i>Use buttons below to perform operations on selected worlds</i></html>");
        worldIconLabel.setIcon(createMultipleWorldsIcon());
    }

    private void showMultipleCloudSavesState(int count) {
        worldNameLabel.setText("Multiple cloud saves selected");
        worldSizeLabel.setText(count + " cloud saves");
        gameModeLabel.setText("Various");
        minecraftVersionLabel.setText("Various");
        lastPlayedLabel.setText("Various");
        creationDateLabel.setText("Various");
        hardcoreLabel.setText("Various");
        cheatsLabel.setText("Various");
        worldPathLabel.setText("<html><i>Use buttons below to perform operations on selected cloud saves</i></html>");
        worldIconLabel.setIcon(createMultipleWorldsIcon());
    }

    private ImageIcon createMultipleWorldsIcon() {
        BufferedImage image = new BufferedImage(THUMBNAIL_SIZE, THUMBNAIL_SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        
        // Enable anti-aliasing
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        // Create gradient background
        Color color1 = new Color(150, 150, 150); // Light gray
        Color color2 = new Color(100, 100, 100); // Dark gray
        
        GradientPaint gradient = new GradientPaint(0, 0, color1, THUMBNAIL_SIZE, THUMBNAIL_SIZE, color2);
        g2d.setPaint(gradient);
        g2d.fillRect(0, 0, THUMBNAIL_SIZE, THUMBNAIL_SIZE);
        
        // Draw multiple overlapping rectangles to represent multiple worlds
        g2d.setColor(Color.WHITE);
        g2d.setStroke(new BasicStroke(2));
        
        // Draw 3 overlapping rectangles
        int rectSize = THUMBNAIL_SIZE / 3;
        int offset = 15;
        
        g2d.drawRect(offset, offset, rectSize, rectSize);
        g2d.drawRect(offset + 15, offset + 15, rectSize, rectSize);
        g2d.drawRect(offset + 30, offset + 30, rectSize, rectSize);
        
        // Draw border
        g2d.setColor(Color.DARK_GRAY);
        g2d.setStroke(new BasicStroke(2));
        g2d.drawRect(0, 0, THUMBNAIL_SIZE - 1, THUMBNAIL_SIZE - 1);
        
        g2d.dispose();
        return new ImageIcon(image);
    }

    private ImageIcon createCloudSaveIcon() {
        BufferedImage image = new BufferedImage(THUMBNAIL_SIZE, THUMBNAIL_SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        
        // Enable anti-aliasing
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        
        // Create gradient background for cloud
        Color color1 = new Color(135, 206, 250); // Light sky blue
        Color color2 = new Color(25, 25, 112);   // Midnight blue
        
        GradientPaint gradient = new GradientPaint(0, 0, color1, THUMBNAIL_SIZE, THUMBNAIL_SIZE, color2);
        g2d.setPaint(gradient);
        g2d.fillRect(0, 0, THUMBNAIL_SIZE, THUMBNAIL_SIZE);
        
        // Draw cloud shape
        g2d.setColor(Color.WHITE);
        
        // Main cloud body (ellipses)
        g2d.fillOval(15, 50, 40, 25);
        g2d.fillOval(30, 45, 50, 30);
        g2d.fillOval(45, 50, 40, 25);
        g2d.fillOval(25, 55, 60, 20);
        
        // Add "C" for Cloud in the center
        g2d.setColor(new Color(25, 25, 112));
        g2d.setFont(new Font("SansSerif", Font.BOLD, 32));
        FontMetrics fm = g2d.getFontMetrics();
        String text = "C";
        int x = (THUMBNAIL_SIZE - fm.stringWidth(text)) / 2;
        int y = (THUMBNAIL_SIZE - fm.getHeight()) / 2 + fm.getAscent();
        g2d.drawString(text, x, y);
        
        // Draw border
        g2d.setColor(Color.DARK_GRAY);
        g2d.setStroke(new BasicStroke(2));
        g2d.drawRect(0, 0, THUMBNAIL_SIZE - 1, THUMBNAIL_SIZE - 1);
        
        g2d.dispose();
        return new ImageIcon(image);
    }

    /**
     * Returns the currently displayed world
     */
    public MinecraftWorld getCurrentWorld() {
        return currentWorld;
    }
}
