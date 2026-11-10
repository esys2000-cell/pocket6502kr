@echo off
rem Puts back the app data screenshots.bat or check.bat backed up (pocket6502-backup.tar),
rem e.g. after a tour or check that was stopped halfway. Put next to adb.exe.
rem Whatever the app saved since the backup is replaced by the backup.
rem screenshots.bat and check.bat run it with /quiet: no questions, no pause.
setlocal
set PKG=com.pocket6502.dev
set BACKUP=pocket6502-backup.tar
set QUIET=
if /i "%~1"=="/quiet" set QUIET=1

if not exist %BACKUP% (
    echo No %BACKUP% here: nothing to put back.
    goto :failed
)
rem A broken backup would wipe the app's data and put nothing back.
tar -tf %BACKUP% >nul 2>&1 || (
    echo %BACKUP% doesn't read back as a backup: not using it.
    goto :failed
)

if not defined QUIET (
    echo This puts the app's data back as it was when %BACKUP% was made:
    for %%F in (%BACKUP%) do echo   %%~tF
    echo Anything saved in the app since then is replaced.
    choice /m "Put it back"
    if errorlevel 2 goto :cancelled
)
rem The USB link may have dropped at the end of a run: wait for it to come back.
echo Waiting for the phone...
adb wait-for-device

echo Putting your data back...
adb shell am force-stop %PKG%
adb push %BACKUP% /data/local/tmp/%BACKUP% >nul || goto :failed
adb shell "run-as %PKG% rm -rf shared_prefs files && cat /data/local/tmp/%BACKUP% | run-as %PKG% tar -xf -" || goto :failed
adb shell rm /data/local/tmp/%BACKUP%
del /q pocket6502-restore-pending 2>nul
echo Done: your data is back.
if not defined QUIET pause
exit /b 0

:cancelled
echo Nothing changed.
if not defined QUIET pause
exit /b 1

:failed
echo FAIL - your data wasn't put back. The backup is still in %CD%\%BACKUP%.
if not defined QUIET pause
exit /b 1
