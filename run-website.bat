@echo off
setlocal
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" (
    set "PATH=%ProgramFiles%\Android\Android Studio\jbr\bin;%PATH%"
  ) else (
    echo Java 17 or newer is required. Install a Java Runtime Environment and try again.
    pause
    exit /b 1
  )
)

powershell -NoProfile -Command "$c=New-Object Net.Sockets.TcpClient; try {$c.Connect('127.0.0.1',8080); exit 0} catch {exit 1} finally {$c.Dispose()}" >nul 2>nul
if errorlevel 1 (
  echo Starting Smart Campus 360 website backend...
  start "Smart Campus 360 Backend" cmd /k ""%~dp0run-backend-jar.bat""
)

:wait_backend
powershell -NoProfile -Command "$c=New-Object Net.Sockets.TcpClient; try {$c.Connect('127.0.0.1',8080); exit 0} catch {exit 1} finally {$c.Dispose()}" >nul 2>nul
if errorlevel 1 (
  timeout /t 1 /nobreak >nul
  goto wait_backend
)

echo Opening Smart Campus 360 in your browser...
start "" "http://localhost:8080"
