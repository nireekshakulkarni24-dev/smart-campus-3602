@echo off
setlocal
cd /d "%~dp0"
where javac >nul 2>nul
if exist "%ProgramFiles%\Java\jdk-21\bin\javac.exe" set "PATH=%ProgramFiles%\Java\jdk-21\bin;%PATH%"
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\javac.exe" set "PATH=%ProgramFiles%\Android\Android Studio\jbr\bin;%PATH%"
where javac >nul 2>nul || (echo Java 17 JDK is required. Install a JDK and try again.& exit /b 1)
if not exist "backend\lib\opencv-4.9.0-0.jar" (echo OpenCV runtime is missing from backend\lib.& exit /b 1)
if not exist "backend\lib\zxing-core-3.5.3.jar" (echo ZXing QR library is missing from backend\lib.& exit /b 1)
if not exist out mkdir out
javac --release 17 -cp "backend\lib\*" -d out src\*.java src\main\java\com\smartcampus\model\*.java src\main\java\com\smartcampus\service\*.java src\main\java\com\smartcampus\navigation\*.java
if errorlevel 1 (echo Compilation failed.& exit /b 1)
jar --create --file SmartCampusBackend.tmp.jar --main-class SmartCampusServer -C out .
if errorlevel 1 (echo JAR packaging failed.& del SmartCampusBackend.tmp.jar 2>nul & exit /b 1)
move /y SmartCampusBackend.tmp.jar SmartCampusBackend.jar >nul 2>nul || copy /y SmartCampusBackend.tmp.jar SmartCampusBackend.jar >nul
del SmartCampusBackend.tmp.jar 2>nul
echo SmartCampusBackend.jar built. Use run-backend-jar.bat to run it with backend dependencies.
