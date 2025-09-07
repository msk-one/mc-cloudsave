#!/bin/bash

# Minecraft Cloud Save - Universal Build Script
# Builds platform-specific installers based on current OS

set -e  # Exit on any error

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
BLUE='\033[0;34m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Default parameters
CLEAN=false
SKIP_TESTS=true
PLATFORM=""

# Parse command line arguments
while [[ $# -gt 0 ]]; do
    case $1 in
        --clean)
            CLEAN=true
            shift
            ;;
        --with-tests)
            SKIP_TESTS=false
            shift
            ;;
        --platform)
            PLATFORM="$2"
            shift 2
            ;;
        --help)
            echo "Minecraft Cloud Save Build Script"
            echo ""
            echo "Usage: $0 [options]"
            echo ""
            echo "Options:"
            echo "  --clean         Clean build artifacts before building"
            echo "  --with-tests    Run tests during build (default: skip)"
            echo "  --platform OS   Force specific platform (windows|macos|linux)"
            echo "  --help          Show this help message"
            echo ""
            echo "Examples:"
            echo "  $0                    # Build for current platform"
            echo "  $0 --clean           # Clean build for current platform"
            echo "  $0 --platform macos  # Force macOS build"
            exit 0
            ;;
        *)
            echo "Unknown option: $1"
            echo "Use --help for usage information"
            exit 1
            ;;
    esac
done

# Detect platform if not specified
if [ -z "$PLATFORM" ]; then
    case "$(uname -s)" in
        Darwin*)
            PLATFORM="macos"
            ;;
        MINGW*|CYGWIN*|MSYS*)
            PLATFORM="windows"
            ;;
        Linux*)
            PLATFORM="linux"
            ;;
        *)
            echo -e "${RED}❌ Unsupported platform: $(uname -s)${NC}"
            echo -e "${YELLOW}Supported platforms: macOS, Windows, Linux${NC}"
            exit 1
            ;;
    esac
fi

echo -e "${GREEN}🚀 Building Minecraft Cloud Save for $PLATFORM...${NC}"

# Check prerequisites
echo -e "${BLUE}📋 Checking prerequisites...${NC}"

# Check if Maven is available
if ! command -v mvn &> /dev/null; then
    echo -e "${RED}❌ Error: Maven (mvn) is not found in PATH${NC}"
    echo -e "${YELLOW}Please install Apache Maven and add it to your PATH${NC}"
    case $PLATFORM in
        macos)
            echo -e "${YELLOW}Install via Homebrew: brew install maven${NC}"
            ;;
        windows)
            echo -e "${YELLOW}Download from: https://maven.apache.org/download.cgi${NC}"
            ;;
        linux)
            echo -e "${YELLOW}Install via package manager: sudo apt install maven${NC}"
            ;;
    esac
    exit 1
fi

# Check if Java is available
if command -v java &> /dev/null; then
    JAVA_VERSION=$(java -version 2>&1 | head -n 1)
    echo -e "${GREEN}✅ Java found: $JAVA_VERSION${NC}"
else
    echo -e "${RED}❌ Error: Java is not found in PATH${NC}"
    echo -e "${YELLOW}Please install JDK 11+ and add it to your PATH${NC}"
    exit 1
fi

# Check if jpackage is available (requires JDK 14+)
if ! command -v jpackage &> /dev/null; then
    echo -e "${RED}❌ Error: jpackage is not found in PATH${NC}"
    echo -e "${YELLOW}jpackage requires JDK 14 or later${NC}"
    echo -e "${YELLOW}Please install a recent JDK (17+ recommended)${NC}"
    exit 1
fi

echo -e "${GREEN}✅ All prerequisites found${NC}"

# Clean if requested
if [ "$CLEAN" = true ]; then
    echo -e "${BLUE}🧹 Cleaning previous builds...${NC}"
    mvn clean
    rm -rf target/dist
fi

# Build the application
echo -e "${BLUE}🔨 Building application JAR...${NC}"
if [ "$SKIP_TESTS" = true ]; then
    mvn package -DskipTests
