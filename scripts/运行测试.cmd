@echo off
chcp 65001 >nul
cd /d "%~dp0.."
call "D:\microServiceMiddleWare\maven\bin\mvn.cmd" -B test
pause