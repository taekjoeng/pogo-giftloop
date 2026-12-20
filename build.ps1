<#
.SYNOPSIS
    Builds dist\GiftLoop.apk with the Android command-line tools. No Gradle or network access.
.EXAMPLE
    .\build.ps1 -Test
    Uses JAVA_HOME (JDK 17+) and ANDROID_HOME (platforms\android-36, build-tools\36.0.0).
.EXAMPLE
    .\build.ps1 -ToolsRoot C:\GiftLoopTools -KeyStorePath C:\Private\giftloop.debug.p12
    Alternative unpacked layout: jdk\jdk*, platform\android-36, tools\android-16.
.EXAMPLE
    .\build.ps1 -Release -NewReleaseKey
    First Windows release only. Later builds use -Release with the same Windows user.
.NOTES
    The default build is for local tests. Release keys are separate and stored outside the project.
#>
[CmdletBinding()]
param(
    [string]$ToolsRoot,
    [string]$Jdk = $env:JAVA_HOME,
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Platform,
    [string]$BuildTools,
    [string]$Calibration = (Join-Path $PSScriptRoot 'profiles\ko-1080x2400.txt'),
    [string]$KeyStorePath = (Join-Path $env:USERPROFILE '.android\giftloop.debug.p12'),
    [switch]$Test,
    [switch]$Release,
    [switch]$NewReleaseKey
)
$ErrorActionPreference = 'Stop'

function Invoke-BuildTool([string]$Program) {
    & $Program @args
    if ($LASTEXITCODE -ne 0) { throw "$Program exited with code $LASTEXITCODE" }
}