else
    mvn package
fi

echo -e "${GREEN}✅ JAR built successfully${NC}"

# Create distribution directory
echo -e "${BLUE}📁 Creating distribution directory...${NC}"
mkdir -p target/dist

# Platform-specific packaging
echo -e "${BLUE}📦 Creating platform-specific installer...${NC}"

JAR_NAME="mc-cloudsave-1.0.0.jar"
SHADED_JAR_NAME="mc-cloudsave-1.0.0-shaded.jar"

# Use shaded jar if it exists, otherwise use regular jar
JAR_TO_USE=$JAR_NAME
if [ -f "target/$SHADED_JAR_NAME" ]; then
    JAR_TO_USE=$SHADED_JAR_NAME
    echo -e "${YELLOW}Using shaded JAR: $JAR_TO_USE${NC}"
fi

case $PLATFORM in
    windows)
        # Create Windows .exe installer
        jpackage \
            --input target \
            --name "Minecraft Cloud Save" \
            --main-jar "$JAR_TO_USE" \
            --main-class com.mccloudsave.MinecraftCloudSaveApp \
            --type exe \
            --dest target/dist \
            --app-version "1.0.0" \
            --vendor "MC Cloud Save" \
            --description "Minecraft world cloud backup and sync utility" \
            --copyright "Copyright 2024" \
            --win-dir-chooser \
            --win-menu \
            --win-shortcut
        
        INSTALLER_TYPE=".exe installer"
        ;;
        
    macos)
        # Create macOS .dmg installer
        jpackage \
            --input target \
            --name "Minecraft Cloud Save" \
            --main-jar "$JAR_TO_USE" \
            --main-class com.mccloudsave.MinecraftCloudSaveApp \
            --type dmg \
            --dest target/dist \
            --app-version "1.0.0" \
            --vendor "MC Cloud Save" \
            --description "Minecraft world cloud backup and sync utility" \
            --copyright "Copyright 2024" \
            --mac-package-name "com.mccloudsave.MinecraftCloudSave"
        
        INSTALLER_TYPE=".dmg installer"
        ;;
        
    linux)
        # Create Linux .deb package
        jpackage \
            --input target \
            --name "minecraft-cloud-save" \
            --main-jar "$JAR_TO_USE" \
            --main-class com.mccloudsave.MinecraftCloudSaveApp \
            --type deb \
            --dest target/dist \
            --app-version "1.0.0" \
            --vendor "MC Cloud Save" \
            --description "Minecraft world cloud backup and sync utility" \
            --copyright "Copyright 2024" \
            --linux-package-name "minecraft-cloud-save" \
            --linux-deb-maintainer "mc-cloudsave@example.com"
        
        INSTALLER_TYPE=".deb package"
        ;;
esac

echo -e "${GREEN}✅ $INSTALLER_TYPE created successfully!${NC}"

# Show results
echo -e "\n${GREEN}🎉 Build completed successfully!${NC}"
echo -e "${BLUE}📁 Output location: target/dist/${NC}"
ls -lh target/dist/ 2>/dev/null | tail -n +2 | while read line; do
    echo -e "   📄 $line"
done || echo -e "   📄 (No files found - check build output above)"

echo -e "\n${GREEN}🚀 Ready for distribution!${NC}"
echo -e "${YELLOW}The $INSTALLER_TYPE can be distributed to $PLATFORM users${NC}"

# Platform-specific distribution notes
case $PLATFORM in
    windows)
        echo -e "${YELLOW}📝 Windows users can run the .exe installer to install the application${NC}"
        ;;
    macos)
        echo -e "${YELLOW}📝 macOS users can open the .dmg and drag the app to Applications${NC}"
        echo -e "${YELLOW}📝 The app bundle is also available in target/dist/ for direct use${NC}"
        ;;
    linux)
        echo -e "${YELLOW}📝 Linux users can install with: sudo dpkg -i filename.deb${NC}"
        ;;
esac
