@echo off
setlocal
cd /d "%~dp0"

set "JAVA_EXE="
if exist "%ProgramFiles%\Java\jdk-21\bin\java.exe" (
  set "JAVA_EXE=%ProgramFiles%\Java\jdk-21\bin\java.exe"
) else if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" (
  set "JAVA_EXE=%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe"
) else (
  for /f "delims=" %%I in ('where java 2^>nul') do (
    if not defined JAVA_EXE set "JAVA_EXE=%%I"
  )
)

if not defined JAVA_EXE (
  echo Error: Java JDK 17 or 21 is required to run the backend.
  pause
  exit /b 1
)

:: Free port 8080 if an old instance is running
for /f "tokens=5" %%a in ('netstat -aon ^| findstr :8080 ^| findstr LISTENING') do (
  taskkill /f /pid %%a >nul 2>&1
)

:: Ensure Windows Firewall allows inbound TCP 8080 for mobile access
netsh advfirewall firewall show rule name="SmartCampus360_8080" >nul 2>&1
if errorlevel 1 (
  echo [Firewall] Allowing TCP port 8080 in Windows Firewall for mobile access...
  powershell -NoProfile -Command "try { Start-Process netsh -ArgumentList 'advfirewall firewall add rule name=\"SmartCampus360_8080\" dir=in action=allow protocol=TCP localport=8080 profile=any' -Verb RunAs -Wait } catch {}"
)

if exist "%USERPROFILE%\Desktop\android_tools\sdk\platform-tools\adb.exe" (
  "%USERPROFILE%\Desktop\android_tools\sdk\platform-tools\adb.exe" reverse tcp:8080 tcp:8080 >nul 2>&1
)

echo ======================================================================
echo           SMART CAMPUS 360 - BACKEND SERVER
echo ======================================================================
echo.
echo Starting backend server on http://0.0.0.0:8080
powershell -NoProfile -Command "Get-NetIPAddress -AddressFamily IPv4 | Where-Object { $_.InterfaceAlias -notlike '*Loopback*' -and $_.IPAddress -notlike '169.254*' } | ForEach-Object { Write-Host ('Mobile URL: http://' + $_.IPAddress + ':8080 (' + $_.InterfaceAlias + ')') }"
echo PC URL:     http://localhost:8080
echo Using Java Runtime: "%JAVA_EXE%"
echo Keep this window open while using the mobile or web app!
echo.

"%JAVA_EXE%" --add-modules jdk.httpserver -cp "SmartCampusBackend.jar;backend\lib\*" SmartCampusServer
pause
