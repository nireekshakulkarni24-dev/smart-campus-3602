@echo off
set "JAVA_HOME=C:\Program Files\Microsoft\jdk-17.0.20.101-hotspot"
set "GRADLE_USER_HOME=C:\Users\Nireeksha\Desktop\android_tools\.gradle"
set "ANDROID_HOME=C:\Users\Nireeksha\Desktop\android_tools\sdk"
set "PATH=%JAVA_HOME%\bin;%PATH%"
cd /d "%~dp0"
call "C:\Users\Nireeksha\Desktop\android_tools\gradle\bin\gradle.bat" assembleDebug --offline --stacktrace
