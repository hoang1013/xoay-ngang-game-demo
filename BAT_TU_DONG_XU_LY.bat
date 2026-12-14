@echo off
chcp 65001 >nul
title Cay Tri Thuc - Tu Dong Xu Ly Drive
cd /d "%~dp0tools\sprite_pipeline"

if not exist ".venv\Scripts\python.exe" (
    echo [LOI] Khong tim thay moi truong ao: %cd%\.venv\Scripts\python.exe
    pause
    exit /b 1
)

echo Dang bat trinh canh thu muc Google Drive (drive_watcher.py)...
echo Nhat ky hoat dong ghi tai: tools\sprite_pipeline\pipeline.log
echo Nhan Ctrl+C de dung.
".venv\Scripts\python.exe" drive_watcher.py

if errorlevel 1 (
    echo.
    echo [LOI] Trinh canh Google Drive da dung voi ma loi %errorlevel%.
    pause
)
