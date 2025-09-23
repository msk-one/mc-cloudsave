@echo off
REM Minecraft Cloud Save - Release Package Creator
REM Creates platform-specific distribution packages

echo 🚀 Creating Minecraft Cloud Save Release Packages...

REM Check prerequisites
where java >nul 2>nul || (echo ❌ Java not found! & pause & exit /b 1)
where mvn >nul 2>nul || (echo ❌ Maven not found! & pause & exit /b 1)

set VERSION=1.0.0
set APP_NAME=minecraft-cloud-save

echo ✅ Building application...
mvn clean package -DskipTests
if %ERRORLEVEL% NEQ 0 (echo ❌ Build failed! & pause & exit /b 1)

echo 📁 Creating distribution structure...
if exist release rmdir /s /q release
mkdir release
mkdir release\common

REM Copy common files  
copy target\mc-cloudsave-%VERSION%.jar release\common\mc-cloudsave-%VERSION%.jar
copy launch.bat release\common\
copy launch.sh release\common\

REM Create comprehensive README
(
echo # Minecraft Cloud Save v%VERSION%
echo.
echo A cross-platform application for backing up and syncing Minecraft worlds to Google Drive.
echo.
echo ## System Requirements
echo - Java 8 or later ^(installed and in PATH^)
echo - Internet connection for Google Drive synchronization
echo - Google Drive account with sufficient storage space
echo.
echo ## Quick Start Guide
echo.
echo ### Windows:
echo 1. Extract the ZIP file to any folder
echo 2. Double-click `launch.bat` to start the application
echo 3. Follow the Google Drive authentication wizard
echo.
echo ### macOS/Linux:
echo 1. Extract the archive to any folder
echo 2. Open Terminal and navigate to the folder
echo 3. Run: `./launch.sh`
echo 4. Follow the Google Drive authentication wizard
echo.
echo ## First Run Setup
echo 1. The application will open your web browser for Google authentication
echo 2. Sign in to your Google account and grant the requested permissions
echo 3. The application will create a "MCS_worlds" folder in your Google Drive
echo 4. You can now start backing up and syncing your Minecraft worlds
echo.
echo ## Supported Launchers
echo - Vanilla Minecraft Launcher
echo - CurseForge Launcher
echo - Prism Launcher
echo - Technic Launcher
echo.
echo ## Features
echo - Automatic detection of installed Minecraft launchers
echo - One-click world backup to Google Drive
echo - Cross-device world synchronization
echo - Compressed world storage ^(saves space^)
echo - Selective world restoration
echo - Multiple launcher/modpack support
echo.
echo ## Troubleshooting
echo.
echo **Application won't start:**
echo - Ensure Java 8+ is installed: `java -version`
echo - Check that Java is in your system PATH
echo.
echo **Authentication issues:**
echo - Clear browser cookies for accounts.google.com
echo - Try running the application as administrator ^(Windows^)
echo - Ensure firewall allows the application
echo.
echo **No launchers detected:**
echo - Ensure your Minecraft launchers are installed in standard locations
echo - Check that launcher directories are accessible
echo.
echo ## File Structure
echo - `mc-cloudsave.jar` - Main application file
echo - `launch.bat` - Windows launcher script
echo - `launch.sh` - macOS/Linux launcher script  
echo - `README.txt` - This documentation file
echo.
echo ## Support
echo For issues, questions, or feature requests:
echo - GitHub: https://github.com/your-username/mc-cloudsave
echo - Documentation: See project README.md
echo.
echo ## License
echo This software is provided under the MIT License.
echo See the project repository for full license terms.
) > release\common\README.txt

echo 📦 Creating platform packages...

REM Windows package
mkdir release\windows
xcopy release\common\* release\windows\ /Y
del release\windows\launch.sh
powershell Compress-Archive -Path "release\windows\*" -DestinationPath "release\%APP_NAME%-v%VERSION%-windows.zip"

REM macOS package  
mkdir release\macos
xcopy release\common\* release\macos\ /Y
del release\macos\launch.bat
powershell Compress-Archive -Path "release\macos\*" -DestinationPath "release\%APP_NAME%-v%VERSION%-macos.zip"

REM Linux package (using PowerShell for consistency)
mkdir release\linux
xcopy release\common\* release\linux\ /Y
del release\linux\launch.bat
powershell Compress-Archive -Path "release\linux\*" -DestinationPath "release\%APP_NAME%-v%VERSION%-linux.zip"

REM Universal package
powershell Compress-Archive -Path "release\common\*" -DestinationPath "release\%APP_NAME%-v%VERSION%-universal.zip"

echo ✅ Release packages created successfully!
echo.
echo 📦 Available packages:
dir release\*.zip /B
echo.
echo 📁 Location: %CD%\release\
echo 🚀 Ready for distribution!

pause
