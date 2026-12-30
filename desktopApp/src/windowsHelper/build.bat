@echo off
rem build.bat SOURCE FOLDER : compiles SOURCE into a program in FOLDER, with the C++ tools of Visual Studio.
setlocal
set "finder=%ProgramFiles(x86)%\Microsoft Visual Studio\Installer\vswhere.exe"
set "studio="
if exist "%finder%" for /f "usebackq delims=" %%i in (`"%finder%" -latest -products * -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath`) do set "studio=%%i"
if not defined studio (
  echo Visual Studio with C++ is missing, so this build cannot show what other apps play.
  if defined CI exit /b 1
  exit /b 0
)
call "%studio%\VC\Auxiliary\Build\vcvars64.bat" >nul
if not exist "%~2" mkdir "%~2"
if not exist "%TEMP%\clickwheel" mkdir "%TEMP%\clickwheel"
rem A program of the Windows kind opens no console window. /MT leaves nothing else to install.
cl /nologo /std:c++20 /EHsc /O2 /W3 /MT /utf-8 "/Fo%TEMP%\clickwheel\%~n1.obj" "/Fe%~2\%~n1.exe" "%~1" /link /SUBSYSTEM:WINDOWS /ENTRY:mainCRTStartup WindowsApp.lib ole32.lib shell32.lib
