# Minecraft Cloud Save - Simple Distribution Creator

Write-Host "Creating distribution package..." -ForegroundColor Green

# Build the application
mvn package -DskipTests

if ($LASTEXITCODE -ne 0) {
    Write-Host "Build failed!" -ForegroundColor Red
    exit 1
}

# Create distribution directory
if (Test-Path "dist") {
    Remove-Item "dist" -Recurse -Force
}
New-Item -ItemType Directory -Force -Path "dist" | Out-Null

# Copy files
Copy-Item "target\mc-cloudsave-1.0.0.jar" "dist\" -Force
Copy-Item "run.bat" "dist\" -Force  
Copy-Item "run.sh" "dist\" -Force
Copy-Item "README.md" "dist\" -Force
Copy-Item "src\main\resources\credentials.json.template" "dist\" -Force

Write-Host "Distribution created in dist\ folder" -ForegroundColor Green
Write-Host "Package contents:" -ForegroundColor Blue
Get-ChildItem "dist"
