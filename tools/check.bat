@echo off
rem Pocket6502 on-device check (src/androidTest/.../check): drives the real
rem engines and the real app on your phone and checks what BASIC prints back.
rem Put next to adb.exe with restore.bat, pocket6502-debug.apk and pocket6502-test.apk.
rem Most checks boot their own little disk to BASIC's ] prompt. The library
rem checks use games from your disk folder, as screenshots.bat does: Alien Mind
rem and GS Invaders in its IIgs subfolder, and Autobahn's compilation. One adds
rem pocketgscheck.po to the disk folder while it runs (the library offers UPDATE after).
rem Models whose ROMs aren't in the app are skipped.
rem
rem It changes settings and adds save states, so your app data is backed up
rem first (pocket6502-backup.tar, kept here) and put back after.
rem Stopped halfway (Ctrl+C)? Run restore.bat to put it back, and delete
rem pocketgscheck.po from the disk folder if it's still there.
rem The screen stays on while it runs (the engine checks show nothing, and a
rem locked phone hides the app); your "stay awake" setting is put back after.
rem Stopped halfway, turn Developer options > Stay awake back off if you had it off.
rem
rem   check.bat           everything (about 10 minutes; leave the phone alone)
rem   check.bat engines   the engines only (about 4 minutes)
rem   check.bat app       the app's screens and the library only
setlocal
set PKG=com.pocket6502.dev
set BACKUP=pocket6502-backup.tar
set RESULT=pocket6502-check.txt
set CHECKDIR=/sdcard/Android/data/%PKG%/files/check
set APPCHECKS=com.pocket6502.check.AppCheck,com.pocket6502.check.LibraryCheck
set WHICH=-e package com.pocket6502.check
if /i "%~1"=="engines" set WHICH=-e package com.pocket6502.check -e notClass %APPCHECKS%
if /i "%~1"=="app" set WHICH=-e class %APPCHECKS%

del /q %RESULT% pocket6502-crash.txt 2>nul
rem It puts the data back: without it the check must not start.
if not exist restore.bat goto :norestore
rem Left by a run whose data wasn't put back: its backup must not be overwritten.
if exist pocket6502-restore-pending goto :pending

echo Waiting for the phone (plug it in / allow USB debugging; Ctrl+C to give up)...
adb wait-for-device

echo Installing app and test APKs...
adb install --user 0 -r pocket6502-debug.apk || goto :failed
adb install --user 0 -r -t pocket6502-test.apk || goto :failed

echo Backing up the app's data to %BACKUP%...
adb shell am force-stop %PKG%
adb exec-out run-as %PKG% tar -cf - shared_prefs files > %BACKUP%
rem As screenshots.bat: an empty or settings-less backup stops the check before anything changes.
for %%A in (%BACKUP%) do if %%~zA==0 goto :nobackup
tar -tf %BACKUP% 2>nul | findstr /b /c:"shared_prefs" >nul || goto :nobackup
echo %DATE% %TIME% > pocket6502-restore-pending

rem 2: stay awake while on USB. A setting never changed reads "null": off.
set STAYON=0
for /f %%S in ('adb shell settings get global stay_on_while_plugged_in') do set STAYON=%%S
if "%STAYON%"=="null" set STAYON=0
adb shell settings put global stay_on_while_plugged_in 2
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

echo Checking (up to about 10 minutes; leave the phone alone).
echo The engine checks have no screen: the phone shows nothing and the app won't open until they end.
adb shell rm -rf %CHECKDIR%
adb logcat -c
adb shell am instrument -w --user 0 %WHICH% %PKG%.test/androidx.test.runner.AndroidJUnitRunner > %RESULT% 2>&1
adb shell settings put global stay_on_while_plugged_in %STAYON%

rem What a failed test saw: FAILED-<test>.jpg and .xml.
if exist check rmdir /s /q check
adb pull %CHECKDIR% check >nul 2>&1 && adb shell rm -rf %CHECKDIR%
findstr /C:"OK (" %RESULT% >nul
if errorlevel 1 (
    adb logcat -d -b crash > pocket6502-crash.txt
    echo ===== main log ===== >> pocket6502-crash.txt
    adb logcat -d -v time -b main -b system >> pocket6502-crash.txt
)

echo Putting your data back...
call restore.bat /quiet || goto :restorefailed

echo.
type %RESULT%
echo.
findstr /C:"OK (" %RESULT% >nul
if errorlevel 1 goto :checkfailed
echo PASS
goto :end

:checkfailed
echo FAIL - what failed is above and in %RESULT%;
echo   the screens at the time are in %CD%\check, the phone's log in pocket6502-crash.txt
goto :end

:nobackup
echo.
echo FAIL - couldn't back up the app's data, so the check didn't run. Nothing was changed.
goto :end

:restorefailed
echo.
echo FAIL - couldn't put your data back. Your backup is safe in %CD%\%BACKUP%.
echo Run restore.bat to try again. The check won't run until it's restored.
goto :end

:pending
echo.
echo STOP - the last run didn't put your data back (stopped halfway?).
echo Run restore.bat first: it puts back %CD%\%BACKUP%.
echo Not running, so that backup isn't overwritten.
goto :end

:norestore
echo.
echo FAIL - restore.bat isn't here, so your data couldn't be put back after. Not running.
goto :end

:failed
echo.
echo FAIL - couldn't install the APKs.

:end
pause
