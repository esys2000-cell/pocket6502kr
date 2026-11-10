@echo off
rem Pocket6502 upgrade check: this build installed over what 0.9.0 stored
rem (SHARED_MODULES_DESIGN.md section 6). 0.9.0 makes the data itself
rem (UpgradeSeed: settings, profiles, saves, the library, ROMs, words), then this
rem build goes on over it and checks each of them reads as before (UpgradeCheck).
rem Put next to adb.exe with backup.bat, restore.bat, instrument.bat, pocket6502-debug.apk and
rem pocket6502-test.apk (this build), and pocket6502-0.9.0-debug.apk and
rem pocket6502-0.9.0-seed.apk (tools/build_upgrade_seed.sh).
rem
rem Your app data is backed up first (pocket6502-backup.tar, kept here) and put back
rem after. The seed puts three disks of its own into your disk folder
rem (pocket6502-upgrade-*); the check takes them out again. It uses Alien Mind in
rem the IIgs subfolder, as check.bat does, and needs both IIgs ROMs.
rem A dropped USB link only pauses the checks (instrument.bat).
rem Stopped halfway (Ctrl+C)? Install pocket6502-debug.apk, then run restore.bat.
rem About 3 minutes (building 0.9.0's title cards is most of it); leave the phone alone.
setlocal
set PKG=com.pocket6502.dev
set RUNNER=%PKG%.test/androidx.test.runner.AndroidJUnitRunner
set SEEDRESULT=pocket6502-upgrade-seed.txt
set RESULT=pocket6502-upgrade.txt
set CHECKDIR=/sdcard/Android/data/%PKG%/files/check
set SEEDDIR=/sdcard/Android/data/%PKG%/files/upgrade
rem Where the seed finds what the phone had (its disk folder, its ROMs): UpgradeSeed.BEFORE.
set BEFORE=upgrade_before

del /q %SEEDRESULT% %RESULT% pocket6502-crash.txt 2>nul
for %%F in (instrument.bat pocket6502-0.9.0-debug.apk pocket6502-0.9.0-seed.apk pocket6502-debug.apk pocket6502-test.apk) do (
    if not exist %%F (
        echo FAIL - %%F isn't here. Not running.
        goto :end
    )
)

echo Waiting for the phone (plug it in / allow USB debugging; Ctrl+C to give up)...
adb wait-for-device
call backup.bat || goto :nobackup

echo Clearing the app's data for 0.9.0 (it's in the backup)...
adb shell am force-stop %PKG%
adb shell run-as %PKG% sh -c "'rm -rf %BEFORE% cache && mkdir %BEFORE% && mv shared_prefs files %BEFORE%/'" || goto :failed
adb shell rm -rf %SEEDDIR% %CHECKDIR%

echo Installing 0.9.0 and its seed...
rem 0.9.0 is an older version than this build: -d lets it in (debug builds only).
adb install --user 0 -r -d pocket6502-0.9.0-debug.apk || goto :failed
adb install --user 0 -r -d -t pocket6502-0.9.0-seed.apk || goto :failed

adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
echo Started at %TIME:~0,8%. 0.9.0 is making its data (about a minute)...
adb logcat -c
call instrument.bat %SEEDRESULT% 15 "--user 0 -e class com.pocket6502.upgrade.UpgradeSeed %RUNNER%"
rem The USB link may have dropped as the seed ended: wait for it to come back.
adb wait-for-device
adb shell run-as %PKG% rm -rf %BEFORE%
findstr /C:"OK (" %SEEDRESULT% >nul || goto :seedfailed

echo Installing this build over it...
adb install --user 0 -r pocket6502-debug.apk || goto :failed
adb install --user 0 -r -t pocket6502-test.apk || goto :failed
echo Checking what 0.9.0 stored (under a minute)...
call instrument.bat %RESULT% 15 "--user 0 -e class com.pocket6502.upgrade.UpgradeCheck %RUNNER%"

if exist check rmdir /s /q check
rem The USB link may have dropped as the run ended: wait for it to come back.
adb wait-for-device
adb pull %CHECKDIR% check >nul 2>&1 && adb shell rm -rf %CHECKDIR%
set PASSED=1
findstr /C:"OK (" %RESULT% >nul || set PASSED=
if not defined PASSED call :savelog
call :putback || goto :end
echo.
type %RESULT%
echo.
if not defined PASSED goto :checkfailed
echo PASS
goto :end

:seedfailed
call :savelog
call :putback || goto :end
echo.
type %SEEDRESULT%
echo.
echo FAIL - 0.9.0 couldn't make its data (above, and in %SEEDRESULT%); this build wasn't checked.
echo   The phone's log is in pocket6502-crash.txt
goto :end

:checkfailed
echo FAIL - what differs is above and in %RESULT%;
echo   the screen at the time is in %CD%\check, the phone's log in pocket6502-crash.txt
goto :end

rem This build back on, then the backup: 0.9.0 can't read what this build stored.
:putback
echo Putting this build and your data back...
adb wait-for-device
adb install --user 0 -r pocket6502-debug.apk || goto :putbackfailed
call restore.bat /quiet || goto :putbackfailed
exit /b 0

:putbackfailed
echo.
echo FAIL - couldn't put this build and your data back. Your backup is safe in %CD%\pocket6502-backup.tar.
echo Install pocket6502-debug.apk, then run restore.bat. check.bat won't run until it's restored.
exit /b 1

:savelog
adb logcat -d -b crash > pocket6502-crash.txt
echo ===== main log ===== >> pocket6502-crash.txt
adb logcat -d -v time -b main -b system >> pocket6502-crash.txt
exit /b 0

:failed
echo.
echo FAIL - adb couldn't clear the app's data or install an APK (the reason is above).
call :putback
goto :end

:nobackup
echo.
echo FAIL - no backup of the app's data (the reason is above), so nothing ran. Nothing was changed.

:end
pause
