@echo off
setlocal
cd /d "%~dp0"
echo =====================================
echo    LabSync v36.21 - English Edition
echo =====================================
echo.
where mvn >nul 2>&1
if errorlevel 1 (
  echo Maven is not available on PATH. Use Clean and Build in NetBeans.
  pause
  exit /b 1
)
call mvn clean javafx:run
if errorlevel 1 (
  echo.
  echo Launch failed. Check JDK 17+, Maven and config\db.properties.
  pause
  exit /b 1
)
endlocal
