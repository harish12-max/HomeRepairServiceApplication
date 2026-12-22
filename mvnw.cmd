@echo off
setlocal EnableExtensions

set "SCRIPT_DIR=%~dp0"
set "MAVEN_VERSION=3.10.2"
set "DIST_ROOT=%USERPROFILE%\.m2\wrapper\dists\apache-maven-%MAVEN_VERSION%-bin"
set "DIST_URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%MAVEN_VERSION%/apache-maven-%MAVEN_VERSION%-bin.zip"

rem Read distributionUrl from .mvn\wrapper\maven-wrapper.properties if present
set "PROPS_FILE=%SCRIPT_DIR%.mvn\wrapper\maven-wrapper.properties"
if not exist "%PROPS_FILE%" goto :find_cached
for /f "usebackq tokens=1,* delims==" %%A in ("%PROPS_FILE%") do (
    if "%%A"=="distributionUrl" set "DIST_URL=%%B"
)

:find_cached
set "MVN_CMD="

rem 1. Reuse already-cached Maven Wrapper distribution in %USERPROFILE%\.m2\wrapper\dists
if not exist "%DIST_ROOT%" goto :check_path_mvn
for /f "delims=" %%F in ('dir /b /s "%DIST_ROOT%\mvn.cmd" 2^>nul') do (
    set "MVN_CMD=%%F"
    goto :ensure_java_home
)

:check_path_mvn
rem 2. Fallback to globally installed mvn.cmd on PATH
for /f "delims=" %%F in ('where mvn.cmd 2^>nul') do (
    set "MVN_CMD=%%F"
    goto :ensure_java_home
)

:download_maven
rem 3. Download and extract Maven distribution defined in maven-wrapper.properties
echo Downloading Apache Maven %MAVEN_VERSION% from %DIST_URL% ...
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $dest=Join-Path $env:DIST_ROOT 'manual'; New-Item -ItemType Directory -Force -Path $dest | Out-Null; $zip=Join-Path $env:TEMP 'apache-maven-wrapper.zip'; Invoke-WebRequest -Uri $env:DIST_URL -OutFile $zip; Expand-Archive -Path $zip -DestinationPath $dest -Force; Remove-Item $zip -Force"
if errorlevel 1 (
    echo Failed to download Apache Maven from %DIST_URL%.
    exit /b 1
)
for /f "delims=" %%F in ('dir /b /s "%DIST_ROOT%\mvn.cmd" 2^>nul') do (
    set "MVN_CMD=%%F"
    goto :ensure_java_home
)
echo Could not locate mvn.cmd after extracting Apache Maven.
exit /b 1

:ensure_java_home
if defined JAVA_HOME goto :run_mvn
for /f "tokens=2 delims==" %%A in ('java -XshowSettings:properties -version 2^>^&1 ^| findstr /c:"java.home ="') do (
    for /f "tokens=*" %%B in ("%%A") do set "JAVA_HOME=%%B"
)

:run_mvn
if not exist "%MVN_CMD%" (
    echo Unable to find mvn.cmd at "%MVN_CMD%".
    exit /b 1
)
call "%MVN_CMD%" %*
exit /b %ERRORLEVEL%
