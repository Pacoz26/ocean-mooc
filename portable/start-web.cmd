@echo off
setlocal
cd /d "%~dp0"
chcp 65001 >nul
set "NODE=node"
if exist "%~dp0node\node.exe" set "NODE=%~dp0node\node.exe"
"%NODE%" "%~dp0launcher\start.mjs" --web
if errorlevel 1 pause
