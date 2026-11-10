@echo off
rem Runs the phone's tests so a dropped USB link doesn't end them: am instrument
rem runs detached on the phone and writes its report there; this waits for it to
rem finish, waiting out any drop, then copies the report here.
rem check.bat, upgrade.bat, screenshots.bat and smoke.bat call it; the phone must already be connected.
rem
rem   call instrument.bat <report file> <minutes to wait at most> "<am instrument arguments>"
rem
rem The arguments are one quoted argument (a class list's commas would split them).
rem Exits 0 when the run finished, passed or not (the report says which); 1 when it
rem didn't finish in time, the report then holding what it printed so far.
setlocal
set REPORT=%~1
set MINUTES=%~2
set ARGS=%~3
set REMOTE=/data/local/tmp/pocket6502-instrument.txt
rem Checked every 15 seconds.
set /a LEFT=%MINUTES%*4

rem The link can drop as the run starts, too: each step waits for the phone and is
rem tried again until it's done. .started, made before the run, means a second try
rem never starts a second run.
:clear
adb wait-for-device
adb shell rm -f %REMOTE% %REMOTE%.started %REMOTE%.done || goto :clear
:start
adb wait-for-device
adb shell "[ -e %REMOTE%.started ] || { touch %REMOTE%.started; nohup sh -c 'am instrument -w %ARGS% > %REMOTE% 2>&1; touch %REMOTE%.done' > /dev/null 2>&1 & }"
adb shell ls %REMOTE%.started >nul 2>&1 || goto :start

:wait
timeout /t 15 /nobreak >nul
adb wait-for-device
adb shell ls %REMOTE%.done >nul 2>&1 && goto :finished
set /a LEFT-=1
if %LEFT% gtr 0 goto :wait
adb pull %REMOTE% "%REPORT%" >nul 2>&1
echo The tests didn't finish within %MINUTES% minutes.
exit /b 1

:finished
adb pull %REMOTE% "%REPORT%" >nul || exit /b 1
adb shell rm -f %REMOTE% %REMOTE%.started %REMOTE%.done
exit /b 0
