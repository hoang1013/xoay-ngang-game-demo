@echo off
chcp 65001 >nul
cd /d "%~dp0"

if not exist ".venv\Scripts\python.exe" (
    echo [LOI] Khong tim thay moi truong ao .venv\Scripts\python.exe
    echo Hay chay lai qua trinh cai dat .venv truoc khi mo Mini-App.
    pause
    exit /b 1
)

echo Dang khoi dong Mini-App Buoc 1 (Cay Tri Thuc) tai http://127.0.0.1:8765 ...
echo Nhan Ctrl+C de dung server khi xong viec.
".venv\Scripts\python.exe" step1_app.py --open-browser

if errorlevel 1 (
    echo.
    echo [LOI] Mini-App da dung voi ma loi %errorlevel%.
    pause
)
