$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
function Run([string]$Exe, [string[]]$Arguments) {
    & $Exe @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Falha ($LASTEXITCODE): $Exe" }
}
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$platform = Join-Path $sdk 'platforms\android-35\android.jar'
$tools = Join-Path $sdk 'build-tools\35.0.0'
if (-not (Test-Path $platform) -or -not (Test-Path (Join-Path $tools 'aapt2.exe'))) { throw 'Instale Android SDK Platform 35 e Build-Tools 35.0.0 pelo Android Studio SDK Manager.' }
$jdk = $env:JAVA_HOME
if (-not $jdk) { $jdk = Join-Path $env:ProgramFiles 'Android\Android Studio\jbr' }
if (-not (Test-Path (Join-Path $jdk 'bin\javac.exe'))) {
    $javacCommand = Get-Command javac.exe -ErrorAction SilentlyContinue
    if (-not $javacCommand) { throw 'JDK nao encontrado; defina JAVA_HOME.' }
    $jdk = Split-Path (Split-Path $javacCommand.Source -Parent) -Parent
}
$env:JAVA_HOME = $jdk
$env:PATH = (Join-Path $jdk 'bin') + ';' + $env:PATH
$build = Join-Path $PSScriptRoot 'build-local'
$out = Join-Path $PSScriptRoot 'saida'
if (Test-Path $build) { Remove-Item -LiteralPath $build -Recurse -Force }
New-Item -ItemType Directory -Force -Path $build,$out,"$build\gen","$build\classes","$build\dex" | Out-Null
$src = Join-Path $PSScriptRoot 'app\src\main'
$aapt = Join-Path $tools 'aapt2.exe'
$manifest = Get-Content -LiteralPath "$src\AndroidManifest.xml" -Raw -Encoding UTF8
$manifest = $manifest.Replace('<manifest xmlns:android=', '<manifest package="com.zimahub.launcher" xmlns:android=')
[IO.File]::WriteAllText("$build\AndroidManifest.xml",$manifest,[Text.UTF8Encoding]::new($false))
Run $aapt @('compile','--dir',"$src\res",'-o',"$build\resources.zip")
Run $aapt @('link','-I',$platform,'--manifest',"$build\AndroidManifest.xml",'--java',"$build\gen",'--min-sdk-version','26','--target-sdk-version','34','--version-code','3','--version-name','3.0','-o',"$build\unsigned.apk","$build\resources.zip")
$javaFiles = @(Get-ChildItem -Recurse -File -Path "$src\java","$build\gen" -Filter '*.java' | ForEach-Object { $_.FullName })
Run (Join-Path $jdk 'bin\javac.exe') (@('-encoding','UTF-8','-source','8','-target','8','-bootclasspath',$platform,'-d',"$build\classes") + $javaFiles)
Run (Join-Path $jdk 'bin\jar.exe') @('cf',"$build\classes.jar",'-C',"$build\classes",'.')
Run (Join-Path $tools 'd8.bat') @('--lib',$platform,'--min-api','26','--output',"$build\dex","$build\classes.jar")
Run (Join-Path $jdk 'bin\jar.exe') @('uf',"$build\unsigned.apk",'-C',"$build\dex",'classes.dex')
Run (Join-Path $tools 'zipalign.exe') @('-f','4',"$build\unsigned.apk","$build\aligned.apk")
$key = Join-Path $PSScriptRoot 'zima-debug.jks'
if (-not (Test-Path $key)) {
    Run (Join-Path $jdk 'bin\keytool.exe') @('-genkeypair','-keystore',$key,'-storetype','JKS','-storepass','android','-keypass','android','-alias','androiddebugkey','-keyalg','RSA','-keysize','2048','-validity','10000','-dname','CN=Android Debug,O=Zima Hub,C=BR')
}
Run (Join-Path $tools 'apksigner.bat') @('sign','--ks',$key,'--ks-pass','pass:android','--key-pass','pass:android','--ks-key-alias','androiddebugkey','--out',"$out\ZimaHub.apk","$build\aligned.apk")
Run (Join-Path $tools 'apksigner.bat') @('verify','--verbose',"$out\ZimaHub.apk")
Write-Host "APK gerado: $out\ZimaHub.apk" -ForegroundColor Green
