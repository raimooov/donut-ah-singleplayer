$ErrorActionPreference = 'Stop'
Set-Location -Path $PSScriptRoot

$gradleVersion = '9.6.0'
$gradleSha256 = 'bbaeb2fef8710818cf0e261201dab964c572f92b942812df0c3620d62a529a01'
$cacheRoot = Join-Path $env:USERPROFILE '.gradle\bootstrap'
$gradleHome = Join-Path $cacheRoot "gradle-$gradleVersion"
$gradleBat = Join-Path $gradleHome 'bin\gradle.bat'
$gradleZip = Join-Path $cacheRoot "gradle-$gradleVersion-bin.zip"

Write-Host 'Checking Java version...'
try {
    $javaCommand = Get-Command 'java.exe' -ErrorAction Stop
    $javaPath = $javaCommand.Source
    if ([string]::IsNullOrWhiteSpace($javaPath)) {
        $javaPath = $javaCommand.Definition
    }
} catch {
    throw 'Java topilmadi. JDK 25 ni o''rnating va PATH/JAVA_HOME sozlamasini tekshiring.'
}

# Java sends -version details to stderr. Capture stdout/stderr in files so
# PowerShell does not mistake normal Java output for a terminating error.
$javaStdout = Join-Path $env:TEMP ([Guid]::NewGuid().ToString() + '.java.out')
$javaStderr = Join-Path $env:TEMP ([Guid]::NewGuid().ToString() + '.java.err')
try {
    $javaProcess = Start-Process -FilePath $javaPath `
        -ArgumentList '-XshowSettings:properties -version' `
        -NoNewWindow -Wait -PassThru `
        -RedirectStandardOutput $javaStdout `
        -RedirectStandardError $javaStderr

    $javaInfo = ''
    if (Test-Path $javaStdout) { $javaInfo += [IO.File]::ReadAllText($javaStdout) }
    if (Test-Path $javaStderr) { $javaInfo += "`n" + [IO.File]::ReadAllText($javaStderr) }

    if ($javaProcess.ExitCode -ne 0) {
        throw 'Java ishga tushmadi. JDK 25 o''rnatilishi va PATH sozlamasini tekshiring.'
    }
} finally {
    Remove-Item -Force -ErrorAction SilentlyContinue $javaStdout, $javaStderr
}

$javaMatch = [regex]::Match($javaInfo, 'java\.specification\.version\s*=\s*([^\s]+)')
if (-not $javaMatch.Success -or $javaMatch.Groups[1].Value -ne '25') {
    $detectedJava = if ($javaMatch.Success) { $javaMatch.Groups[1].Value } else { 'aniqlanmadi' }
    throw "Bu loyiha uchun Java 25 kerak. Hozirgi Java: $detectedJava"
}
Write-Host 'Java 25 detected.' -ForegroundColor Green

New-Item -ItemType Directory -Force -Path $cacheRoot | Out-Null

if (-not (Test-Path $gradleBat)) {
    Write-Host "Downloading Gradle $gradleVersion..."
    $ProgressPreference = 'SilentlyContinue'
    Invoke-WebRequest -Uri "https://services.gradle.org/distributions/gradle-$gradleVersion-bin.zip" -OutFile $gradleZip

    $actualHash = (Get-FileHash -Path $gradleZip -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($actualHash -ne $gradleSha256) {
        Remove-Item -Force $gradleZip
        throw 'Gradle ZIP SHA-256 tekshiruvidan o''tmadi. Fayl o''chirildi.'
    }

    Write-Host 'Gradle checksum verified.' -ForegroundColor Green
    Expand-Archive -Path $gradleZip -DestinationPath $cacheRoot -Force
}

Write-Host 'Generating Gradle Wrapper...'
& $gradleBat wrapper --gradle-version $gradleVersion --distribution-type bin --gradle-distribution-sha256-sum $gradleSha256
if ($LASTEXITCODE -ne 0) { throw 'Gradle Wrapper yaratishda xatolik yuz berdi.' }

Write-Host 'Building the mod...'
& (Join-Path $PSScriptRoot 'gradlew.bat') build
if ($LASTEXITCODE -ne 0) { throw 'Build muvaffaqiyatsiz tugadi. Yuqoridagi xatolikni tekshiring.' }

$libsPath = Join-Path $PSScriptRoot 'build\libs'
$jarFiles = @(Get-ChildItem -Path $libsPath -Filter '*.jar' -File -ErrorAction SilentlyContinue | Where-Object { $_.Name -notlike '*-sources.jar' })
if ($jarFiles.Count -gt 0) {
    Write-Host "`nBUILD SUCCESSFUL" -ForegroundColor Green
    foreach ($jar in $jarFiles) { Write-Host "JAR: $($jar.FullName)" -ForegroundColor Green }
} else {
    throw 'Build tugadi, lekin build\libs ichida mod JAR topilmadi.'
}
