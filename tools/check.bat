@echo off
rem Pocket6502 on-device check (src/androidTest/.../check): drives the real
rem engines and the real app on your phone and checks what BASIC prints back.
rem Put next to adb.exe with backup.bat, restore.bat, instrument.bat, pocket6502-debug.apk and
rem pocket6502-test.apk. A dropped USB link only pauses the checks (instrument.bat).
rem Most checks boot their own little disk to BASIC's ] prompt. The library
rem checks use games from your disk folder, as screenshots.bat does: Alien Mind
rem and GS Invaders in its IIgs subfolder, and Autobahn's compilation. Two add
rem a disk of their own to the disk folder while they run, pocketgscheck.po and
rem pocketsyscheck.po (the library offers UPDATE after).
rem Models whose ROMs aren't in the app are skipped.
rem
rem It changes settings and adds save states, so your app data is backed up
rem first (pocket6502-backup.tar, kept here) and put back after.
rem Its window closed, or the USB link never came back? Run check.bat again (the same
rem way): it offers to pick that check up from the phone, then puts your data back.
rem To give up on it instead, run restore.bat, and delete pocketgscheck.po and
rem pocketsyscheck.po from the disk folder if they're still there.
rem A few app checks need the app just opened, before any machine has run in it
rem (FreshAppCheck): they run first, on their own (pocket6502-check-fresh.txt).
rem The checks keep the screen on themselves while they run (a locked phone
rem hides the app); no phone setting is changed.
rem
rem   check.bat           everything (about 20 minutes; leave the phone alone)
rem   check.bat engines   the engines only (about 4 minutes)
rem   check.bat app       the app's screens and the library only
rem   check.bat c64       the C64 in the app only (a few minutes)
rem   check.bat controller  moving through the app with a controller's d-pad only (a minute)
rem   check.bat online    the Asimov Library against the live mirror only (needs the internet;
rem                       downloads a2sudoku.dsk into the disk folder and deletes it after)
setlocal
set PKG=com.pocket6502.dev
set RUNNER=%PKG%.test/androidx.test.runner.AndroidJUnitRunner
set RESULT=pocket6502-check.txt
set FRESHRESULT=pocket6502-check-fresh.txt
set FRESHCHECK=com.pocket6502.check.FreshAppCheck
set CHECKDIR=/sdcard/Android/data/%PKG%/files/check
set C64CHECK=com.pocket6502.check.C64Check
set CONTROLLERCHECK=com.pocket6502.check.ControllerCheck
set APPCHECKS=com.pocket6502.check.AppCheck,com.pocket6502.check.LibraryCheck,com.pocket6502.check.SystemDiskCheck,com.pocket6502.check.ProfileCheck,com.pocket6502.check.InputCheck,com.pocket6502.check.ToolbarCheck,%CONTROLLERCHECK%,%C64CHECK%
set ONLINECHECK=com.pocket6502.check.OnlineCheck
set FRESH=1
set WHICH=-e package com.pocket6502.check -e notClass %FRESHCHECK%,%ONLINECHECK%
if /i "%~1"=="engines" set WHICH=-e package com.pocket6502.check -e notClass %APPCHECKS%,%FRESHCHECK%,%ONLINECHECK%
if /i "%~1"=="engines" set FRESH=
if /i "%~1"=="app" set WHICH=-e class %APPCHECKS%
if /i "%~1"=="c64" set WHICH=-e class %C64CHECK%
if /i "%~1"=="c64" set FRESH=
if /i "%~1"=="controller" set WHICH=-e class %CONTROLLERCHECK%
if /i "%~1"=="controller" set FRESH=
if /i "%~1"=="online" set WHICH=-e class %ONLINECHECK%
if /i "%~1"=="online" set FRESH=

if not exist instrument.bat (
    echo FAIL - instrument.bat isn't here. Not running.
    goto :end
)
rem Left by a run whose data wasn't put back: its check may still be on the phone.
set REJOIN=
if exist pocket6502-restore-pending (
    echo The last run didn't put your data back: its check may still be on the phone.
    choice /m "Pick that check up from the phone (N: stop; restore.bat gives up on it)"
    if errorlevel 2 goto :end
    set REJOIN=rejoin
)
rem A part whose report is here is done: started again, it would end the part still running.
if not defined REJOIN del /q %RESULT% %FRESHRESULT% 2>nul
del /q pocket6502-crash.txt 2>nul

echo Waiting for the phone (plug it in / allow USB debugging; Ctrl+C to give up)...
adb wait-for-device
if defined REJOIN goto :rejoin
call backup.bat || goto :nobackup

echo Installing app and test APKs...
adb install --user 0 -r pocket6502-debug.apk || goto :failed
adb install --user 0 -r -t pocket6502-test.apk || goto :failed

rem The checks keep the screen on themselves once they run; it has to be on, and unlocked, to start.
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

echo Started at %TIME:~0,8%. Checking (about 20 minutes; leave the phone alone).
echo The engine checks have no screen: the phone shows nothing and the app won't open until they end.
adb shell rm -rf %CHECKDIR%
adb logcat -c
goto :run

:rejoin
echo Picking the check up from the phone at %TIME:~0,8% (leave the phone alone).
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

:run
rem Each am instrument starts the app's process afresh.
if defined FRESH if not exist %FRESHRESULT% call instrument.bat %FRESHRESULT% 10 "--user 0 -e class %FRESHCHECK% %RUNNER%" %REJOIN%
if not exist %RESULT% call instrument.bat %RESULT% 60 "--user 0 %WHICH% %RUNNER%" %REJOIN%

rem What a failed test saw: FAILED-<test>.jpg and .xml.
if exist check rmdir /s /q check
rem The USB link may have dropped as the run ended: wait for it to come back.
adb wait-for-device
adb pull %CHECKDIR% check >nul 2>&1 && adb shell rm -rf %CHECKDIR%
set PASSED=1
findstr /C:"OK (" %RESULT% >nul || set PASSED=
if not defined FRESH goto :judged
findstr /C:"OK (" %FRESHRESULT% >nul || set PASSED=
:judged
if not defined PASSED (
    adb logcat -d -b crash > pocket6502-crash.txt
    echo ===== main log ===== >> pocket6502-crash.txt
    adb logcat -d -v time -b main -b system >> pocket6502-crash.txt
)

echo Putting your data back...
call restore.bat /quiet || goto :restorefailed

echo.
if defined FRESH type %FRESHRESULT%
type %RESULT%
echo.
if not defined PASSED goto :checkfailed
echo PASS
goto :end

:checkfailed
echo FAIL - what failed is above and in %RESULT% (and %FRESHRESULT%);
echo   the screens at the time are in %CD%\check, the phone's log in pocket6502-crash.txt
goto :end

:nobackup
echo.
echo FAIL - no backup of the app's data (the reason is above), so the check didn't run. Nothing was changed.
goto :end

:restorefailed
echo.
echo FAIL - couldn't put your data back. Your backup is safe in %CD%\pocket6502-backup.tar.
echo Run restore.bat to try again. The check won't run until it's restored.
goto :end

:failed
echo.
echo FAIL - couldn't install the APKs. Putting your data back...
call restore.bat /quiet || goto :restorefailed

:end
pause
