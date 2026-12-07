@echo off
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0gerar-apk.ps1"
if errorlevel 1 (
  echo.
  echo Se houver erro, verifique os requisitos no README.md.
)
pause
