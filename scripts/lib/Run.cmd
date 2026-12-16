@echo off
setlocal
chcp 65001 >nul
if "%~1"=="build" goto maven
if "%~1"=="test" goto maven
if not exist "%~1" exit /b 2
powershell.exe -NoProfile -ExecutionPolicy Bypass -File %*
set "result=%errorlevel%"
goto done

:maven
pushd "%~dp0..\.." || exit /b 2
if not defined VALO_MIDDLEWARE_DIR set "VALO_MIDDLEWARE_DIR=D:\microServiceMiddleWare"
set "MVN=%VALO_MIDDLEWARE_DIR%\maven\bin\mvn.cmd"
if not exist "%MVN%" set "MVN=mvn.cmd"
set "GOAL=test"
if "%~1"=="build" set "GOAL=-Dmaven.test.skip=true package"
call "%MVN%" -B %GOAL%
set "result=%errorlevel%"
popd

:done
if not defined VALO_NO_PAUSE pause
exit /b %result%
