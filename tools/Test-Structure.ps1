[CmdletBinding(PositionalBinding = $false)]
param([switch]$VerifySourceArchive)

$ErrorActionPreference = 'Stop'
$appRoot = Split-Path -Parent $PSScriptRoot
try {
    $rootFiles = @('.gitignore','README.md','AGENTS.md','작업기록.md','build.gradle','settings.gradle',
        'gradle.properties','gradlew','gradlew.bat','app/build.gradle','dist/AGENTS.md')
    $required = $rootFiles + @('app/src/main/AndroidManifest.xml','gradle/wrapper/gradle-wrapper.jar',
        'gradle/wrapper/gradle-wrapper.properties','docs/AGENTS.md','docs/PROJECT.md','docs/DEVELOPMENT.md',
        'docs/STANDALONE_CHECK.md','docs/INSTALL_CHECK.md','references/README.md','references/AGENTS.md',
        'references/analysis/README.md','references/analysis/AGENTS.md','tools/AGENTS.md',
        'tools/Build-Local.ps1','tools/local-environment.init.gradle','tools/Test-Structure.ps1')
    foreach ($relative in $required) {
        if (-not (Test-Path -LiteralPath (Join-Path $appRoot $relative) -PathType Leaf)) { throw "필수 파일 누락: $relative" }
    }
    foreach ($relative in @('app/src/main/java','app/src/main/res','app/src/test/java')) {
        if (@(Get-ChildItem -LiteralPath (Join-Path $appRoot $relative) -Recurse -File).Count -eq 0) { throw "실제 소스/테스트 누락: $relative" }
    }
    foreach ($relative in @('.git','source','input','analysis','archives','dist/archive','docs/LOCAL_FILES.md',
        '.tools/portability-check','.tools/final-check-2026-10-18','.tools/portability-verification.json')) {
        if (Test-Path -LiteralPath (Join-Path $appRoot $relative)) { throw "이전 역할 경로 잔존: $relative" }
    }
    $documents = @((Get-Item -LiteralPath (Join-Path $appRoot 'README.md')),(Get-Item -LiteralPath (Join-Path $appRoot 'AGENTS.md'))) +
        @(Get-ChildItem -LiteralPath (Join-Path $appRoot 'docs') -File -Filter '*.md') +
        @(Get-ChildItem -LiteralPath (Join-Path $appRoot 'references') -File -Filter '*.md') +
        @(Get-ChildItem -LiteralPath (Join-Path $appRoot 'references/analysis') -File -Filter '*.md')
    $linkCount = 0
    foreach ($document in $documents) {
        foreach ($match in [regex]::Matches([IO.File]::ReadAllText($document.FullName),'\]\(([^)]+)\)')) {
            $link = $match.Groups[1].Value.Trim('<','>')
            if ($link -match '^(https?://|#)') { continue }
            $relative = [Uri]::UnescapeDataString($link.Split('#')[0])
            $target = [IO.Path]::GetFullPath((Join-Path $document.DirectoryName $relative))
            if ([IO.Path]::IsPathRooted($relative) -or -not $target.StartsWith($appRoot + [IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase) -or
                -not (Test-Path -LiteralPath $target)) { throw "앱 단독 상대 링크 오류: $($document.Name) -> $link" }
            $linkCount++
        }
    }
    $scripts = @(Get-ChildItem -LiteralPath $PSScriptRoot -File -Filter '*.ps1')
    foreach ($script in $scripts) {
        $tokens = $errors = $null
        $null = [Management.Automation.Language.Parser]::ParseFile($script.FullName,[ref]$tokens,[ref]$errors)
        if ($errors.Count) { throw "PowerShell 구문 오류: $($script.Name): $($errors[0].Message)" }
    }
    if ($VerifySourceArchive) {
        Add-Type -AssemblyName System.IO.Compression.FileSystem
        $sourceFiles = @($rootFiles | ForEach-Object { Join-Path $appRoot $_ })
        foreach ($relative in @('app/src','gradle','docs','tools')) {
            $sourceFiles += @(Get-ChildItem -LiteralPath (Join-Path $appRoot $relative) -File -Recurse -Force | Select-Object -ExpandProperty FullName)
        }
        foreach ($relative in @('references','references/analysis')) {
            $sourceFiles += @(Get-ChildItem -LiteralPath (Join-Path $appRoot $relative) -File -Filter '*.md' | Select-Object -ExpandProperty FullName)
        }
        $expected = @{}
        foreach ($source in $sourceFiles) { $expected[$source.Substring($appRoot.Length + 1).Replace('\','/')] = $source }
        $zip = [IO.Compression.ZipFile]::OpenRead((Join-Path $appRoot 'dist/FloatingCalculator-source.zip'))
        try {
            $seen = @{}
            foreach ($entry in $zip.Entries) {
                $name = $entry.FullName
                if (-not $expected.ContainsKey($name) -or $seen.ContainsKey($name) -or
                    ($name.StartsWith('dist/') -and $name -ne 'dist/AGENTS.md') -or
                    $name -match '(^|/)(\.tools|\.omx|\.git|\.gradle|build|archive)(/|$)|(^|/)(local\.properties|auth\.json|password\.txt|\.env(\..*)?)$|\.(apk|zip|p12|pfx|pem|key|p8|jks|keystore|pk8)$') {
                    throw "소스 ZIP 허용 범위 밖/중복 항목: $name"
                }
                $stream = $entry.Open()
                $sha = [Security.Cryptography.SHA256]::Create()
                try { $hash = [BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-','') }
                finally { $sha.Dispose(); $stream.Dispose() }
                if ($hash -ne (Get-FileHash -LiteralPath $expected[$name] -Algorithm SHA256).Hash) { throw "소스 ZIP 내용이 현재 파일과 다릅니다: $name" }
                $seen[$name] = $true
            }
            if ($seen.Count -ne $expected.Count) { throw "소스 ZIP 필수 항목 누락: 기대 $($expected.Count), 실제 $($seen.Count)" }
            Write-Output "소스 ZIP PASS: $($seen.Count)개 항목, 현재 파일 해시 일치, 로컬 환경/키/결과물 제외."
        } finally { $zip.Dispose() }
    }
    Write-Output "계산기 구조 PASS: 필수 파일 $($required.Count), 문서 $($documents.Count), 상대 링크 $linkCount, PowerShell $($scripts.Count)."
    Write-Output '앱 폴더 기준의 구조/구문/문서 검사입니다. SDK 준비·앱 테스트·빌드·실기기 결과와 구분합니다.'
} catch {
    [Console]::Error.WriteLine($_.Exception.Message)
    exit 1
}
