@echo off
REM Set up Gradle environment
set GRADLE_HOME=C:\gradle-8.1.1
set PATH=C:\gradle-8.1.1\bin;%PATH%

REM Change to project directory
cd /d "%~dp0"

REM Run gradle with all arguments passed through
gradle %*
