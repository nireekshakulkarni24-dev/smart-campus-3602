@echo off
setlocal
cd /d "%~dp0\.."
if not exist desktop\out mkdir desktop\out
where javac >nul 2>nul || (echo JDK 17+ is required.& pause & exit /b 1)
javac -d desktop\out desktop\src\SmartCampusAdminDesktop.java
if errorlevel 1 (echo Desktop build failed.& pause & exit /b 1)
java -cp desktop\out SmartCampusAdminDesktop
pause
