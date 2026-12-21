@echo off
setlocal
cd /d "%~dp0"

for /f "delims=" %%V in ('powershell.exe -NoProfile -Command "([xml](Get-Content -Raw -LiteralPath pom.xml)).project.version"') do set "DASHBOARD_VERSION=%%V"
if not defined DASHBOARD_VERSION goto erro
set JPACKAGE=jpackage
if defined JAVA_HOME set JPACKAGE="%JAVA_HOME%\bin\jpackage.exe"

set MVN=mvn
if exist "%~dp0mvnw.cmd" set MVN=call "%~dp0mvnw.cmd"

echo [1/5] Building and testing...
%MVN% -q clean package
if errorlevel 1 goto erro

echo [2/5] Preparing files...
if exist dist\ets2-dashboard-web rmdir /s /q dist\ets2-dashboard-web
if exist target\jpkg rmdir /s /q target\jpkg
mkdir target\jpkg
copy /y target\ets2-dashboard-web.jar target\jpkg\ >nul

echo [3/5] Creating application with bundled Java (jpackage)...
%JPACKAGE% --type app-image --name ets2-dashboard-web --app-version %DASHBOARD_VERSION% ^
  --vendor "ETS2 Dashboard Web" --description "ETS2/ATS Telemetry + dashboard controls" ^
  --input target\jpkg --main-jar ets2-dashboard-web.jar --main-class ets2painelweb.App ^
  --icon packaging\app.ico --dest dist ^
  --add-modules java.base,java.desktop,java.instrument,java.management,java.naming,java.net.http,java.security.jgss,java.sql,jdk.crypto.ec,jdk.unsupported,jdk.zipfs ^
  --jlink-options "--strip-debug --no-header-files --no-man-pages --strip-native-commands" ^
  --java-options "-Dfile.encoding=UTF-8" --java-options "-Dsun.stdout.encoding=UTF-8"
if errorlevel 1 goto erro

echo [4/5] Copying dashboards, settings and plugin...
if exist html (xcopy /e /i /y /q html dist\ets2-dashboard-web\html >nul) else (echo Missing html directory & goto erro)
mkdir dist\ets2-dashboard-web\config || goto erro
for %%F in (app.properties keys.json) do (
    copy /y "config\%%F" "dist\ets2-dashboard-web\config\%%F" >nul || goto erro
)
xcopy /e /i /y /q plugins dist\ets2-dashboard-web\plugins >nul
copy /y Ets2TestTelemetry.json dist\ets2-dashboard-web\ >nul
copy /y README.md dist\ets2-dashboard-web\ >nul
copy /y README.en.md dist\ets2-dashboard-web\ >nul
copy /y LICENSE dist\ets2-dashboard-web\ >nul

mkdir target\route-deps || goto erro
copy /y tools\route-probe\package*.json target\route-deps\ >nul || goto erro
call npm ci --prefix target\route-deps --ignore-scripts --no-audit --no-fund
if errorlevel 1 goto erro
node tools\route-probe\package.mjs dist\ets2-dashboard-web\route-probe
if errorlevel 1 goto erro

echo [5/5] Creating ZIP archive...
if not exist download mkdir download
if exist download\ets2-dashboard-web-windows-x64.zip del download\ets2-dashboard-web-windows-x64.zip
powershell -NoProfile -Command "Compress-Archive -Path 'dist\ets2-dashboard-web' -DestinationPath 'download\ets2-dashboard-web-windows-x64.zip' -CompressionLevel Optimal"
if errorlevel 1 goto erro

echo.
echo Ready: dist\ets2-dashboard-web\ets2-dashboard-web.exe
echo Zip:    download\ets2-dashboard-web-windows-x64.zip
exit /b 0

:erro
echo.
echo Build failed.
exit /b 1
