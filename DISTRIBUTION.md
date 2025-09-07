# Minecraft Cloud Save - Distribution Guide

This guide covers how to distribute the Minecraft Cloud Save application to end users.

## 📦 Available Distribution Methods

### 1. **Executable JAR Distribution** (Recommended for now)
The simplest method that works on all platforms with Java installed.

**What you need:**
- The shaded JAR file: `target/mc-cloudsave-1.0.0.jar` (includes all dependencies)
- Java 8+ installed on target machine

**Distribution:**
```bash
# After building with Maven
mvn clean package -DskipTests

# The distributable file is:
target/mc-cloudsave-1.0.0.jar
```

**User Instructions:**
1. Download and install Java 8+ from https://adoptium.net/
2. Download `mc-cloudsave-1.0.0.jar`
3. Double-click the JAR file, or run: `java -jar mc-cloudsave-1.0.0.jar`

### 2. **Native Installers** (Requires JDK 14+ for building)
Creates platform-specific installers (.exe, .dmg, .deb) that bundle Java runtime.

**Prerequisites for building:**
- JDK 17+ (recommended)
- Platform-specific tools:
  - **Windows**: WiX Toolset (for .exe)
  - **macOS**: Xcode Command Line Tools (for .dmg)
  - **Linux**: fakeroot package (for .deb)

**Build Commands:**
```bash
# Windows
.\build-windows.ps1

# macOS/Linux
./build.sh

# Cross-platform
./build.sh --platform windows
./build.sh --platform macos
./build.sh --platform linux
```

## 🚀 Quick Distribution Package

To quickly create a distribution package for users without native installers:

### Simple ZIP Distribution

Create a simple ZIP package with the JAR and instructions:

```bash
# Build the application
mvn clean package -DskipTests

# Create distribution directory
mkdir -p dist

# Copy JAR
cp target/mc-cloudsave-1.0.0.jar dist/

# Create launcher scripts
```

Let me create the launcher scripts and package this properly.

## 📁 Distribution Package Contents

A complete distribution package should include:

```
minecraft-cloud-save-v1.0.0/
├── mc-cloudsave-1.0.0.jar          # Main application
├── run.bat                         # Windows launcher
├── run.sh                          # macOS/Linux launcher
├── README.txt                      # User instructions
├── SETUP.txt                       # Setup guide
└── credentials.json.template       # Google Drive credentials template
```

## 🔧 System Requirements

### Minimum Requirements
- **Operating System**: Windows 10, macOS 10.14, or Linux (Ubuntu 18.04+)
- **Java**: Java 8 or later
- **Memory**: 512MB RAM
- **Storage**: 50MB free space
- **Network**: Internet connection for Google Drive sync

### Recommended Requirements
- **Java**: Java 11 or later
- **Memory**: 1GB RAM
- **Storage**: 100MB free space

## 📋 User Setup Instructions

### First-Time Setup
1. **Install Java** (if not already installed)
   - Download from: https://adoptium.net/
   - Choose "JRE" or "JDK" version 11 or later

2. **Download Application**
   - Download the application ZIP package
   - Extract to desired location

3. **Set up Google Drive Integration**
   - Follow instructions in SETUP.txt
   - Add your Google Drive credentials

4. **Run Application**
   - **Windows**: Double-click `run.bat` or the JAR file
   - **macOS/Linux**: Double-click `run.sh` or run in terminal

### Troubleshooting
- **"Java not found"**: Install Java from https://adoptium.net/
- **"Cannot open JAR"**: Right-click → Open with → Java Platform SE Binary
- **Authentication issues**: Check credentials.json setup
- **Permission errors**: Run as administrator (Windows) or with sudo (Linux/macOS)

## 🔄 Update Instructions

To update to a new version:
1. Download the new version
2. Replace the old JAR file with the new one
3. Keep your `credentials.json` file
4. Your world saves and authentication are preserved

## 💡 Distribution Tips

### For Developers
- Always test the distribution package on a clean machine
- Include clear setup instructions
- Consider creating installation videos/screenshots
- Test on multiple Java versions (8, 11, 17)

### For End Users
- Keep the application in a dedicated folder
- Don't delete the `tokens/` directory (contains authentication)
- Backup your `credentials.json` file
- Regular backups are still recommended even with cloud sync

## 🌐 Platform-Specific Notes

### Windows
- The JAR should open with Java automatically
- If not, install Java and set file associations
- Windows Defender may flag the application initially

### macOS
- May need to allow the application in Security & Privacy settings
- Use `chmod +x run.sh` to make the launcher executable
- Consider code signing for easier distribution

### Linux
- Ensure Java is installed via package manager
- Different distributions may have different Java packages
- AppImage format could be considered for future releases
