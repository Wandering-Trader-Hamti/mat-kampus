@echo off
chcp 65001 >nul
echo Mat Kampus geri bildirimleri getiriliyor...
echo.
set HOST=a33
ssh -o ConnectTimeout=5 -o BatchMode=yes a33 exit >nul 2>&1
if errorlevel 1 set HOST=a33-dis
ssh %HOST% "python ~/matkampus-puan/puan.py geribildirim hepsi"
echo.
echo [YENI] yazanlar bu acilista ilk kez goruldu ve okundu sayildi.
pause
