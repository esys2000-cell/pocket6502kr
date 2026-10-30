@echo off
rem Retakes only the help screenshots that are out of date after feat/hint-mode:
rem the toolbar's ABOUT became HELP, and Save States got FIND and SELECT.
rem Put next to screenshots.bat (it does the backup, install, tour and restore).
rem
rem   01 02 04 05 10 12 13 15 16 17 18 19 21 30 32 34 35 36  toolbar says ABOUT
rem   08                                                     no FIND / SELECT
rem
rem The tour runs whole scenes, so 03-disk-browser (in the same scene as 01)
rem is retaken too.
call screenshots.bat 01,02,04,05,08,10,12,13,15,16,17,18,19,21,30,32,34,35,36
