@echo off
setlocal
cd /d "%~dp0"
where java >nul 2>nul || (echo Java 17 or newer is required.& pause & exit /b 1)
java -jar SmartCampusAdminDesktop.jar
pause
