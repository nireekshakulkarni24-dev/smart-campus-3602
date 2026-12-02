@echo off
setlocal
cd /d "%~dp0"
if not exist out mkdir out
where javac >nul 2>nul
if errorlevel 1 if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\javac.exe" set "PATH=%ProgramFiles%\Android\Android Studio\jbr\bin;%PATH%"
where javac >nul 2>nul || (echo Java JDK 17+ is required. & pause & exit /b 1)
javac --add-modules jdk.httpserver -cp "backend\lib\*" -d out src\SmartCampusServer.java src\GateModule.java src\main\java\com\smartcampus\model\*.java src\main\java\com\smartcampus\service\*.java src\main\java\com\smartcampus\navigation\*.java
if errorlevel 1 (echo Compilation failed. & pause & exit /b 1)
echo.
echo Smart Campus 360 backend starting at http://localhost:8080
echo Keep this window open while using Android and Desktop clients.
set "JAVA_NATIVE_ACCESS="
set "JAVA_VERSION="
set "JAVA_MAJOR="
for /f "tokens=3" %%V in ('java -version 2^>^&1 ^| findstr /i "version"') do set "JAVA_VERSION=%%~V"
for /f "tokens=1 delims=." %%V in ("%JAVA_VERSION%") do set "JAVA_MAJOR=%%V"
if defined JAVA_MAJOR (
  if %JAVA_MAJOR% GEQ 24 set "JAVA_NATIVE_ACCESS=--enable-native-access=ALL-UNNAMED"
)
java %JAVA_NATIVE_ACCESS% --add-modules jdk.httpserver -cp "out;backend\lib\*" SmartCampusServer
pause
