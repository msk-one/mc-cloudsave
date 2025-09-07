@echo off
REM Minecraft Cloud Save - Windows Launcher
REM This script launches the Minecraft Cloud Save application

echo Starting Minecraft Cloud Save...

REM Check if Java is installed
where java >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo ERROR: Java is not installed or not in PATH
    echo Please install Java from https://adoptium.net/
    echo.
    pause
    exit /b 1
)

REM Find the JAR file
set JAR_FILE=mc-cloudsave-1.0.0.jar
if not exist "%JAR_FILE%" (
    echo ERROR: %JAR_FILE% not found in current directory
    echo Please ensure the JAR file is in the same folder as this script
    echo.
    pause
    exit /b 1
)

REM Launch the application
echo Launching application...
java -jar "%JAR_FILE%"

REM Keep window open if there was an error
if %ERRORLEVEL% NEQ 0 (
    echo.
    echo Application exited with error code %ERRORLEVEL%
    pause
)
