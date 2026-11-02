@echo off
rem Pocket6502 keyboard trace: for a key the game loses (e.g. Zork's first letter).
rem Put next to adb.exe with pocket6502-debug.apk (a debug build: the trace is off in release).
rem Installs over the existing app (-r): saves and settings are kept.

del /q pocket6502-keys.txt 2>nul

echo Waiting for the phone (plug it in / allow USB debugging; Ctrl+C to give up)...
adb wait-for-device

echo Installing the app...
adb install --user 0 -r pocket6502-debug.apk || goto :failed

adb logcat -c
echo.
echo Now on the phone:
echo   1. Start the game and get to its prompt.
echo   2. Send one command with WORDS (e.g. OPEN MAILBOX).
echo   3. Type the same command with the FULL keyboard.
echo   4. Copy it, then INPUT - PASTE it.
echo Then come back here.
echo.
pause

adb logcat -d -v time -s Pocket6502Keys:* Pocket6502:* > pocket6502-keys.txt
echo.
echo Saved to pocket6502-keys.txt
goto :end

:failed
echo.
echo FAIL - couldn't install pocket6502-debug.apk

:end
pause
