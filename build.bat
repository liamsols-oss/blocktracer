@echo off
cd /d "%~dp0"
call gradlew.bat build
if errorlevel 1 (
  echo.
  echo BUILD FAILED - copy the red error text above and send it to Claude.
) else (
  echo.
  echo DONE - your mod is build\libs\blocktracer-1.0.0.jar
  explorer build\libs
)
pause
