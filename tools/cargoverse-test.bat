@echo off
setlocal
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0cargoverse-test.ps1" %*
exit /b %ERRORLEVEL%
