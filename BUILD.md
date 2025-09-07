# Building Minecraft Cloud Save

This document describes how to build platform-specific installers for Minecraft Cloud Save.

## Prerequisites

Before building, ensure you have the following installed:

### Required for All Platforms
- **Java JDK 17+** (jpackage requires JDK 14+, but 17+ is recommended)
- **Apache Maven 3.6+**

### Platform-Specific Requirements

#### Windows
- Windows 10 or later
- **Wix Toolset** (for .exe installer creation)
  - Download from: https://wixtoolset.org/releases/
  - Or install via Chocolatey: `choco install wixtoolset`

#### macOS
- macOS 10.14 or later
- **Xcode Command Line Tools**: `xcode-select --install`

#### Linux
- Any modern Linux distribution
- **fakeroot** package: `sudo apt install fakeroot` (Ubuntu/Debian)

## Quick Start

### Windows
```powershell
# Build Windows .exe installer
.\build-windows.ps1

# Clean build
.\build-windows.ps1 -Clean

# Build with tests
.\build-windows.ps1 -Clean -SkipTests:$false
```

### macOS/Linux
```bash
# Build for current platform
./build.sh

# Clean build
./build.sh --clean

# Build with tests
./build.sh --clean --with-tests

# Build for specific platform
./build.sh --platform macos
./build.sh --platform linux
```

## Build Outputs

All build outputs are placed in `target/dist/`:

### Windows
- `Minecraft Cloud Save-1.0.0.exe` - Windows installer

### macOS
- `Minecraft Cloud Save-1.0.0.dmg` - macOS disk image installer
- `Minecraft Cloud Save.app/` - macOS application bundle

### Linux
- `minecraft-cloud-save-1.0.0.deb` - Debian package

## Manual Build Process

If you prefer to build manually:

1. **Build the JAR**:
   ```bash
   mvn clean package -DskipTests
   ```

2. **Create native installer**:
   ```bash
   # Windows
   jpackage --input target --name "Minecraft Cloud Save" --main-jar mc-cloudsave-1.0.0-shaded.jar --main-class com.mccloudsave.MinecraftCloudSaveApp --type exe --dest target/dist

   # macOS
   jpackage --input target --name "Minecraft Cloud Save" --main-jar mc-cloudsave-1.0.0-shaded.jar --main-class com.mccloudsave.MinecraftCloudSaveApp --type dmg --dest target/dist

   # Linux
   jpackage --input target --name "minecraft-cloud-save" --main-jar mc-cloudsave-1.0.0-shaded.jar --main-class com.mccloudsave.MinecraftCloudSaveApp --type deb --dest target/dist
   ```

## Troubleshooting

### Common Issues

#### "jpackage command not found"
- Ensure you're using JDK 14 or later
- Verify Java is in your PATH: `java -version`
- Verify jpackage is available: `jpackage --version`

#### Windows: "WiX Toolset not found"
- Install WiX Toolset from https://wixtoolset.org/releases/
- Ensure WiX is in your PATH after installation

#### macOS: "Developer cannot be verified"
- The app is not signed. Users need to right-click → Open instead of double-clicking
- For distribution, consider code signing with an Apple Developer certificate

#### Linux: "Package dependencies"
- The .deb package may require additional dependencies
- Install with: `sudo apt install -f` to resolve dependencies

### Build Environment

#### Checking Java Version
```bash
java -version
javac -version
jpackage --version
```

#### Required Java Version
```
openjdk 17.0.x or later
```

## Distribution

### Windows
- Distribute the `.exe` file
- Users can run the installer to install the application
- The app will be installed to `Program Files` and added to the Start Menu

### macOS
- Distribute the `.dmg` file
- Users can open the DMG and drag the app to Applications folder
- **Note**: The app is not signed, so users may need to override Gatekeeper

### Linux
- Distribute the `.deb` file (for Debian/Ubuntu systems)
- Users can install with: `sudo dpkg -i minecraft-cloud-save-1.0.0.deb`
- For other distributions, users can run the JAR directly: `java -jar mc-cloudsave-1.0.0-shaded.jar`

## Development Builds

For development and testing:

```bash
# Quick JAR build (no installer)
mvn clean package -DskipTests

# Run directly
java -jar target/mc-cloudsave-1.0.0-shaded.jar

# Or use Maven exec plugin
mvn exec:java -Dexec.mainClass="com.mccloudsave.MinecraftCloudSaveApp"
```

## Cross-Platform Building

You can build for other platforms using the universal build script:

```bash
# On any platform, build for macOS
./build.sh --platform macos

# Build for Linux
./build.sh --platform linux

# Build for Windows (requires Windows or Wine)
./build.sh --platform windows
```

**Note**: Some platform-specific features (like Windows shortcuts) may not work when cross-building.
