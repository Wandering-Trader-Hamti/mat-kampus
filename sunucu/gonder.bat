@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo Mat Kampus puan sunucusu A33'e gonderilip kurulacak.
echo.
set HOST=a33
ssh -o ConnectTimeout=5 -o BatchMode=yes a33 exit >nul 2>&1
if errorlevel 1 (
  echo Ev aginda degilsin, disaridan baglaniliyor (a33-dis^)...
  set HOST=a33-dis
) else (
  echo Ev agindasin (a33^).
)
echo.
echo 1/2 Dosyalar gonderiliyor...
scp puan.py kur.sh %HOST%:~/
if errorlevel 1 goto hata
echo 2/2 Kuruluyor...
ssh %HOST% "bash ~/kur.sh"
if errorlevel 1 goto hata
echo.
echo Bitti.
pause
exit /b 0
:hata
echo.
echo Bir sorun cikti. Bu pencerenin ekran goruntusunu Claude'a gonder.
pause
exit /b 1
