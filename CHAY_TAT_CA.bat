@echo off
chcp 65001 >nul
title Cay Tri Thuc - Khoi Chay Toan Bo Pipeline

if not exist "%~dp0tools\sprite_pipeline\.venv\Scripts\python.exe" (
    echo [LOI] Khong tim thay .venv trong tools\sprite_pipeline\.venv
    pause
    exit /b 1
)

echo Dang mo trinh canh Google Drive va Mini-App Buoc 1...
start "Cay Tri Thuc - Tu Dong Xu Ly Drive" cmd /c call "%~dp0BAT_TU_DONG_XU_LY.bat"
timeout /t 1 /nobreak >nul
start "Cay Tri Thuc - Mini-App Buoc 1" cmd /c call "%~dp0MO_APP_BUOC_1.bat"

echo Da khoi chay ca 2 cua so! Ban co the dong cua so nay.
