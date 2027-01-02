# Rewrap the existing key without generating a new identity. Run locally in PowerShell.
$ErrorActionPreference = 'Stop'
$repo = 'JIbIC/inZOI-Face-Studio'
$identity = gh repo view $repo --json nameWithOwner --jq '.nameWithOwner' 2>$null
if ($LASTEXITCODE -ne 0) { $repo = 'JIbIC/NEUROFACE' }
$repositoryId = gh api "repos/$repo" --jq '.id'
if ($LASTEXITCODE -ne 0 -or $repositoryId -ne '1520794479') { throw 'Unexpected repository. Check GitHub access.' }
$null = Get-Command gh,keytool
$permission = gh repo view $repo --json viewerPermission --jq '.viewerPermission'
if ($LASTEXITCODE -ne 0 -or $permission -ne 'ADMIN') { throw 'Sign in as the repository owner.' }
$dir = Join-Path $HOME 'NEUROFACE-signing'
$key = Join-Path $dir 'studio.jks'
if (!(Test-Path $key)) { throw 'Missing original studio.jks. Do not generate another key.' }
$tmp = Join-Path $dir ('new-' + [guid]::NewGuid().ToString() + '.jks')
function Read-StudioPassword([string]$prompt) {
    $value = Read-Host $prompt -AsSecureString
    try { return [System.Net.NetworkCredential]::new('', $value).Password }
    finally { $value.Dispose() }
}
function Set-StudioSecret([string]$name,[string]$value) {
    $value | gh secret set $name --repo $repo
    if ($LASTEXITCODE -ne 0) { throw "Failed to save $name. Retry with the original password." }
}
try {
    $env:STUDIO_OLD = Read-StudioPassword 'Current password'
    $env:STUDIO_NEW = Read-StudioPassword 'New unique password (20+ ASCII characters, no spaces)'
    if ($env:STUDIO_NEW -notmatch '^[!-~]{20,}$' -or $env:STUDIO_NEW -ceq $env:STUDIO_OLD) { throw 'Choose a different password with 20+ ASCII characters.' }
    if ((Read-StudioPassword 'Confirm new password') -cne $env:STUDIO_NEW) { throw 'Passwords differ.' }
    keytool -importkeystore -srckeystore $key -srcstoretype JKS -srcalias studio -srcstorepass:env STUDIO_OLD -srckeypass:env STUDIO_OLD -destkeystore $tmp -deststoretype JKS -deststorepass:env STUDIO_NEW -destkeypass:env STUDIO_NEW -noprompt
    if ($LASTEXITCODE -ne 0) { throw 'Key import failed.' }
    keytool -exportcert -alias studio -keystore $key -storepass:env STUDIO_OLD -file "$tmp.old"
    if ($LASTEXITCODE -ne 0) { throw 'Original certificate unavailable.' }
    keytool -exportcert -alias studio -keystore $tmp -storepass:env STUDIO_NEW -file "$tmp.new"
    if ($LASTEXITCODE -ne 0) { throw 'New certificate unavailable.' }
    $hash = (Get-FileHash "$tmp.old").Hash
    if ($hash -ne (Get-FileHash "$tmp.new").Hash) { throw 'Certificate mismatch.' }
    Write-Host "Same signing certificate: $hash"
    Set-StudioSecret 'ANDROID_KEYSTORE_PASSWORD' $env:STUDIO_NEW
    Set-StudioSecret 'ANDROID_KEY_PASSWORD' $env:STUDIO_NEW
    Set-StudioSecret 'ANDROID_KEYSTORE_BASE64' ([Convert]::ToBase64String([IO.File]::ReadAllBytes($tmp)))
    [IO.File]::Replace($tmp,$key,"$tmp.bak")
    Remove-Item "$tmp.bak"
    Write-Host 'Ready. Back up the updated studio.jks and the new password securely.'
} finally {
    Remove-Item Env:STUDIO_OLD,Env:STUDIO_NEW -ErrorAction SilentlyContinue
    Remove-Item "$tmp.old","$tmp.new" -ErrorAction SilentlyContinue
}
