#!/bin/bash

# Minecraft Cloud Save - macOS Build Script
# Builds macOS .dmg app bundle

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
        *)
            echo "Unknown option: $1"
            echo "Usage: $0 [--clean] [--with-tests]"
            exit 1
            ;;
    esac
done

echo -e "${GREEN}🚀 Building Minecraft Cloud Save for macOS...${NC}"

# Check prerequisites
echo -e "${BLUE}📋 Checking prerequisites...${NC}"

# Check if Maven is available
if ! command -v mvn &> /dev/null; then
    echo -e "${RED}❌ Error: Maven (mvn) is not found in PATH${NC}"
    echo -e "${YELLOW}Please install Apache Maven and add it to your PATH${NC}"
    echo -e "${YELLOW}Install via Homebrew: brew install maven${NC}"
    exit 1
fi

# Check if Java is available and version
if command -v java &> /dev/null; then
    JAVA_VERSION=$(java -version 2>&1 | head -n 1)
    echo -e "${GREEN}✅ Java found: $JAVA_VERSION${NC}"
else
    echo -e "${RED}❌ Error: Java is not found in PATH${NC}"
    echo -e "${YELLOW}Please install JDK 11+ and add it to your PATH${NC}"
    echo -e "${YELLOW}Install via Homebrew: brew install openjdk@17${NC}"
    exit 1
fi

# Check if jpackage is available (requires JDK 14+)
if ! command -v jpackage &> /dev/null; then
    echo -e "${RED}❌ Error: jpackage is not found in PATH${NC}"
    echo -e "${YELLOW}jpackage requires JDK 14 or later${NC}"
    echo -e "${YELLOW}Please install a recent JDK: brew install openjdk@17${NC}"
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

# Build macOS app bundle using jpackage
echo -e "${BLUE}📦 Creating macOS app bundle...${NC}"

JAR_NAME="mc-cloudsave-1.0.0.jar"
SHADED_JAR_NAME="mc-cloudsave-1.0.0-shaded.jar"

# Use shaded jar if it exists, otherwise use regular jar
JAR_TO_USE=$JAR_NAME
if [ -f "target/$SHADED_JAR_NAME" ]; then
    JAR_TO_USE=$SHADED_JAR_NAME
    echo -e "${YELLOW}Using shaded JAR: $JAR_TO_USE${NC}"
fi

# Create macOS .app bundle first
jpackage \
    --input target \
    --name "Minecraft Cloud Save" \
    --main-jar "$JAR_TO_USE" \
    --main-class com.mccloudsave.MinecraftCloudSaveApp \
    --type app-image \
    --dest target/dist \
    --app-version "1.0.0" \
    --vendor "MC Cloud Save" \
    --description "Minecraft world cloud backup and sync utility" \
    --copyright "Copyright 2024"

echo -e "${GREEN}✅ App bundle created${NC}"

# Create .dmg installer
echo -e "${BLUE}📦 Creating DMG installer...${NC}"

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

echo -e "${GREEN}✅ DMG installer created successfully!${NC}"

# Show results
echo -e "\n${GREEN}🎉 Build completed successfully!${NC}"
echo -e "${BLUE}📁 Output location: target/dist/${NC}"
ls -lh target/dist/ | tail -n +2 | while read line; do
    echo -e "   📄 $line"
done

echo -e "\n${GREEN}🚀 Ready for distribution!${NC}"
echo -e "${YELLOW}The .dmg installer can be distributed to macOS users${NC}"
echo -e "${YELLOW}The .app bundle is in target/dist/ for direct use${NC}"
