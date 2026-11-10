@echo off
rem Pocket6502 on-device smoke test (src/androidTest/.../LaunchSmokeTest.kt).
rem Put next to adb.exe with instrument.bat, pocket6502-debug.apk and pocket6502-test.apk.
rem A dropped USB link only pauses the test (instrument.bat).
rem Installs over the existing app (-r): saves and settings are kept.
rem Never uninstalls (Gradle's connectedAndroidTest would, wiping your data).

rem Logs from an earlier run would look like a new failure.
del /q pocket6502-smoke.txt pocket6502-crash.txt 2>nul
if not exist instrument.bat (
    echo FAIL - instrument.bat isn't here. Not running.
    goto :end
)

echo Waiting for the phone (plug it in / allow USB debugging; Ctrl+C to give up)...
adb wait-for-device

echo Installing app and test APKs...
adb install --user 0 -r pocket6502-debug.apk || goto :failed
adb install --user 0 -r -t pocket6502-test.apk || goto :failed

adb logcat -c
echo Running smoke tests (about 15 seconds)...
call instrument.bat pocket6502-smoke.txt 5 "--user 0 -e class com.pocket6502.LaunchSmokeTest com.pocket6502.dev.test/androidx.test.runner.AndroidJUnitRunner"
type pocket6502-smoke.txt

findstr /C:"OK (" pocket6502-smoke.txt >nul
if errorlevel 1 goto :failed
echo.
echo PASS
goto :end

:failed
adb wait-for-device
adb logcat -d -b crash > pocket6502-crash.txt
echo ===== main log ===== >> pocket6502-crash.txt
adb logcat -d -v time -b main -b system >> pocket6502-crash.txt
echo.
echo FAIL - details saved to pocket6502-smoke.txt and pocket6502-crash.txt

:end
pause
