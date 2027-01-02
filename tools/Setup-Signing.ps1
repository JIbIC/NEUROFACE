# Requires a JDK (keytool) and GitHub CLI signed in as the repository owner.
$ErrorActionPreference = 'Stop'
$repo = 'JIbIC/inZOI-Face-Studio'
$identity = gh repo view $repo --json nameWithOwner --jq '.nameWithOwner' 2>$null
if ($LASTEXITCODE -ne 0) { $repo = 'JIbIC/NEUROFACE' }
$repositoryId = gh api "repos/$repo" --jq '.id'
if ($LASTEXITCODE -ne 0 -or $repositoryId -ne '1520794479') { throw 'Unexpected repository. Check GitHub access.' }
$null = Get-Command gh,keytool
$permission = gh repo view $repo --json viewerPermission --jq '.viewerPermission'
if ($LASTEXITCODE -ne 0 -or $permission -ne 'ADMIN') { throw 'Sign in with gh auth login as the repository owner.' }
$names = gh secret list --repo $repo --json name --jq '.[].name'
if ($LASTEXITCODE -ne 0) { throw 'Cannot inspect Actions secret names.' }
if ($names -match '^ANDROID_(KEYSTORE_BASE64|KEYSTORE_PASSWORD|KEY_ALIAS|KEY_PASSWORD)$') { throw 'Signing secrets already exist. Refusing to overwrite.' }
$folder = Join-Path $HOME 'NEUROFACE-signing'
$key = Join-Path $folder 'studio.jks'
if (Test-Path $key) { throw 'A signing key already exists. Keep it and configure the secrets manually.' }
$null = New-Item -ItemType Directory -Force -Path $folder
$secure = Read-Host 'Choose a unique 20+ character ASCII password and save it in your password manager' -AsSecureString
$env:NEUROFACE_PASS = [System.Net.NetworkCredential]::new('', $secure).Password
try {
    if ($env:NEUROFACE_PASS -notmatch '^[!-~]{20,}$') { throw 'Use 20+ printable ASCII characters without spaces.' }
    keytool -genkeypair -storetype JKS -keystore $key -storepass:env NEUROFACE_PASS -keypass:env NEUROFACE_PASS -alias studio -keyalg RSA -keysize 3072 -validity 12000 -dname 'CN=NEUROFACE'
    if ($LASTEXITCODE -ne 0) { throw 'Key generation failed.' }
    Write-Host "Keep a secure offline backup of $key and its password."
    function Set-StudioSecret([string]$Name,[string]$Value) {
        $Value | gh secret set $Name --repo $repo
        if ($LASTEXITCODE -ne 0) { throw "Could not set $Name. Keep your key and finish setup manually." }
    }
    Set-StudioSecret 'ANDROID_KEY_ALIAS' 'studio'
    Set-StudioSecret 'ANDROID_KEYSTORE_PASSWORD' $env:NEUROFACE_PASS
    Set-StudioSecret 'ANDROID_KEY_PASSWORD' $env:NEUROFACE_PASS
    Set-StudioSecret 'ANDROID_KEYSTORE_BASE64' ([Convert]::ToBase64String([IO.File]::ReadAllBytes($key)))
    Write-Host 'Ready. The next release will use your permanent certificate.'
} finally {
    Remove-Item Env:NEUROFACE_PASS -ErrorAction SilentlyContinue
    $secure.Dispose()
}
