@echo off
setlocal DisableDelayedExpansion
chcp 65001 >nul
pushd "%~dp0" || exit /b 1
set "game=%~1"
if not defined game set "game=%ProgramFiles(x86)%\Steam\steamapps\common\Euro Truck Simulator 2"
if exist "%game%\base_map.scs" goto run
if exist "%game%" if /i "%~x1"==".scs" goto run
echo Перетащите папку ETS2 или base_map.scs на RouteProbe.cmd
echo Drag the ETS2 folder or base_map.scs onto RouteProbe.cmd
pause
exit /b 1
:run
set "dest=check-%RANDOM%-%RANDOM%"
mkdir "%dest%" || exit /b 1
cd "%dest%" || exit /b 1
echo %dest%
"..\node.exe" "..\probe.cjs" "%game%" %2
set "result=%errorlevel%"
pause
popd
exit /b %result%
