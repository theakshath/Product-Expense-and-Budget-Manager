@echo off
cd /d "%~dp0"
set "JDK=C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot\bin"
if not exist out mkdir out
powershell -NoProfile -Command "$files = Get-ChildItem -Path src -Recurse -Filter '*.java' | ForEach-Object { $_.FullName }; & '%JDK%\javac.exe' --release 21 -encoding UTF-8 -d out $files"
if errorlevel 1 (
    pause
    exit /b 1
)
"%JDK%\java.exe" -cp out com.expensemanager.Main
pause
