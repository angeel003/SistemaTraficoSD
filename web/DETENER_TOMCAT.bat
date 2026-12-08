@echo off
setlocal enabledelayedexpansion
title Detener Tomcat 9 - Trafico SD
cd /d "%~dp0"

echo Deteniendo Tomcat 9 y liberando puertos 8080 y 5000...

set "TOMCAT_DIR="
if defined CATALINA_HOME (
    if exist "%CATALINA_HOME%\bin\shutdown.bat" (
        for %%I in ("%CATALINA_HOME%") do set "TOMCAT_DIR=%%~fI"
    )
)
if not defined TOMCAT_DIR (
    if exist "%~dp0..\..\Herramientas\tomcat9\bin\shutdown.bat" (
        for %%I in ("%~dp0..\..\Herramientas\tomcat9") do set "TOMCAT_DIR=%%~fI"
    )
)

set "JAVA_HOME="
if exist "C:\Program Files\Java\jdk-27\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Java\jdk-27"
) else (
    for /f "tokens=2 delims==" %%A in ('java -XshowSettings:properties -version 2^>^&1 ^| findstr /C:"java.home ="') do (
        for /f "tokens=* delims= " %%B in ("%%A") do set "JAVA_HOME=%%B"
    )
)

if defined TOMCAT_DIR (
    set "CATALINA_HOME=!TOMCAT_DIR!"
    set "CATALINA_BASE=!TOMCAT_DIR!"
    call "!TOMCAT_DIR!\bin\shutdown.bat" >nul 2>&1
    ping 127.0.0.1 -n 3 >nul
)

powershell -NoProfile -Command "Get-CimInstance Win32_Process -Filter \"Name = 'java.exe'\" | Where-Object { $_.CommandLine -match 'org\.apache\.catalina\.startup\.Bootstrap' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }"

echo Tomcat detenido y puertos 8080 y 5000 liberados.
pause
