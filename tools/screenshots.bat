@echo off
rem Pocket6502 help screenshots (src/androidTest/.../screenshots/ScreenshotTour.kt).
rem Put next to adb.exe with restore.bat, pocket6502-debug.apk and pocket6502-test.apk.
rem The tour drives the app on your phone, using the games in your library,
rem and saves each docs/help.html screenshot under its own file name in .\screenshots.
rem
rem It changes settings, profiles and the library as it goes, so your app data
rem is backed up first (pocket6502-backup.tar, kept here) and put back after.
rem Stopped halfway (Ctrl+C)? Run restore.bat to put it back.
rem
rem Some shots only:  screenshots.bat 05,16   (the start of their file names)
setlocal
set PKG=com.pocket6502.dev
set BACKUP=pocket6502-backup.tar
set ARGS=
rem %* as typed: %1 would stop at the first comma (cmd splits on them).
set SHOTS=%*
if defined SHOTS set ARGS=-e shots %SHOTS: =,%

del /q pocket6502-tour.txt 2>nul
rem It puts the data back: without it the tour must not start.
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
rem A backup that doesn't read back would put nothing back: stop before the tour changes anything.
rem Windows' tar reads an empty file as a good (empty) archive, so check the size, and that
rem the settings are in it.
for %%A in (%BACKUP%) do if %%~zA==0 goto :nobackup
tar -tf %BACKUP% 2>nul | findstr /b /c:"shared_prefs" >nul || goto :nobackup
echo %DATE% %TIME% > pocket6502-restore-pending

echo Taking screenshots (several minutes; leave the phone alone)...
rem Cleared so tour-log.txt has this run only.
adb logcat -c
adb shell am instrument -w --user 0 %ARGS% -e class com.pocket6502.screenshots.ScreenshotTour com.pocket6502.dev.test/androidx.test.runner.AndroidJUnitRunner > pocket6502-tour.txt 2>&1

rem The phone has dropped off USB here (2026-10-29, twice): wait for it, try
rem again, and only take the shots off the phone once they're on the PC.
set SHOTDIR=/sdcard/Android/data/%PKG%/files/screenshots
set PULLS=0
:pull
set /a PULLS+=1
adb wait-for-device
rem A second try into an existing folder would land in screenshots\screenshots.
if exist screenshots rmdir /s /q screenshots
adb pull %SHOTDIR% screenshots >nul && goto :pulled
if %PULLS% lss 3 (
    echo Copying the screenshots off the phone failed; trying again...
    timeout /t 3 /nobreak >nul
    goto :pull
)
echo.
echo FAIL - couldn't copy the screenshots off the phone. They're still on it, in
echo   %SHOTDIR%
echo Once it's connected:  adb pull %SHOTDIR% screenshots
echo.
goto :afterpull
:pulled
adb shell rm -rf %SHOTDIR%
:afterpull
rem The tour's own log: how long each close took, and what held up a slow one.
if not exist screenshots mkdir screenshots
adb logcat -d -s ScreenshotTour:* > screenshots\tour-log.txt

echo Putting your data back...
call restore.bat /quiet || goto :restorefailed

echo.
if exist screenshots\report.txt (type screenshots\report.txt) else (type pocket6502-tour.txt)
echo.
echo Screenshots are in %CD%\screenshots
goto :end

:nobackup
echo.
echo FAIL - couldn't back up the app's data, so the tour didn't run. Nothing was changed.
goto :end

:restorefailed
echo.
echo FAIL - couldn't put your data back. Your backup is safe in %CD%\%BACKUP%.
echo Run restore.bat to try again. The tour won't run until it's restored.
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
