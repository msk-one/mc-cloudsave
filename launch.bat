@echo off
REM Minecraft Cloud Save - Simple Windows Launcher
REM Requires Java 8+ in PATH

echo 🚀 Starting Minecraft Cloud Save...

REM Check if Java is available
where java >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo ❌ Java not found! Please install Java 8+ and add to PATH
    echo Download from: https://adoptium.net/
    pause
    exit /b 1
)

REM Find the JAR file
set JAR_FILE=mc-cloudsave-1.0.0.jar

if not exist "%JAR_FILE%" (
    echo ❌ JAR file not found! Please ensure %JAR_FILE% is in this directory
    pause
    exit /b 1
)

REM Launch with reasonable memory settings
java -Xmx1G -Djava.awt.headless=false -jar "%JAR_FILE%"

REM Show error if application failed
if %ERRORLEVEL% NEQ 0 (
    echo.
    echo ❌ Application exited with error. Check the logs above.
    pause
)
