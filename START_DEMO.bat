@echo off
setlocal
cd /d "%~dp0"
where java >nul 2>nul || (echo Java 17 or newer is required. Install a JDK or JRE and try again.& pause & exit /b 1)
echo Starting Smart Campus 360 backend in a separate window...
start "Smart Campus 360 Backend" cmd /k ""%~dp0run-backend-jar.bat""
echo Waiting for the backend on port 8080...
for /L %%i in (1,1,30) do (
  powershell -NoProfile -Command "$c=New-Object Net.Sockets.TcpClient; try {$c.Connect('127.0.0.1',8080); exit 0} catch {exit 1} finally {$c.Dispose()}" >nul 2>nul
  if not errorlevel 1 goto backend_ready
  timeout /t 1 /nobreak >nul
)
echo Backend did not become ready. Check its window or make sure port 8080 is available.
pause
exit /b 1
:backend_ready
echo Opening the responsive browser frontend...
start "" "http://localhost:8080"
echo Starting the native desktop admin application...
call "%~dp0desktop\run-desktop-jar.bat"
