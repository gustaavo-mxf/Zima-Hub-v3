@echo off
cd /d "%~dp0"
where gradle >nul 2>nul
if errorlevel 1 (
  echo Abra esta pasta no Android Studio e use Build - Generate APKs.
  echo A compilacao completa usa Gradle 8.9 e baixa a biblioteca de audio.
  echo Alternativa sem Gradle: GERAR_APK_LEVE.bat, sem decodificador ATRAC.
  pause
  exit /b 1
)
call gradle :app:assembleDebug
if errorlevel 1 (
  echo Falha na compilacao. Consulte README.md.
  pause
  exit /b 1
)
if not exist saida mkdir saida
copy /Y app\build\outputs\apk\debug\app-debug.apk saida\ZimaHub.apk
pause
