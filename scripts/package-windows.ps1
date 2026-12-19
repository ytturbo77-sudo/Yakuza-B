param(
    [string]$Version = "1.0.0"
)

$ErrorActionPreference = "Stop"
$OutDir = "release-assets"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

Write-Host "==> Running shared module tests..."
.\gradlew.bat :shared:test --no-daemon

Write-Host "==> Publishing Windows Edge WebView2 native host..."
dotnet publish "desktopApp\windows-webview2-host\YakuzaB.WebView2Host.csproj" `
    -c Release -r win-x64 --self-contained true `
    -o "desktopApp\build\webview2-host"

Write-Host "==> Building Windows desktop distributable & installer..."
.\gradlew.bat :desktopApp:createDistributable :desktopApp:packageExe --no-daemon

$DistDir = Get-ChildItem -Path "desktopApp\build\compose\binaries\main\app" -Directory | Select-Object -First 1
if ($DistDir) {
    $HostDest = Join-Path $DistDir.FullName "webview2-host"
    New-Item -ItemType Directory -Force -Path $HostDest | Out-Null
    Copy-Item -Path "desktopApp\build\webview2-host\*" -Destination $HostDest -Recurse -Force

    $ZipPath = Join-Path $OutDir "YakuzaB-$Version-Windows-x64-Portable.zip"
    if (Test-Path $ZipPath) { Remove-Item $ZipPath -Force }
    Compress-Archive -Path "$($DistDir.FullName)\*" -DestinationPath $ZipPath
    Write-Host "Packaged: $ZipPath"
}

$ExeSrc = Get-ChildItem -Path "desktopApp\build\compose\binaries" -Filter "*.exe" -Recurse | Where-Object { $_.FullName -match "\\exe\\" } | Select-Object -First 1
if ($ExeSrc) {
    $InstallerPath = Join-Path $OutDir "YakuzaB-$Version-Windows-x64-Setup.exe"
    Copy-Item $ExeSrc.FullName $InstallerPath -Force
    Write-Host "Packaged: $InstallerPath"
}

Get-ChildItem -Path $OutDir -Filter "YakuzaB-$Version-Windows-*" | ForEach-Object {
    $hash = (Get-FileHash -Path $_.FullName -Algorithm SHA256).Hash.ToLower()
    "$hash  $($_.Name)"
} | Set-Content -Path (Join-Path $OutDir "SHA256SUMS-windows.txt")

Write-Host "==> Windows packaging complete."
