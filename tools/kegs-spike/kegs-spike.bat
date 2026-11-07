@echo off
rem KEGS spike (Apple IIgs test app) on the phone.
rem Put next to adb.exe with kegs-spike-debug.apk, APPLE2GS-ROM03.bin and XMAS_DEMO.gz.
rem Installs the test app (separate from Pocket6502), copies the ROM and disk
rem into its storage (no file picker needed) and starts it.
rem   kegs-spike.bat        install, copy files, start
rem   kegs-spike.bat log    save the app's kegs.log and logcat next to this file

set PKG=com.pocket6502.kegsspike

echo Waiting for the phone (plug it in / allow USB debugging; Ctrl+C to give up)...
adb wait-for-device

if /i "%1"=="log" goto :log
if /i "%1"=="files" goto :files

for %%F in (kegs-spike-debug.apk APPLE2GS-ROM03.bin XMAS_DEMO.gz) do (
    if not exist %%F (
        echo Missing %%F - put it next to this file.
        goto :failed
    )
)

echo Installing the test app...
adb install --user 0 -r kegs-spike-debug.apk || goto :failed

echo Copying the ROM and the demo disk...
adb shell am force-stop %PKG%
adb push APPLE2GS-ROM03.bin /data/local/tmp/kegs-rom.bin >nul || goto :failed
adb push XMAS_DEMO.gz /data/local/tmp/kegs-disk.gz >nul || goto :failed
rem Each command is one quoted string, so the phone's shell (not cmd) sees
rem the inner quotes and the *. Old copies are deleted first: the app boots
rem the first disk.* it finds, and cp keeps a read-only source's mode, which
rem would block overwriting it next time.
adb shell "run-as %PKG% sh -c 'mkdir -p files && rm -f files/rom.bin files/disk.*'" || goto :failed
adb shell "run-as %PKG% sh -c 'cp /data/local/tmp/kegs-rom.bin files/rom.bin && cp /data/local/tmp/kegs-disk.gz files/disk.gz && chmod 600 files/rom.bin files/disk.gz && ls -l files'" || goto :failed
adb shell rm -f /data/local/tmp/kegs-rom.bin /data/local/tmp/kegs-disk.gz

rem Every disk image next to this file also goes to the phone's
rem Download/KEGS folder, so the app's "Files" button has something to pick.
echo Copying disk images to Download/KEGS on the phone (for the Files button)...
adb shell mkdir -p /sdcard/Download/KEGS
for %%F in (*.2mg *.po *.dsk *.do *.nib *.woz *.gz *.hdv *.shk *.sdk) do (
    echo   %%F
    adb push "%%F" "/sdcard/Download/KEGS/%%F" >nul
)
adb push APPLE2GS-ROM03.bin /sdcard/Download/KEGS/APPLE2GS-ROM03.bin >nul
call :scan

echo Starting KEGS spike...
adb logcat -c
adb shell am start -n %PKG%/.MainActivity >nul || goto :failed
echo.
echo Started. Tap the screen when the demo says CLICK MOUSE.
echo Buttons at the bottom: Keyboard (soft keyboard), Esc, Return, arrows,
echo Open Apple / Option / Ctrl (held while pressed), Ctrl-Reset, Reboot
echo (Ctrl-Open Apple-Reset), Power (switch the IIgs off and on), Files.
echo A USB/Bluetooth keyboard or the gamepad (D-pad = arrows, A/B = Open
echo Apple/Option) works too.
echo Afterwards run:  kegs-spike.bat log
goto :end

:log
adb exec-out run-as %PKG% cat files/kegs.log > kegs.log
adb logcat -d -v time -s KegsSpike:* AndroidRuntime:* DEBUG:* > kegs-logcat.txt
adb logcat -d -b crash >> kegs-logcat.txt
echo Saved kegs.log and kegs-logcat.txt
echo.
echo Timing (every 5 s):
findstr /C:"frames made" /C:"frames shown" kegs-logcat.txt
goto :end

:files
echo On the phone in Download/KEGS:
adb shell ls -l /sdcard/Download/KEGS
call :scan
goto :end

rem Files pushed with adb are not in Android's media index until it is
rem rescanned, and the picker's Downloads view only shows indexed files.
rem Newer Android: scan_volume. Older: the per-file broadcast. Errors from
rem the one this phone doesn't support are hidden.
:scan
echo Asking Android to index Download/KEGS...
adb shell content call --uri content://media --method scan_volume --arg external_primary >nul 2>&1
for %%F in (*.2mg *.po *.dsk *.do *.nib *.woz *.gz *.hdv *.shk *.sdk APPLE2GS-ROM03.bin) do (
    adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file:///sdcard/Download/KEGS/%%F" >nul 2>&1
)
exit /b 0

:failed
echo.
echo FAIL

:end
pause
