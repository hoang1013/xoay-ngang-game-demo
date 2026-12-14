@echo off
chcp 65001 >nul
title Cay Tri Thuc - Mini-App Buoc 1
cd /d "%~dp0tools\sprite_pipeline"

if not exist ".venv\Scripts\python.exe" (
    echo [LOI] Khong tim thay moi truong ao: %cd%\.venv\Scripts\python.exe
    pause
    exit /b 1
)

echo Dang khoi dong Mini-App Buoc 1 tai http://127.0.0.1:8765 ...
echo Trinh duyet se tu dong mo. Nhan Ctrl+C de dung.
".venv\Scripts\python.exe" step1_app.py --open-browser

if errorlevel 1 (
    echo.
    echo [LOI] Mini-App Buoc 1 da dung voi ma loi %errorlevel%.
    pause
)
