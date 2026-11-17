@echo off
rem Pocket6502 help screenshots (src/androidTest/.../screenshots/ScreenshotTour.kt).
rem Put next to adb.exe with backup.bat, restore.bat, instrument.bat, pocket6502-debug.apk and
rem pocket6502-test.apk. A dropped USB link only pauses the tour (instrument.bat).
rem The tour drives the app on your phone, using the games in your library,
rem and saves each docs/help.html screenshot under its own file name in .\screenshots.
rem
rem It changes settings, profiles and the library as it goes, so your app data
rem is backed up first (pocket6502-backup.tar, kept here) and put back after.
rem Stopped halfway (Ctrl+C)? Run restore.bat to put it back.
rem The tour keeps the screen on while it runs (a locked phone hides the app);
rem no phone setting is changed.
rem
rem Some shots only:  screenshots.bat 05,16   (the start of their file names)
rem The C64's only:   screenshots.bat c64     (theirs all start c64-, from the C64GAMES folder)
setlocal
set PKG=com.pocket6502.dev
set ARGS=
rem %* as typed: %1 would stop at the first comma (cmd splits on them).
set SHOTS=%*
if defined SHOTS set ARGS=-e shots %SHOTS: =,%

del /q pocket6502-tour.txt 2>nul
if not exist instrument.bat (
    echo FAIL - instrument.bat isn't here. Not running.
    goto :end
)

echo Waiting for the phone (plug it in / allow USB debugging; Ctrl+C to give up)...
adb wait-for-device
call backup.bat || goto :nobackup

echo Installing app and test APKs...
adb install --user 0 -r pocket6502-debug.apk || goto :failed
adb install --user 0 -r -t pocket6502-test.apk || goto :failed

rem The tour keeps the screen on itself once it runs (as check.bat's checks do);
rem it has to be on, and unlocked, to start.
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

echo Taking screenshots (several minutes; leave the phone alone)...
rem Cleared so tour-log.txt has this run only.
adb logcat -c
call instrument.bat pocket6502-tour.txt 40 "--user 0 %ARGS% -e class com.pocket6502.screenshots.ScreenshotTour %PKG%.test/androidx.test.runner.AndroidJUnitRunner"

rem The phone has dropped off USB here before (2026-10-29, twice): wait for it,
rem try again, and only take the shots off the phone once they're on the PC.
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
echo FAIL - no backup of the app's data (the reason is above), so the tour didn't run. Nothing was changed.
goto :end

:restorefailed
echo.
echo FAIL - couldn't put your data back. Your backup is safe in %CD%\pocket6502-backup.tar.
echo Run restore.bat to try again. The tour won't run until it's restored.
goto :end

:failed
echo.
echo FAIL - couldn't install the APKs. Putting your data back...
call restore.bat /quiet || goto :restorefailed

:end
pause
