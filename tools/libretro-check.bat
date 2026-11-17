@echo off
rem The libretro engine's phone check (shared/libretro/src/androidTest/.../EngineProcessPhoneTest.kt):
rem a game in a real engine process, with the PC tests' fake core.
rem Put next to adb.exe with instrument.bat and libretro-check.apk.
rem The check is its own app (com.rainbowdev.pocket.libretro.test): Pocket6502 and its saves aren't touched.
rem One test crashes the fake core on purpose; the phone may say the check app stopped.

rem Logs from an earlier run would look like a new failure.
del /q libretro-check.txt libretro-crash.txt 2>nul
if not exist instrument.bat (
    echo FAIL - instrument.bat isn't here. Not running.
    goto :end
)

echo Waiting for the phone (plug it in / allow USB debugging; Ctrl+C to give up)...
adb wait-for-device

echo Installing the check...
adb install --user 0 -r -t libretro-check.apk || goto :failed

adb logcat -c
echo Running the libretro check (about 30 seconds)...
call instrument.bat libretro-check.txt 5 "--user 0 com.rainbowdev.pocket.libretro.test/androidx.test.runner.AndroidJUnitRunner"
type libretro-check.txt

findstr /C:"OK (" libretro-check.txt >nul
if errorlevel 1 goto :failed
echo.
echo PASS
goto :end

:failed
adb wait-for-device
adb logcat -d -b crash > libretro-crash.txt
echo ===== main log ===== >> libretro-crash.txt
adb logcat -d -v time -b main -b system >> libretro-crash.txt
echo.
echo FAIL - details saved to libretro-check.txt and libretro-crash.txt

:end
pause
