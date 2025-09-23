# Minecraft Cloud Save - Build System

This document describes the modern, unified build and deployment system for Minecraft Cloud Save.

## Quick Start

### Prerequisites
- **Java 8+** installed and in PATH
- **Apache Maven 3.6+** installed and in PATH

### Building the Application

**Windows:**
```bat
.\build.bat
```

**macOS/Linux:**
```bash
./build.sh
```

Both scripts will:
1. ✅ Verify prerequisites (Java & Maven)
2. 🧪 Run the complete test suite (124 tests)
3. 📦 Build the fat JAR with all dependencies
4. 📁 Create distribution in `dist/` folder

## Distribution Structure

After building, the `dist/` folder contains:
```
dist/
├── mc-cloudsave-1.0.0.jar    # Main application (all dependencies included)
├── launch.bat                # Windows launcher script
├── launch.sh                 # macOS/Linux launcher script
└── README.txt                # User instructions
```

## Running the Application

**From Distribution:**
- **Windows**: Double-click `dist/launch.bat`
- **macOS/Linux**: Run `./dist/launch.sh` in Terminal

**Direct JAR:**
```bash
java -Xmx1G -jar dist/mc-cloudsave-1.0.0.jar
```

## Release Packaging

To create platform-specific release packages:
```bat
.\create-release.bat
```

This creates ZIP packages in the `release/` folder:
- `minecraft-cloud-save-v1.0.0-windows.zip`
- `minecraft-cloud-save-v1.0.0-macos.zip`
- `minecraft-cloud-save-v1.0.0-linux.zip`
- `minecraft-cloud-save-v1.0.0-universal.zip`

## GitHub Actions CI/CD

The project includes automated CI/CD pipelines:

- **On Push/PR**: Builds, tests, and creates artifacts
- **On Release**: Creates platform-specific packages and attaches to GitHub release

## Testing

**Run All Tests:**
```bash
mvn test
```

**Run Specific Test Class:**
```bash
mvn test -Dtest=CloudSaveManagerTest
```

**Skip Tests During Build:**
```bash
mvn package -DskipTests
```

## Maven Goals

- `mvn clean` - Clean build artifacts
- `mvn compile` - Compile main sources
- `mvn test` - Run test suite
- `mvn package` - Create JAR with dependencies
- `mvn clean package` - Full clean build

## System Requirements

### Development
- Java 8+ JDK
- Apache Maven 3.6+
- Git (for version control)

### Runtime (End Users)
- Java 8+ JRE
- Internet connection (for Google Drive sync)
- Google Drive account

## File Naming Conventions

- **JAR File**: `mc-cloudsave-1.0.0.jar` (version-specific)
- **Launchers**: `launch.bat` / `launch.sh` (platform-specific)
- **Build Scripts**: `build.bat` / `build.sh` (simple, unified)
- **Release Script**: `create-release.bat` (comprehensive packaging)

## Architecture

- **Build Tool**: Apache Maven 3.x
- **Packaging**: Maven Shade Plugin (fat JAR)
- **Testing**: JUnit 4.13.2, Mockito 4.11.0
- **CI/CD**: GitHub Actions
- **Distribution**: Cross-platform ZIP/TAR.GZ packages

This unified system provides a professional, maintainable build process suitable for both development and production deployment.