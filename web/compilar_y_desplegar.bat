@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"

for %%I in ("%~dp0..") do set "REPO_DIR=%%~fI"

set "TOMCAT_DIR="
if defined CATALINA_HOME (
    if exist "%CATALINA_HOME%\lib\servlet-api.jar" (
        for %%I in ("%CATALINA_HOME%") do set "TOMCAT_DIR=%%~fI"
    )
)
if not defined TOMCAT_DIR (
    if exist "%~dp0..\..\Herramientas\tomcat9\lib\servlet-api.jar" (
        for %%I in ("%~dp0..\..\Herramientas\tomcat9") do set "TOMCAT_DIR=%%~fI"
    )
)

if not defined TOMCAT_DIR (
    echo [ERROR] No se encontro Tomcat 9. Define CATALINA_HOME o coloca tomcat9 en ..\..\Herramientas\tomcat9
    exit /b 1
)

if exist "C:\Program Files\Java\jdk-27\bin\javac.exe" (
    set "JAVAC_EXE=C:\Program Files\Java\jdk-27\bin\javac.exe"
) else (
    set "JAVAC_EXE=javac"
)

set "DEST=!TOMCAT_DIR!\webapps\TraficoSD"

if exist "!DEST!" rmdir /s /q "!DEST!"
mkdir "!DEST!\WEB-INF\classes"
copy /Y "%~dp0WEB-INF\web.xml" "!DEST!\WEB-INF\web.xml" >nul

echo Compilando SistemaTraficoSD + TraficoServlet...
pushd "!REPO_DIR!"
"%JAVAC_EXE%" -encoding UTF-8 -cp "!TOMCAT_DIR!\lib\servlet-api.jar" -d "!DEST!\WEB-INF\classes" src\*.java web\src\TraficoServlet.java
set "ERR=%errorlevel%"
popd

if not "%ERR%"=="0" (
    echo [ERROR] Fallo la compilacion.
    exit /b %ERR%
)

echo Despliegue completado en "!DEST!".
exit /b 0
