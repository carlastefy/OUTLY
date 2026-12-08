@echo off
setlocal DisableDelayedExpansion
where py >nul 2>nul
if errorlevel 1 (
  echo Python 3 is required. Install it with the Python launcher.
  exit /b 1
)
py -3 "%~dp0demo.py" %*
exit /b %errorlevel%
