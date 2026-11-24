@echo off
rem The Amiga spike on the phone (SHARED_MODULES_DESIGN.md section 17):
rem Amiberry's libretro core in a headless runner, over adb. Nothing is
rem installed and Pocket6502 isn't touched: everything goes to
rem /data/local/tmp/amiga-spike on the phone.
rem
rem   amiga-spike.bat <model> <game file>
rem   amiga-spike.bat A500 "Turrican II.adf"
rem   amiga-spike.bat A1200 "Banshee AGA.lha"
rem
rem Run it from this folder (amiga-spike, next to adb.exe's folder or with
rem adb on the PATH). Put your own Kickstart ROMs in system\ first (1.3 for
rem the A500, 3.1 for the A1200); without them the core falls back to AROS.
rem Each run takes about 30 seconds at real speed, then 10-30 flat out.
rem Results: amiga-spike.txt, and the last picture of each run as .ppm.

setlocal
set MODEL=%~1
set GAME=%~2
if "%MODEL%"=="" goto :usage
if "%GAME%"=="" goto :usage
if not exist "%GAME%" (
    echo FAIL - "%GAME%" isn't here.
    goto :end
)
set ADB=adb
if exist ..\adb.exe set ADB=..\adb.exe
set DIR=/data/local/tmp/amiga-spike
set EXT=%~x2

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
echo ===== %MODEL%, "%GAME%" >> amiga-spike.txt
%ADB% shell getprop ro.product.model >> amiga-spike.txt
%ADB% shell getprop ro.soc.model >> amiga-spike.txt

echo Running at real speed (30 s)...
echo ----- at real speed >> amiga-spike.txt
%ADB% shell "cd %DIR% && ./runner ./amiberry_libretro_android.so ./game%EXT% ./system 1800 amiberry_model=%MODEL% 2>core-paced.log" >> amiga-spike.txt
%ADB% pull %DIR%/system/last-frame.ppm %MODEL%-paced.ppm >nul
%ADB% pull %DIR%/core-paced.log %MODEL%-core-paced.log >nul

echo Running flat out...
echo ----- flat out >> amiga-spike.txt
%ADB% shell "cd %DIR% && ./runner ./amiberry_libretro_android.so ./game%EXT% ./system 1800 amiberry_model=%MODEL% runner_warp=1 2>core-warp.log" >> amiga-spike.txt
%ADB% pull %DIR%/system/last-frame.ppm %MODEL%-warp.ppm >nul

type amiga-spike.txt
echo.
echo Done. Send amiga-spike.txt, the .ppm pictures and %MODEL%-core-paced.log.
goto :end

:usage
echo usage: amiga-spike.bat ^<A500^|A1200^> ^<game file^>
goto :end

:failed
echo FAIL - adb couldn't copy to the phone.

:end
endlocal
