@echo off
chcp 65001 >nul
cd /d "%~dp0"

if not exist ".venv\Scripts\python.exe" (
    echo [LOI] Khong tim thay moi truong ao .venv\Scripts\python.exe
    pause
    exit /b 1
)

echo Dang khoi dong Drive Watcher (Cay Tri Thuc)...
echo Log se duoc ghi vao tools\sprite_pipeline\pipeline.log
".venv\Scripts\python.exe" drive_watcher.py

if errorlevel 1 (
    echo.
    echo [LOI] Drive Watcher da dung voi ma loi %errorlevel%.
    pause
)
