@echo off
powershell -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0build-windows.ps1"
if errorlevel 1 (
  echo.
  echo Build failed. Read the error above.
  exit /b 1
)
