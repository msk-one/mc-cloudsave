#!/bin/bash
# Minecraft Cloud Save - Build Script for macOS/Linux
# Creates a ready-to-distribute package

echo "🚀 Building Minecraft Cloud Save..."

# Check prerequisites
if ! command -v java &> /dev/null; then
    echo "❌ Java not found! Install Java 8+ and add to PATH"
    exit 1
fi

if ! command -v mvn &> /dev/null; then
    echo "❌ Maven not found! Install Apache Maven and add to PATH"
    exit 1
fi

echo "✅ Prerequisites found"

# Clean and test
echo "🧪 Running tests..."
mvn clean test
if [ $? -ne 0 ]; then
    echo "❌ Tests failed!"
    exit 1
fi

# Build application
echo "📦 Building application..."
mvn package -DskipTests
if [ $? -ne 0 ]; then
    echo "❌ Build failed!"
    exit 1
fi

# Create distribution
echo "📁 Creating distribution..."
rm -rf dist
mkdir dist

# Copy files
cp target/mc-cloudsave-1.0.0.jar dist/
cp launch.bat dist/
cp launch.sh dist/
chmod +x dist/launch.sh

# Create README
cat > dist/README.txt << 'EOF'
# Minecraft Cloud Save v1.0.0

## Quick Start:
Windows: Double-click launch.bat
macOS/Linux: Run ./launch.sh in Terminal

## Requirements:
- Java 8 or later installed and in PATH
- Internet connection for Google Drive sync
- Google Drive account

## First Run:
The application will open a web browser for Google authentication.
Sign in and grant permissions to enable cloud save functionality.
EOF

echo "✅ Build completed successfully!"
echo "📁 Files ready in dist/ folder"
echo "🚀 Test with: ./dist/launch.sh"