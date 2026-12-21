@echo off
chcp 65001 >nul
echo Takilan Caddy zorla kapatilip yeniden baslatiliyor...
set HOST=a33
ssh -o ConnectTimeout=5 -o BatchMode=yes a33 exit >nul 2>&1
if errorlevel 1 set HOST=a33-dis
ssh %HOST% "export SVDIR=$PREFIX/var/service; sv status caddy; sv kill caddy; sleep 5; sv status caddy; echo; tail -n 15 $PREFIX/var/log/sv/caddy/current"
echo.
echo Ustteki son 'run: caddy' satirinda pid degistiyse ve sure birkac saniyeyse Caddy yeniden acildi.
pause
