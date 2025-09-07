@echo off
REM Minecraft Cloud Save - Windows Build Script (Batch version)
REM Builds Windows .exe installer

echo 🚀 Building Minecraft Cloud Save for Windows...

REM Check if Maven is available
where mvn >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo ❌ Error: Maven (mvn) is not found in PATH
    echo Please install Apache Maven and add it to your PATH
    echo Download from: https://maven.apache.org/download.cgi
    pause
    exit /b 1
)

REM Check if Java is available
where java >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo ❌ Error: Java is not found in PATH
    echo Please install JDK 11+ and add it to your PATH
    pause
    exit /b 1
)

REM Check if jpackage is available
where jpackage >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo ❌ Error: jpackage is not found in PATH
    echo jpackage requires JDK 14 or later
    echo Please install a recent JDK (17+ recommended)
    pause
    exit /b 1
)

echo ✅ All prerequisites found

REM Build the application
echo 🔨 Building application JAR...
mvn clean package -DskipTests

if %ERRORLEVEL% NEQ 0 (
    echo ❌ Maven build failed!
    pause
    exit /b %ERRORLEVEL%
)

echo ✅ JAR built successfully

REM Create distribution directory
echo 📁 Creating distribution directory...
if not exist "target\dist" mkdir "target\dist"

REM Build Windows installer using jpackage
echo 📦 Creating Windows installer...

REM Determine which JAR to use
set JAR_NAME=mc-cloudsave-1.0.0.jar
set SHADED_JAR_NAME=mc-cloudsave-1.0.0-shaded.jar

if exist "target\%SHADED_JAR_NAME%" (
    set JAR_TO_USE=%SHADED_JAR_NAME%
    echo Using shaded JAR: %SHADED_JAR_NAME%
) else (
    set JAR_TO_USE=%JAR_NAME%
    echo Using regular JAR: %JAR_NAME%
)

REM Create Windows .exe installer
jpackage ^
    --input target ^
    --name "Minecraft Cloud Save" ^
    --main-jar %JAR_TO_USE% ^
    --main-class com.mccloudsave.MinecraftCloudSaveApp ^
    --type exe ^
    --dest target\dist ^
    --app-version "1.0.0" ^
    --vendor "MC Cloud Save" ^
    --description "Minecraft world cloud backup and sync utility" ^
    --copyright "Copyright 2024" ^
    --win-dir-chooser ^
    --win-menu ^
    --win-shortcut

if %ERRORLEVEL% NEQ 0 (
    echo ❌ jpackage failed!
    pause
    exit /b %ERRORLEVEL%
)

echo ✅ Windows installer created successfully!

REM Show results
echo.
echo 🎉 Build completed successfully!
echo 📁 Output location: target\dist\
dir "target\dist" /B

echo.
echo 🚀 Ready for distribution!
echo The .exe installer can be distributed to Windows users
pause
