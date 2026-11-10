@echo off
rem Backs up the app's data to pocket6502-backup.tar, for restore.bat to put back.
rem check.bat, screenshots.bat and upgrade.bat run it before they change anything;
rem the phone must already be connected. Fails (exit code 1, reason printed) rather than
rem back up when nothing could put the data back, or when it would overwrite a
rem backup that wasn't put back yet.
setlocal
set PKG=com.pocket6502.dev
set BACKUP=pocket6502-backup.tar

if not exist restore.bat (
    echo restore.bat isn't here, so your data couldn't be put back after.
    exit /b 1
)
rem Left by a run whose data wasn't put back: its backup must not be overwritten.
if exist pocket6502-restore-pending (
    echo The last run didn't put your data back ^(stopped halfway?^).
    echo Run restore.bat first: it puts back %CD%\%BACKUP%.
    exit /b 1
)

echo Backing up the app's data to %BACKUP%...
adb shell am force-stop %PKG%
adb exec-out run-as %PKG% tar -cf - shared_prefs files > %BACKUP%
rem A backup that doesn't read back would put nothing back.
rem Windows' tar reads an empty file as a good (empty) archive, so check the size, that it
rem reads to the end (one cut off by a USB drop lists its first files before tar fails),
rem and that the settings are in it.
for %%A in (%BACKUP%) do if %%~zA==0 goto :nobackup
tar -tf %BACKUP% >nul 2>&1 || goto :nobackup
tar -tf %BACKUP% 2>nul | findstr /b /c:"shared_prefs" >nul || goto :nobackup
echo %DATE% %TIME% > pocket6502-restore-pending
exit /b 0

:nobackup
echo Couldn't back up the app's data.
exit /b 1
