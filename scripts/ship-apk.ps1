param(
    [string]$Note = "Bản build demo tự động"
)

[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$Tag = "demo-latest"
$ApkPath = "app\build\outputs\apk\debug\app-debug.apk"
$Timestamp = Get-Date -Format "yyyy-MM-dd HH:mm:ss"

Write-Host ">>> [1/3] Dang build Debug APK..." -ForegroundColor Cyan
.\gradlew.bat assembleDebug
if ($LASTEXITCODE -ne 0) {
    Write-Error "Build Gradle that bai (Exit code: $LASTEXITCODE). Huy day file."
    exit $LASTEXITCODE
}

if (-not (Test-Path $ApkPath)) {
    Write-Error "Khong tim thay file APK tai: $ApkPath"
    exit 1
}

$ReleaseNotes = "Cap nhat luc: $Timestamp`nGhi chu: $Note"

Write-Host ">>> [2/3] Dang day APK len GitHub Release ($Tag)..." -ForegroundColor Cyan
gh release view $Tag 2>$null | Out-Null
if ($LASTEXITCODE -ne 0) {
    gh release create $Tag "$ApkPath" --title "Latest Demo Build" --notes "$ReleaseNotes" --prerelease
    if ($LASTEXITCODE -ne 0) {
        Write-Error "Tao Release that bai. Kiem tra lai git remote va quyen gh auth status."
        exit $LASTEXITCODE
    }
} else {
    gh release upload $Tag "$ApkPath" --clobber
    if ($LASTEXITCODE -ne 0) {
        Write-Error "Upload APK that bai."
        exit $LASTEXITCODE
    }
    gh release edit $Tag --notes "$ReleaseNotes" | Out-Null
}

$RepoUrl = (gh repo view --json url -q ".url").Trim()
$DownloadUrl = "$RepoUrl/releases/download/$Tag/app-debug.apk"

Write-Host ">>> [3/3] Hoan tat! Link tai APK moi nhat:" -ForegroundColor Green
Write-Host $DownloadUrl -ForegroundColor Yellow