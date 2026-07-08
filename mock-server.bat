@echo off
chcp 65001 >nul
title ServerAPI Mock Server
set PORT=9003
echo [Mock] Starting mock server for front-end testing...
echo [Mock] Static files: src\main\resources\web
echo [Mock] URL: http://localhost:%PORT%
echo.
node "%~dp0mock-server.js"
if %errorlevel% neq 0 (
    echo [Error] Node.js is required. Install from https://nodejs.org
    pause
)
pause
