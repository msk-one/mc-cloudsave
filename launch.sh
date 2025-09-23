#!/bin/bash
# Minecraft Cloud Save - Simple Unix Launcher (macOS/Linux)
# Requires Java 8+ in PATH

echo "🚀 Starting Minecraft Cloud Save..."

# Check if Java is available
if ! command -v java &> /dev/null; then
    echo "❌ Java not found! Please install Java 8+ and add to PATH"
    echo "Download from: https://adoptium.net/"
    exit 1
fi

# Find the JAR file
JAR_FILE="mc-cloudsave-1.0.0.jar"

if [ ! -f "$JAR_FILE" ]; then
    echo "❌ JAR file not found! Please ensure $JAR_FILE is in this directory"
    exit 1
fi

# Launch with reasonable memory settings
java -Xmx1G -Djava.awt.headless=false -jar "$JAR_FILE"

# Show error if application failed
if [ $? -ne 0 ]; then
    echo ""
    echo "❌ Application exited with error. Check the logs above."
    read -p "Press Enter to continue..."
fi
