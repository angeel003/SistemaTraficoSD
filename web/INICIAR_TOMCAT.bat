@echo off
setlocal enabledelayedexpansion
title Lanzador Panel Web Trafico SD (Tomcat 9)
cd /d "%~dp0"

echo ============================================================
echo   PANEL WEB TRAFICO URBANO SD (TOMCAT 9) - ARRANQUE
echo ============================================================
echo.

set "TOMCAT_DIR="
if defined CATALINA_HOME (
    if exist "%CATALINA_HOME%\bin\startup.bat" (
        for %%I in ("%CATALINA_HOME%") do set "TOMCAT_DIR=%%~fI"
    )
)
if not defined TOMCAT_DIR (
    if exist "%~dp0..\..\Herramientas\tomcat9\bin\startup.bat" (
        for %%I in ("%~dp0..\..\Herramientas\tomcat9") do set "TOMCAT_DIR=%%~fI"
    )
)

if not defined TOMCAT_DIR (
    echo [ERROR] No se encontro Tomcat 9. Define CATALINA_HOME o coloca tomcat9 en ..\..\Herramientas\tomcat9
    pause
    exit /b 1
)

set "JAVA_HOME="
if exist "C:\Program Files\Java\jdk-27\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Java\jdk-27"
) else (
    for /f "tokens=2 delims==" %%A in ('java -XshowSettings:properties -version 2^>^&1 ^| findstr /C:"java.home ="') do (
        for /f "tokens=* delims= " %%B in ("%%A") do set "JAVA_HOME=%%B"
    )
)

echo [1/4] Limpiando procesos anteriores (Tomcat / LanzadorCamaras)...
set "CATALINA_HOME=!TOMCAT_DIR!"
set "CATALINA_BASE=!TOMCAT_DIR!"
call "!TOMCAT_DIR!\bin\shutdown.bat" >nul 2>&1
ping 127.0.0.1 -n 2 >nul
powershell -NoProfile -Command "Get-CimInstance Win32_Process -Filter \"Name = 'java.exe'\" | Where-Object { $_.CommandLine -match 'tomcat|LanzadorCamaras' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }"

echo [2/4] Compilando y desplegando TraficoSD...
call "%~dp0compilar_y_desplegar.bat"
if errorlevel 1 (
    pause
    exit /b 1
)

echo [3/4] Arrancando Tomcat 9...
call "!TOMCAT_DIR!\bin\startup.bat" >nul

echo [4/4] Esperando a que el Servlet este listo y abriendo navegador...
powershell -NoProfile -Command "$ok=$false; for($i=0;$i -lt 20;$i++){ Start-Sleep -Milliseconds 500; try{ $r=Invoke-WebRequest -Uri 'http://localhost:8080/TraficoSD/panel?estado=1' -UseBasicParsing -TimeoutSec 2; if($r.StatusCode -eq 200){ $ok=$true; break } } catch{} }; if($ok){ Write-Host 'Servlet listo en http://localhost:8080/TraficoSD/panel' } else { Write-Host 'Aviso: Tomcat sigue arrancando, prueba a recargar en 2 segundos.' }"
start "" "http://localhost:8080/TraficoSD/panel"

echo.
echo ============================================================
echo   PANEL LISTO: http://localhost:8080/TraficoSD/panel
echo   Para parar Tomcat y liberar puertos ejecuta DETENER_TOMCAT.bat
echo ============================================================
pause
