@echo off
REM Minecraft Cloud Save - Build Script for Windows
REM Creates a ready-to-distribute package

echo 🚀 Building Minecraft Cloud Save...

REM Check prerequisites
where java >nul 2>nul || (echo ❌ Java not found! Install Java 8+ and add to PATH & pause & exit /b 1)
where mvn >nul 2>nul || (echo ❌ Maven not found! Install Apache Maven and add to PATH & pause & exit /b 1)

echo ✅ Prerequisites found

REM Clean and test
echo 🧪 Running tests...
mvn clean test
if %ERRORLEVEL% NEQ 0 (echo ❌ Tests failed! & pause & exit /b 1)

REM Build application
echo 📦 Building application...
mvn package -DskipTests
if %ERRORLEVEL% NEQ 0 (echo ❌ Build failed! & pause & exit /b 1)

REM Create distribution
echo 📁 Creating distribution...
if exist dist rmdir /s /q dist
mkdir dist

REM Copy files
copy target\mc-cloudsave-1.0.0.jar dist\
copy launch.bat dist\
copy launch.sh dist\

REM Create README
(
echo # Minecraft Cloud Save v1.0.0
echo.
echo ## Quick Start:
echo Windows: Double-click launch.bat
echo macOS/Linux: Run ./launch.sh in Terminal
echo.
echo ## Requirements:
echo - Java 8 or later installed and in PATH
echo - Internet connection for Google Drive sync
echo - Google Drive account
echo.
echo ## First Run:
echo The application will open a web browser for Google authentication.
echo Sign in and grant permissions to enable cloud save functionality.
) > dist\README.txt

echo ✅ Build completed successfully!
echo 📁 Files ready in dist\ folder
echo 🚀 Test with: dist\launch.bat

pause