@echo off
REM ------------------------------------------------------------------
REM  LendLoop launcher (Windows)
REM  Builds the application the first time, then starts it.
REM  Requires Java 17+ on the PATH and a running MySQL 8 server.
REM ------------------------------------------------------------------
cd /d "%~dp0"

if not exist "target\LendLoop.jar" (
    echo Building LendLoop for the first time, please wait...
    call mvnw.cmd -q -DskipTests package
    if errorlevel 1 (
        echo.
        echo Build failed. See the messages above.
        pause
        exit /b 1
    )
)

start "LendLoop" javaw -jar "target\LendLoop.jar"