if ($ToolsRoot) {
    $Jdk = (Get-ChildItem -LiteralPath "$ToolsRoot\jdk" -Directory -Filter 'jdk*' |
        Sort-Object Name -Descending | Select-Object -First 1).FullName
    $Platform = "$ToolsRoot\platform\android-36"
    $BuildTools = "$ToolsRoot\tools\android-16"
}
if (!$Sdk) { $Sdk = $env:ANDROID_SDK_ROOT }
if (!$Platform) { $Platform = "$Sdk\platforms\android-36" }
if (!$BuildTools) { $BuildTools = "$Sdk\build-tools\36.0.0" }
if (!$Jdk) { throw 'Set JAVA_HOME or pass -Jdk or -ToolsRoot.' }
$bin = (Resolve-Path -LiteralPath "$Jdk\bin").Path
$tools = (Resolve-Path -LiteralPath $BuildTools).Path
$android = (Resolve-Path -LiteralPath "$Platform\android.jar").Path
$key = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($KeyStorePath)
$output = Join-Path $PSScriptRoot 'dist'
if ($NewReleaseKey -and !$Release) { throw 'Use -NewReleaseKey only with -Release.' }
if ($Release) {
    if (!$IsWindows -or $PSVersionTable.PSVersion.Major -lt 7) { throw 'Windows PowerShell 7+ required.' }
    if ($PSBoundParameters.ContainsKey('KeyStorePath')) { throw 'The test key cannot be used for release.' }
    $Test = $true
    $private = Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'GiftLoop\Signing'
    if ($private.StartsWith($PSScriptRoot + '\', [StringComparison]::OrdinalIgnoreCase)) {
        throw 'Signing material cannot be stored inside the project.'
    }
    $key = Join-Path $private 'release.p12'
    $protected = Join-Path $private 'passphrase.dpapi'
    if ($NewReleaseKey) {
        if ((Test-Path -LiteralPath $key) -or (Test-Path -LiteralPath $protected)) {
            throw 'Release credentials already exist. Use -Release without -NewReleaseKey.'
        }
    } elseif (!(Test-Path -LiteralPath $key -PathType Leaf) -or !(Test-Path -LiteralPath $protected -PathType Leaf)) {
        throw 'Signing material is missing. Restore it for updates. Only for a new app use -NewReleaseKey.'
    }
}
if ($Calibration) { $Calibration = (Resolve-Path -LiteralPath $Calibration).Path }

# Short, relative source paths keep the native tools independent of the workspace encoding.
$temp = (Resolve-Path -LiteralPath ([System.IO.Path]::GetTempPath())).Path.TrimEnd('\')
$stage = Join-Path $temp ('GiftLoop-' + [Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $stage | Out-Null
Push-Location -LiteralPath $stage
try {
    Copy-Item -LiteralPath "$PSScriptRoot\app\src\main" -Destination 'main' -Recurse
    if ($Test) {
        Copy-Item -LiteralPath "$PSScriptRoot\tests" -Destination 'tests' -Recurse
        $src = 'main\java\kr\local\giftloop'
        Invoke-BuildTool "$bin\javac.exe" '-J-Dfile.encoding=UTF-8' --release 8 -encoding UTF-8 -d checks `
            "$src\Flow.java" "$src\Patch.java" "$src\ScreenFit.java" tests\FitReplay.java tests\ScreenFitTest.java `
            tests\ScaledPatchTest.java tests\ScaledStockTest.java tests\ScaledNoticeTest.java `
            "$src\Fingerprint.java" "$src\Inbox.java" "$src\StickerFlow.java" "$src\StickerStock.java" `
            "$src\FriendRows.java" "$src\Candidate.java" tests\RowsTest.java `
            "$src\GiftStock.java" "$src\Notice.java" tests\GiftStockTest.java tests\NoticeTest.java `
            "$src\TimingLog.java" tests\TimingLogTest.java tests\MotionProbe.java `
            "$src\SpeedNotice.java" tests\SpeedNoticeTest.java `
            "$src\QuickClose.java" tests\QuickCloseTest.java tests\DeviceReplay.java tests\FlowTest.java tests\PatchTest.java tests\SessionTest.java tests\Prepare.java tests\StickerFlowTest.java tests\StickerStockTest.java
        foreach ($suite in 'FlowTest','PatchTest','SessionTest','StickerFlowTest','StickerStockTest','QuickCloseTest','TimingLogTest','SpeedNoticeTest','RowsTest','GiftStockTest','NoticeTest','ScaledStockTest','ScaledNoticeTest') {
            Invoke-BuildTool "$bin\java.exe" '-Dfile.encoding=UTF-8' -ea -cp checks "kr.local.giftloop.$suite"
        }
        $samplePath = Join-Path $PSScriptRoot 'profiles\ko-1080x2400.txt'
        Invoke-BuildTool "$bin\java.exe" '-Dfile.encoding=UTF-8' -ea -cp checks kr.local.giftloop.ScaledPatchTest $samplePath
        Invoke-BuildTool "$bin\java.exe" '-Dfile.encoding=UTF-8' -ea -cp checks kr.local.giftloop.ScreenFitTest $samplePath
    }

    [xml]$manifest = Get-Content -Raw -Encoding UTF8 -LiteralPath 'main\AndroidManifest.xml'
    $minimum = $manifest.manifest.'uses-sdk'.GetAttribute('minSdkVersion', 'http://schemas.android.com/apk/res/android')
    if (!$minimum) { throw 'Declare android:minSdkVersion in AndroidManifest.xml.' }
    New-Item -ItemType Directory -Path generated,classes,dex,assets | Out-Null
    if ($Calibration) { Copy-Item -LiteralPath $Calibration -Destination 'assets\buttons.txt' }
    Invoke-BuildTool "$tools\aapt2.exe" compile --dir main\res -o compiled.zip
    Invoke-BuildTool "$tools\aapt2.exe" link -I $android --manifest main\AndroidManifest.xml `
        --java generated -A assets -o unsigned.apk compiled.zip
    $sources = Get-ChildItem -LiteralPath 'main\java','generated' -Recurse -File -Filter '*.java' |
        ForEach-Object { Resolve-Path -Relative -LiteralPath $_.FullName }
    Invoke-BuildTool "$bin\javac.exe" '-J-Dfile.encoding=UTF-8' -encoding UTF-8 -source 8 -target 8 '-proc:none' `
        -bootclasspath "$android;$tools\core-lambda-stubs.jar" -d classes @sources
    Invoke-BuildTool "$bin\jar.exe" cf code.jar -C classes .
    Invoke-BuildTool "$bin\java.exe" -cp "$tools\lib\d8.jar" com.android.tools.r8.D8 `
        --lib $android --min-api $minimum --output dex code.jar
    Invoke-BuildTool "$bin\jar.exe" uf unsigned.apk -C dex .
    Invoke-BuildTool "$tools\zipalign.exe" 4 unsigned.apk aligned.apk

    $signer = "$tools\lib\apksigner.jar"
    $filename = 'GiftLoop.apk'
    if ($Release) {
        $version = $manifest.manifest.GetAttribute('versionName','http://schemas.android.com/apk/res/android')
        if ($version -notmatch '^\d+\.\d+\.\d+$') { throw 'Invalid release version' }
        $output = Join-Path $output "release\v$version"
        $filename = "GiftLoop-$version.apk"
        if ($NewReleaseKey) {
            New-Item -ItemType Directory -Force -Path $private | Out-Null
            $secret = ConvertTo-SecureString ([Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))) -AsPlainText -Force
            [IO.File]::WriteAllText($protected, (ConvertFrom-SecureString $secret))
        } else {
            $secret = ConvertTo-SecureString ([IO.File]::ReadAllText($protected))
        }
        try {
            $env:GIFTLOOP_SIGN_PASS = [Net.NetworkCredential]::new('', $secret).Password
            if ($NewReleaseKey) {
                Invoke-BuildTool "$bin\keytool.exe" -genkeypair -keystore $key -storetype PKCS12 `
                    '-storepass:env' GIFTLOOP_SIGN_PASS '-keypass:env' GIFTLOOP_SIGN_PASS -alias giftlooprelease `
                    -keyalg RSA -keysize 3072 -validity 12000 -dname 'CN=TaekJeong00 GiftLoop Release'
            }
            Invoke-BuildTool "$bin\java.exe" -jar $signer sign --ks $key --ks-key-alias giftlooprelease `
                --ks-pass env:GIFTLOOP_SIGN_PASS --key-pass env:GIFTLOOP_SIGN_PASS --v4-signing-enabled false --out signed.apk aligned.apk
        } finally {
            $env:GIFTLOOP_SIGN_PASS = $null
            $secret.Dispose()
        }
    } else {
      if (!(Test-Path -LiteralPath $key)) {
        New-Item -ItemType Directory -Force -Path (Split-Path -Parent $key) | Out-Null
        Invoke-BuildTool "$bin\keytool.exe" '-J-Duser.language=en' -genkeypair -storetype PKCS12 -keystore $key `
            -storepass android -keypass android -alias giftloopdebug -keyalg RSA -keysize 2048 `
            -validity 10000 -dname 'CN=GiftLoop Local Test'
      }
      Invoke-BuildTool "$bin\java.exe" -jar $signer sign --ks $key --ks-key-alias giftloopdebug `
          --ks-pass pass:android --key-pass pass:android --v4-signing-enabled false --out signed.apk aligned.apk
    }
    $verification = Invoke-BuildTool "$bin\java.exe" -jar $signer verify --verbose --print-certs signed.apk
    $verification
    Invoke-BuildTool "$tools\zipalign.exe" -c 4 signed.apk
    New-Item -ItemType Directory -Force -Path $output | Out-Null
    Copy-Item -LiteralPath signed.apk -Destination "$output\$filename" -Force
    $hash = Get-FileHash -Algorithm SHA256 -LiteralPath "$output\$filename"
    $hash
    if ($Release) {
        $fingerprint = [regex]::Match(($verification -join "`n"), 'certificate SHA-256 digest: ([0-9a-fA-F]{64})')
        if (!$fingerprint.Success) { throw 'Missing certificate fingerprint.' }
        Set-Content -LiteralPath "$output\SHA256SUMS.txt" -Encoding ascii -Value ($hash.Hash.ToLowerInvariant() + "  $filename")
        Set-Content -LiteralPath "$output\SIGNER.txt" -Encoding ascii -Value ('Certificate SHA-256 = ' + $fingerprint.Groups[1].Value)
    }
} finally {
    Pop-Location
    $actual = (Resolve-Path -LiteralPath $stage).Path
    if ($actual -eq $stage -and (Split-Path -Parent $actual) -eq $temp -and
        (Split-Path -Leaf $actual) -match '^GiftLoop-[0-9a-f]{32}$') {
        Remove-Item -LiteralPath $actual -Recurse -Force
    }
}
