@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"
node -e "if(parseInt(process.versions.node,10)<24) process.exit(1);require('node:sqlite')" >nul 2>&1
if errorlevel 1 (
  echo Please install Node.js 24 LTS with Windows Installer from https://nodejs.org/
  echo Then double-click start.bat again.
  pause
  exit /b 1
)
node server\main.js --open
if errorlevel 1 pause
