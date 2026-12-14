@echo off
chcp 65001 >nul
rem runs the .ps1 with the same base name in the same folder
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0%~n0.ps1" %*
pause
