<#
.SYNOPSIS
  Builds the LibraSphere executable JAR locally on Windows and optionally transfers it to AWS EC2.
.EXAMPLE
  .\scripts\build-local.ps1
.EXAMPLE
  .\scripts\build-local.ps1 -SkipTests
.EXAMPLE
  .\scripts\build-local.ps1 -Ec2Host "ubuntu@<EC2_PUBLIC_IP>" -SshKey "C:\path\to\your-key.pem"
#>
param(
    [switch]$SkipTests,
    [string]$Ec2Host = "",
    [string]$SshKey = "",
    [string]$RemoteDir = "~/Library_Management_System"
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$ExpectedJar = Join-Path $ProjectRoot "target\libra-sphere-1.0.0.jar"

Set-Location $ProjectRoot

# Locate Maven (PATH first, then IntelliJ IDEA bundled Maven)
$MvnCmd = Get-Command mvn -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source
if (-not $MvnCmd) {
    $BundledMvn = "C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.1.1.1\plugins\maven\lib\maven3\bin\mvn.cmd"
    if (Test-Path $BundledMvn) {
        $MvnCmd = $BundledMvn
    } else {
        Write-Error "Maven ('mvn') was not found on PATH or in IntelliJ bundled plugins. Install Maven 3.9+ and retry."
        exit 1
    }
}

Write-Host "==> Using Maven: $MvnCmd" -ForegroundColor Cyan
$MvnArgs = @("-B", "clean", "package")
if ($SkipTests) {
    Write-Host "==> Building JAR with tests skipped (-DskipTests)..." -ForegroundColor Yellow
    $MvnArgs += "-DskipTests"
} else {
    Write-Host "==> Running unit/security tests and packaging JAR..." -ForegroundColor Cyan
}

& $MvnCmd @MvnArgs
if ($LASTEXITCODE -ne 0) {
    Write-Error "Maven build failed with exit code $LASTEXITCODE."
    exit $LASTEXITCODE
}

if (-not (Test-Path $ExpectedJar)) {
    Write-Error "Expected JAR artifact not found at: $ExpectedJar"
    exit 1
}

$JarInfo = Get-Item $ExpectedJar
$SizeMb = [Math]::Round($JarInfo.Length / 1MB, 2)
Write-Host "==> Build succeeded: $ExpectedJar ($SizeMb MB)" -ForegroundColor Green

if ($Ec2Host) {
    if (-not $SshKey -or -not (Test-Path $SshKey)) {
        Write-Error "When -Ec2Host is specified, provide a valid -SshKey path to your .pem file."
        exit 1
    }
    Write-Host "==> Ensuring remote target directory exists on $Ec2Host..." -ForegroundColor Cyan
    & ssh -i $SshKey $Ec2Host "mkdir -p $RemoteDir/target"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host "==> Transferring prebuilt JAR to ${Ec2Host}:${RemoteDir}/target/..." -ForegroundColor Cyan
    & scp -i $SshKey $ExpectedJar "${Ec2Host}:${RemoteDir}/target/libra-sphere-1.0.0.jar"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    Write-Host "==> JAR uploaded successfully. Next, run ./scripts/deploy-ec2.sh on your EC2 server." -ForegroundColor Green
} else {
    Write-Host ""
    Write-Host "Next step — transfer the JAR to your EC2 server from PowerShell:" -ForegroundColor Yellow
    Write-Host "  scp -i `"C:\path\to\your-key.pem`" `"$ExpectedJar`" ubuntu@<EC2_PUBLIC_IP>:$RemoteDir/target/libra-sphere-1.0.0.jar"
}
