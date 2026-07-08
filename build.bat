@echo off
chcp 65001 >nul
title ServerAPI Build

if not defined JAVA_HOME (
    set JAVA_HOME=C:\Users\RATE\AppData\Roaming\.minecraft\runtime\java-runtime-delta
)

set MAVEN_HOME=C:\tools\maven\apache-maven-3.9.9
set PATH=%MAVEN_HOME%\bin;%PATH%

echo [ServerAPI] Building...
call mvn clean package -f "%~dp0pom.xml" %*
if %errorlevel% neq 0 (
    echo [ServerAPI] Build failed!
    pause
    exit /b %errorlevel%
)

echo [ServerAPI] Build success!
echo [ServerAPI] Output: %~dp0target\ServerAPI-1.0.0-SNAPSHOT.jar

echo [ServerAPI] Copying to test-server/plugins...
copy /Y "%~dp0target\ServerAPI-1.0.0-SNAPSHOT.jar" "%~dp0test-server\plugins\ServerAPI-1.0.0-SNAPSHOT.jar"
if %errorlevel% equ 0 (
    echo [ServerAPI] Copy complete!
) else (
    echo [ServerAPI] Copy failed!
    pause
    exit /b %errorlevel%
)

echo [ServerAPI] Ready to test! Run test-server\start.bat
pause
