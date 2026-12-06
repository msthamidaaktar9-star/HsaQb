@echo off
set GRADLE_VERSION=9.6.0
where gradle >nul 2>nul
if %ERRORLEVEL% EQU 0 (
  gradle %*
  exit /b %ERRORLEVEL%
)
set GRADLE_HOME_LOCAL=%USERPROFILE%\.gradle\mindnest-gradle\gradle-%GRADLE_VERSION%
if not exist "%GRADLE_HOME_LOCAL%\bin\gradle.bat" (
  if not exist "%USERPROFILE%\.gradle\mindnest-gradle" mkdir "%USERPROFILE%\.gradle\mindnest-gradle"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ProgressPreference='SilentlyContinue'; Invoke-WebRequest 'https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip' -OutFile '%USERPROFILE%\.gradle\mindnest-gradle\gradle.zip'; Expand-Archive -Force '%USERPROFILE%\.gradle\mindnest-gradle\gradle.zip' '%USERPROFILE%\.gradle\mindnest-gradle'"
  if errorlevel 1 exit /b 1
)
call "%GRADLE_HOME_LOCAL%\bin\gradle.bat" %*
