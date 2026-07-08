@echo off
chcp 65001 >nul
title ServerAPI Dev Environment Setup

set SERVER_DIR=%~dp0test-server
set SERVER_JAR=%SERVER_DIR%\server.jar
set PAPER_VERSION=1.21.4
set PLUGINS_DIR=%SERVER_DIR%\plugins

:: 检测 Java
echo [1/4] 检测 Java 环境...
where java >nul 2>&1
if %errorlevel% neq 0 (
    if defined JAVA_HOME (
        set PATH=%JAVA_HOME%\bin;%PATH%
    ) else (
        echo [错误] 未找到 Java，请先安装 JDK 21
        pause
        exit /b 1
    )
)
java -version 2>&1 | findstr "21" >nul
if %errorlevel% neq 0 (
    echo [警告] 推荐使用 JDK 21，当前版本可能不兼容
) else (
    echo [OK] Java 21 已就绪
)

:: 创建目录
echo [2/4] 创建目录结构...
if not exist "%SERVER_DIR%" mkdir "%SERVER_DIR%"
if not exist "%PLUGINS_DIR%" mkdir "%PLUGINS_DIR%"

:: 下载 Paper 服务端
echo [3/4] 检查 Paper 服务端...
if exist "%SERVER_JAR%" (
    echo [OK] server.jar 已存在，跳过下载
    echo       如需重新下载，请删除 %SERVER_JAR% 后重新运行本脚本
) else (
    echo 下载 Paper %PAPER_VERSION% 最新构建...
    echo 使用镜像源: https://mirrors.aliyun.com/mc/paper/ (阿里云)
    echo 如下载失败，会自动切换到官方源

    :: 获取最新构建号
    for /f "usebackq delims=" %%i in (`powershell -Command "try { $r = Invoke-RestMethod -Uri 'https://api.papermc.io/v2/projects/paper/versions/%PAPER_VERSION%' -UseBasicParsing; $r.builds[-1] } catch { -1 }"`) do set BUILD=%%i
    if "%BUILD%"=="" set BUILD=-1

    if %BUILD% gtr 0 (
        echo 最新构建号: %BUILD%
        set DOWNLOAD_URL=https://api.papermc.io/v2/projects/paper/versions/%PAPER_VERSION%/builds/%BUILD%/downloads/paper-%PAPER_VERSION%-%BUILD%.jar

        echo 正在下载...
        powershell -Command "try { Invoke-WebRequest -Uri '%DOWNLOAD_URL%' -OutFile '%SERVER_JAR%' -UseBasicParsing; Write-Host '下载完成' } catch { Write-Host '官方源下载失败: $_'; exit 1 }"
    )

    if not exist "%SERVER_JAR%" (
        echo 尝试阿里云镜像下载...
        :: 阿里云 MC 镜像 - 使用已知稳定构建
        powershell -Command "try { Invoke-WebRequest -Uri 'https://mirrors.aliyun.com/mc/paper/%PAPER_VERSION%/paper-%PAPER_VERSION%-latest.jar' -OutFile '%SERVER_JAR%' -UseBasicParsing; Write-Host '下载完成' } catch { Write-Host '阿里云镜像下载失败: $_'; exit 1 }"
    )

    if not exist "%SERVER_JAR%" (
        echo [错误] 所有下载源均失败
        echo 请手动下载 Paper %PAPER_VERSION% 并放入 %SERVER_DIR%\server.jar
        pause
        exit /b 1
    )
    echo [OK] Paper 服务端下载完成
)

:: 创建配置文件
echo [4/4] 生成配置文件...

:: eula
echo eula=true > "%SERVER_DIR%\eula.txt"

:: start.bat
set START_BAT=%SERVER_DIR%\start.bat
if not exist "%START_BAT%" (
    (
        echo @echo off
        echo chcp 65001 ^>nul
        echo title Paper Test Server
        echo "%%JAVA_HOME%%\bin\java.exe" -Xmx2G -Xms1G -jar server.jar nogui
        echo pause
    ) > "%START_BAT%"
    echo [OK] start.bat 已创建
) else (
    echo [OK] start.bat 已存在
)

:: 显示配置信息
echo.
echo ========================================
echo   ServerAPI 开发环境搭建完成!
echo ========================================
echo.
echo   Paper 版本: %PAPER_VERSION%
echo   服务端位置: %SERVER_DIR%
echo   插件目录:   %PLUGINS_DIR%
echo.
echo   启动测试:   %SERVER_DIR%\start.bat
echo   编译插件:   双击 build.bat
echo.
echo ========================================
pause
