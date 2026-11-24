@echo off
rem The Amiga spike on the phone (SHARED_MODULES_DESIGN.md section 17):
rem Amiberry's libretro core in a headless runner, over adb. Nothing is
rem installed and Pocket6502 isn't touched: everything goes to
rem /data/local/tmp/amiga-spike on the phone.
rem
rem   amiga-spike.bat <model> <game file> [<presses> <from> <to>]
rem
rem Without presses: 36 seconds of whatever the game shows untouched.
rem With them: the presses take the game to its play, and the frames <from>
rem to <to> are timed, once at real speed and once flat out. Presses with
rem commas go in quotes (a batch file splits arguments at commas):
rem "500:fire,3100:fire". Speedball 2's demo match, on the A500:
rem
rem   amiga-spike.bat A500 speedball2.adf 500-5000/100:fire 7000 8000
rem
rem Run it from this folder (amiga-spike, next to adb.exe's folder or with
rem adb on the PATH). Your Kickstart ROMs go in system\ as kick13.rom (1.3,
rem A500) and kick31.rom (3.1, A1200); without them the core falls back to
rem AROS. Results: amiga-spike.txt, and each run's last picture as .ppm.

setlocal
set MODEL=%~1
set GAME=%~2
set PRESSES=%~3
set FROM=%~4
set TO=%~5
if "%MODEL%"=="" goto :usage
if "%GAME%"=="" goto :usage
if not "%PRESSES%"=="" if "%TO%"=="" goto :usage
if not exist "%GAME%" (
    echo FAIL - "%GAME%" isn't here.
    goto :end
)
set ADB=adb
if exist ..\adb.exe set ADB=..\adb.exe
set DIR=/data/local/tmp/amiga-spike
set EXT=%~x2

rem The runs: untouched, 1800 frames; or to the window's end, timing the window.
set FRAMES=1800
set PACED=
set FLAT=runner_warp=1
if "%PRESSES%"=="" goto :copy
set FRAMES=%TO%
set PACED=runner_script=%PRESSES% runner_window=%FROM%,%TO%
set FLAT=runner_script=%PRESSES% runner_window=%FROM%,%TO% runner_warp_from=%FROM%

:copy
echo Waiting for the phone (plug it in / allow USB debugging; Ctrl+C to give up)...
%ADB% wait-for-device
echo Copying the runner, the core and the system folder (about 50 MB)...
%ADB% shell rm -rf %DIR%
%ADB% shell mkdir -p %DIR%
%ADB% push runner amiberry_libretro_android.so %DIR%/ >nul || goto :failed
%ADB% push system %DIR%/ >nul || goto :failed
%ADB% push "%GAME%" %DIR%/game%EXT% >nul || goto :failed
%ADB% shell chmod 755 %DIR%/runner

echo. > amiga-spike.txt
echo ===== %MODEL%, "%GAME%" %PRESSES% %FROM% %TO% >> amiga-spike.txt
%ADB% shell getprop ro.product.model >> amiga-spike.txt
%ADB% shell getprop ro.soc.model >> amiga-spike.txt

echo Running at real speed (%FRAMES% frames, 50 a second)...
echo ----- at real speed >> amiga-spike.txt
%ADB% shell "cd %DIR% && ./runner ./amiberry_libretro_android.so ./game%EXT% ./system %FRAMES% amiberry_model=%MODEL% %PACED% 2>core-paced.log" >> amiga-spike.txt
%ADB% pull %DIR%/system/last-frame.ppm %MODEL%-paced.ppm >nul
%ADB% pull %DIR%/core-paced.log %MODEL%-core-paced.log >nul

echo Running again, flat out where it's timed...
echo ----- flat out >> amiga-spike.txt
%ADB% shell "cd %DIR% && ./runner ./amiberry_libretro_android.so ./game%EXT% ./system %FRAMES% amiberry_model=%MODEL% %FLAT% 2>core-warp.log" >> amiga-spike.txt
%ADB% pull %DIR%/system/last-frame.ppm %MODEL%-warp.ppm >nul

type amiga-spike.txt
echo.
echo Done.
goto :end

:usage
echo usage: amiga-spike.bat ^<A500^|A1200^> ^<game file^> [^<presses^> ^<from^> ^<to^>]
echo    eg: amiga-spike.bat A500 speedball2.adf 500-5000/100:fire 7000 8000
goto :end

:failed
echo FAIL - adb couldn't copy to the phone.

:end
endlocal
