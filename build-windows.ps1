# Minecraft Cloud Save - Windows Build Script
# Builds Windows .exe installer

param(
    [switch]$Clean = $false,
    [switch]$SkipTests = $true
)

Write-Host "🚀 Building Minecraft Cloud Save for Windows..." -ForegroundColor Green

# Check prerequisites
Write-Host "📋 Checking prerequisites..." -ForegroundColor Blue

# Check if Maven is available
if (-not (Get-Command "mvn" -ErrorAction SilentlyContinue)) {
    Write-Host "❌ Error: Maven (mvn) is not found in PATH" -ForegroundColor Red
    Write-Host "Please install Apache Maven and add it to your PATH" -ForegroundColor Yellow
    Write-Host "Download from: https://maven.apache.org/download.cgi" -ForegroundColor Yellow
    exit 1
}

# Check if Java is available and version
try {
    $javaVersion = java -version 2>&1 | Select-String "version" | Select-Object -First 1
    Write-Host "✅ Java found: $javaVersion" -ForegroundColor Green
} catch {
    Write-Host "❌ Error: Java is not found in PATH" -ForegroundColor Red
    Write-Host "Please install JDK 11+ and add it to your PATH" -ForegroundColor Yellow
    exit 1
}

# Check if jpackage is available (requires JDK 14+)
if (-not (Get-Command "jpackage" -ErrorAction SilentlyContinue)) {
    Write-Host "❌ Error: jpackage is not found in PATH" -ForegroundColor Red
    Write-Host "jpackage requires JDK 14 or later" -ForegroundColor Yellow
    Write-Host "Please install a recent JDK (17+ recommended)" -ForegroundColor Yellow
    exit 1
}

Write-Host "✅ All prerequisites found" -ForegroundColor Green

# Clean if requested
if ($Clean) {
    Write-Host "🧹 Cleaning previous builds..." -ForegroundColor Blue
    mvn clean
    if (Test-Path "target\dist") {
        Remove-Item "target\dist" -Recurse -Force
    }
}

# Build the application
Write-Host "🔨 Building application JAR..." -ForegroundColor Blue
if ($SkipTests) {
    mvn package -DskipTests
} else {
    mvn package
}

if ($LASTEXITCODE -ne 0) {
    Write-Host "❌ Maven build failed!" -ForegroundColor Red
    exit $LASTEXITCODE
}

Write-Host "✅ JAR built successfully" -ForegroundColor Green

# Create distribution directory
Write-Host "📁 Creating distribution directory..." -ForegroundColor Blue
New-Item -ItemType Directory -Force -Path "target\dist" | Out-Null

# Build Windows installer using jpackage
Write-Host "📦 Creating Windows installer..." -ForegroundColor Blue

$jarName = "mc-cloudsave-1.0.0.jar"
$shadedJarName = "mc-cloudsave-1.0.0-shaded.jar"

# Use shaded jar if it exists, otherwise use regular jar
$jarToUse = $jarName
if (Test-Path "target\$shadedJarName") {
    $jarToUse = $shadedJarName
    Write-Host "Using shaded JAR: $jarToUse" -ForegroundColor Yellow
}

# Create Windows .exe installer
jpackage `
    --input target `
    --name "Minecraft Cloud Save" `
    --main-jar $jarToUse `
    --main-class com.mccloudsave.MinecraftCloudSaveApp `
    --type exe `
    --dest target\dist `
    --app-version "1.0.0" `
    --vendor "MC Cloud Save" `
    --description "Minecraft world cloud backup and sync utility" `
    --copyright "Copyright 2024" `
    --win-dir-chooser `
    --win-menu `
    --win-shortcut

if ($LASTEXITCODE -ne 0) {
    Write-Host "❌ jpackage failed!" -ForegroundColor Red
    exit $LASTEXITCODE
}

Write-Host "✅ Windows installer created successfully!" -ForegroundColor Green

# Show results
Write-Host "`n🎉 Build completed successfully!" -ForegroundColor Green
Write-Host "📁 Output location: target\dist\" -ForegroundColor Blue
Get-ChildItem "target\dist\" | ForEach-Object {
    Write-Host "   📄 $($_.Name) ($([math]::Round($_.Length / 1MB, 2)) MB)" -ForegroundColor White
}

Write-Host "`n🚀 Ready for distribution!" -ForegroundColor Green
Write-Host "The .exe installer can be distributed to Windows users" -ForegroundColor Yellow
