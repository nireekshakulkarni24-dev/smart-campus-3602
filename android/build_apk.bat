@echo off
setlocal
cd /d "%~dp0"
if not defined JAVA_HOME (
  if exist "%ProgramFiles%\Java\jdk-21" set "JAVA_HOME=%ProgramFiles%\Java\jdk-21"
  if exist "%ProgramFiles%\Microsoft\jdk-17.0.20.101-hotspot" set "JAVA_HOME=%ProgramFiles%\Microsoft\jdk-17.0.20.101-hotspot"
)
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
if exist "gradlew.bat" (
  call gradlew.bat assembleDebug --stacktrace
) else (
  gradle assembleDebug --stacktrace
)
