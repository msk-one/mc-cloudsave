# Minecraft Cloud Save

A Java 1.8 application for synchronizing Minecraft worlds/saves to Google Drive across multiple devices and launcher installations.

## Features

- **Multi-launcher Support**: Detects and works with:
  - Vanilla Minecraft Launcher
  - CurseForge Launcher  
  - Prism Launcher
- **World Management**: Browse, inspect, and manage your Minecraft worlds
- **Cloud Sync**: Upload worlds to Google Drive and download them on other devices
- **Cross-platform**: Supports Windows, macOS, and Linux

## Prerequisites

- Java 1.8 or higher
- Maven 3.6+
- Google Account with Drive API access

## Setup

### 1. Clone and Build
```bash
git clone <repository-url>
cd mc-cloudsave
mvn clean compile
```

### 2. Google Drive API Setup

1. Go to the [Google Cloud Console](https://console.cloud.google.com/)
2. Create a new project or select existing one
3. Enable the Google Drive API
4. Create credentials (OAuth 2.0 Client ID) for a Desktop application
5. Download the credentials JSON file
6. Copy the contents to `src/main/resources/credentials.json`

### 3. Run the Application
```bash
mvn exec:java -Dexec.mainClass="com.mccloudsave.MinecraftCloudSaveApp"
```

Or build the executable JAR:
```bash
mvn package
java -jar target/mc-cloudsave-1.0.0-jar-with-dependencies.jar
```

## Usage

### First Time Setup
1. Launch the application
2. Go to the **Settings** tab
3. Click **Authenticate** to connect to Google Drive
4. Follow the browser authentication flow
5. Grant the necessary permissions

### Uploading Worlds
1. Go to the **Local Worlds** tab
2. Select your Minecraft launcher from the dropdown
3. Choose a world from the list
4. Click **Upload to Cloud**

### Downloading Worlds
1. Go to the **Cloud Saves** tab
2. Browse your uploaded worlds
3. Select a world and click **Download**
4. Choose the destination launcher/instance

## Project Structure

```
src/main/java/com/mccloudsave/
├── MinecraftCloudSaveApp.java          # Main application entry point
├── auth/
│   └── GoogleDriveAuth.java            # Google Drive authentication
├── launcher/
│   ├── LauncherType.java               # Launcher enumeration
│   ├── LauncherInstallation.java       # Launcher installation data
│   └── LauncherDetector.java           # Launcher detection service
├── world/
│   ├── MinecraftWorld.java             # World data model
│   └── WorldScanner.java               # World scanning service
├── cloud/
│   └── CloudSaveManager.java           # Cloud upload/download manager
├── ui/
│   └── MainWindow.java                 # Main application window
└── util/
    └── CompressionUtils.java           # ZIP compression utilities
```

## Configuration

The application stores configuration and authentication tokens in:
- **Windows**: `%APPDATA%/mc-cloudsave/`
- **macOS**: `~/Library/Application Support/mc-cloudsave/`
- **Linux**: `~/.config/mc-cloudsave/`

## Supported Launcher Paths

### Windows
- **Vanilla**: `%APPDATA%/.minecraft`
- **CurseForge**: `%USERPROFILE%/Documents/Curse/Minecraft` or `%USERPROFILE%/curseforge/minecraft`
- **Prism**: `%APPDATA%/PrismLauncher`

### macOS
- **Vanilla**: `~/Library/Application Support/minecraft`
- **CurseForge**: `~/Library/Application Support/curseforge/minecraft`
- **Prism**: `~/Library/Application Support/PrismLauncher`

### Linux
- **Vanilla**: `~/.minecraft`
- **CurseForge**: `~/.local/share/curseforge/minecraft`
- **Prism**: `~/.local/share/PrismLauncher`

## Troubleshooting

### Authentication Issues
- Ensure `credentials.json` is properly configured
- Check that the Google Drive API is enabled
- Verify OAuth consent screen is configured

### Launcher Not Detected
- Check that your launcher is installed in the standard location
- Try the "Refresh" button in the Local Worlds tab
- Check the application logs for detection errors

### World Upload/Download Failures
- Verify you're authenticated with Google Drive
- Check your internet connection
- Ensure you have sufficient Drive storage space

## Development

### Building from Source
```bash
mvn clean compile
mvn test
mvn package
```

### Adding New Launcher Support
1. Add launcher type to `LauncherType.java`
2. Implement detection logic in `LauncherDetector.java`
3. Add world scanning support in `WorldScanner.java`

## License

This project is licensed under the MIT License - see the LICENSE file for details.

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests if applicable
5. Submit a pull request

## Disclaimer

This application is not affiliated with Mojang Studios or Microsoft. Minecraft is a trademark of Mojang Studios.
