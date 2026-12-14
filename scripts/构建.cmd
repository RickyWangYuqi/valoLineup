@echo off
cd /d "%~dp0.."
call "D:\microServiceMiddleWare\maven\bin\mvn.cmd" -B -DskipTests -Dmaven.test.skip=true package
pause
