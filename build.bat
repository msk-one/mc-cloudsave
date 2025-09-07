@echo off
echo Building Minecraft Cloud Save...

REM Check if Maven is available
where mvn >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo Error: Maven (mvn) is not found in PATH
    echo Please install Apache Maven and add it to your PATH
    echo Download from: https://maven.apache.org/download.cgi
    pause
    exit /b 1
)

REM Clean and compile
echo Running: mvn clean compile...
mvn clean compile

if %ERRORLEVEL% NEQ 0 (
    echo Build failed!
    pause
    exit /b 1
)

echo.
echo Build successful!
echo.
echo To run the application:
echo   mvn exec:java -Dexec.mainClass="com.mccloudsave.MinecraftCloudSaveApp"
echo.
echo Or build the executable JAR:
echo   mvn package
echo   java -jar target/mc-cloudsave-1.0.0-jar-with-dependencies.jar
echo.
pause
