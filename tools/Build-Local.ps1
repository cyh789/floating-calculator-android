param(
    [string[]]$Tasks = @('assembleDebug', 'testDebugUnitTest', 'lintDebug'),
    [switch]$Online,
    [string]$BuildPath
)

$ErrorActionPreference = 'Stop'
$calculatorRoot = Split-Path -Parent $PSScriptRoot
$buildRoot = $calculatorRoot
if ($calculatorRoot -match '[^\x00-\x7F]') {
    if ($BuildPath) {
        $buildRoot = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($BuildPath)
    } else {
        $repositoryRoot = Split-Path -Parent $calculatorRoot
        while ($repositoryRoot -and -not (Test-Path -LiteralPath (Join-Path $repositoryRoot '.git'))) {
            $repositoryRoot = Split-Path -Parent $repositoryRoot
        }
        if ($repositoryRoot -and $repositoryRoot -notmatch '[^\x00-\x7F]') {
            $buildRoot = Join-Path $repositoryRoot '.local-build\calculator'
        } else {
            $sha = [Security.Cryptography.SHA256]::Create()
            try {
                $pathHash = [BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($calculatorRoot.ToLowerInvariant()))).Replace('-', '').Substring(0, 16)
            } finally { $sha.Dispose() }
            $buildRoot = Join-Path ([IO.Path]::GetTempPath()) "calculator-build-links\$pathHash"
        }
    }
    if ($buildRoot -match '[^\x00-\x7F]') { throw '영문 빌드 연결 경로가 필요합니다. -BuildPath로 쓰기 가능한 영문 경로를 지정하세요.' }
    $junctionParent = Split-Path -Parent $buildRoot
    if (-not (Test-Path -LiteralPath $buildRoot)) {
        New-Item -ItemType Directory -Path $junctionParent -Force | Out-Null
        New-Item -ItemType Junction -Path $buildRoot -Target $calculatorRoot | Out-Null
    } else {
        $junction = Get-Item -LiteralPath $buildRoot
        if ($junction.LinkType -ne 'Junction' -or $junction.Target -ne $calculatorRoot) {
            throw "빌드 연결 경로가 다른 대상을 가리킵니다: $buildRoot"
        }
    }
}
$localTools = Join-Path $buildRoot '.tools'
$requiredPaths = @(
    'jdk-20\bin\java.exe',
    'android-sdk\platforms\android-36\android.jar',
    'android-sdk\build-tools\35.0.0\aapt2.exe',
    'android-user\debug.keystore',
    'robolectric\android-all-instrumented-14-robolectric-10818077-i7.jar',
    'gradle-home\wrapper\dists\gradle-8.11.1-bin'
)
foreach ($relativePath in $requiredPaths) {
    if (-not (Test-Path -LiteralPath (Join-Path $localTools $relativePath))) {
        throw "로컬 빌드 파일이 없습니다: $relativePath. docs/DEVELOPMENT.md를 확인하세요."
    }
}

$environmentValues = @{
    JAVA_HOME = Join-Path $localTools 'jdk-20'
    ANDROID_HOME = Join-Path $localTools 'android-sdk'
    ANDROID_SDK_ROOT = Join-Path $localTools 'android-sdk'
    ANDROID_USER_HOME = Join-Path $localTools 'android-user'
    GRADLE_USER_HOME = Join-Path $localTools 'gradle-home'
}
$savedEnvironment = @{}
foreach ($name in $environmentValues.Keys) {
    $savedEnvironment[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
}

$locationPushed = $false
try {
    foreach ($name in $environmentValues.Keys) {
        [Environment]::SetEnvironmentVariable($name, $environmentValues[$name], 'Process')
    }
    Push-Location -LiteralPath $buildRoot
    $locationPushed = $true
    $gradleArguments = @('--no-daemon', '-I', (Join-Path $buildRoot 'tools\local-environment.init.gradle'))
    if (-not $Online) { $gradleArguments += '--offline' }
    $gradleArguments += $Tasks
    & (Join-Path $buildRoot 'gradlew.bat') @gradleArguments
    if ($LASTEXITCODE -ne 0) { throw "Gradle 실행 실패: 종료 코드 $LASTEXITCODE" }
} finally {
    if ($locationPushed) { Pop-Location }
    foreach ($name in $savedEnvironment.Keys) {
        [Environment]::SetEnvironmentVariable($name, $savedEnvironment[$name], 'Process')
    }
}
