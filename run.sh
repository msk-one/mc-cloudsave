#!/bin/bash

# Minecraft Cloud Save - macOS/Linux Launcher
# This script launches the Minecraft Cloud Save application

echo "Starting Minecraft Cloud Save..."

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Check if Java is installed
if ! command -v java &> /dev/null; then
    echo -e "${RED}ERROR: Java is not installed or not in PATH${NC}"
    echo -e "${YELLOW}Please install Java from https://adoptium.net/${NC}"
    echo "On macOS: brew install openjdk@11"
    echo "On Ubuntu/Debian: sudo apt install openjdk-11-jre"
    echo "On CentOS/RHEL: sudo yum install java-11-openjdk"
    exit 1
fi

# Display Java version
JAVA_VERSION=$(java -version 2>&1 | head -n 1)
echo -e "${GREEN}Java found: $JAVA_VERSION${NC}"

# Find the JAR file
JAR_FILE="mc-cloudsave-1.0.0.jar"
if [ ! -f "$JAR_FILE" ]; then
    echo -e "${RED}ERROR: $JAR_FILE not found in current directory${NC}"
    echo "Please ensure the JAR file is in the same folder as this script"
    exit 1
fi

# Launch the application
echo "Launching application..."
java -jar "$JAR_FILE"

# Check exit code
EXIT_CODE=$?
if [ $EXIT_CODE -ne 0 ]; then
    echo -e "${RED}Application exited with error code $EXIT_CODE${NC}"
    exit $EXIT_CODE
fi

echo -e "${GREEN}Application finished successfully${NC}"
