# Run after assembleRelease. Outputs the path of the verified signed release.
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$tools = Join-Path $env:ANDROID_HOME 'build-tools/35.0.0'
$signer = Join-Path $tools 'apksigner.bat'
$cert = '9b76be478ce899ab17caba5282606b08d7f6feba074a94e9790017db2b77a69d'
function Read-Release($path) {
    $metadata = & "$tools/aapt2.exe" dump badging $path
    if ($LASTEXITCODE -ne 0) {return}
    $line = $metadata | Select-String "^package: name='kr\.krono\.shelf' versionCode='(\d+)' versionName='([\d.]+)'" | Select-Object -First 1
    if ($line) {
        [pscustomobject]@{Code=[int]$line.Matches[0].Groups[1].Value; Version=$line.Matches[0].Groups[2].Value; Path=$path}
    }
}
function Test-Signer($path) {
    $details = & $signer verify --print-certs $path
    return ($LASTEXITCODE -eq 0 -and ($details -contains "Signer #1 certificate SHA-256 digest: $cert"))
}
$unsigned = @(Get-ChildItem -Path "$root/build/outputs/apk/release/*unsigned.apk")
if ($unsigned.Count -ne 1) {throw 'Build one release APK first.'}
$new = Read-Release $unsigned[0].FullName
if (!$new) {throw 'Unexpected application ID or version.'}
$dest = Join-Path $root ("BamtiLibrary-"+$new.Version+".apk")
$stage = Join-Path $unsigned[0].DirectoryName ("signed-"+[guid]::NewGuid()+".apk")
try {
    & $signer sign --ks "$env:USERPROFILE/.android/debug.keystore" --ks-key-alias AndroidDebugKey --ks-pass pass:android --key-pass pass:android --out $stage $unsigned[0].FullName
    if ($LASTEXITCODE -ne 0 -or !(Test-Signer $stage)) {throw 'Release signing failed.'}
    Move-Item -LiteralPath $stage -Destination $dest -Force
    if (Test-Path -LiteralPath "$stage.idsig") {Move-Item -LiteralPath "$stage.idsig" -Destination "$dest.idsig" -Force}
} finally {
    foreach ($file in @($stage,"$stage.idsig")) {if(Test-Path -LiteralPath $file){Remove-Item -LiteralPath $file}}
}
$archives = @(foreach ($file in Get-ChildItem -LiteralPath $root -Filter '*.apk' -File) {
    if ($file.Name -match '^(BamtiLibrary|BamtiDesk|KronoShelf)-\d+(\.\d+)+\.apk$' -and (Test-Signer $file.FullName)) {Read-Release $file.FullName}
})
$keep = @($archives.Code | Sort-Object -Unique -Descending | Select-Object -First 2)
if ($keep.Count -eq 2 -and $keep -contains $new.Code) {
    $old = @($archives | Where-Object {$_.Code -lt $keep[-1]})
    # Earlier releases also staged copies named KronoShelf.apk for GitHub under temporary GUID folders.
    $old += @(foreach ($dir in Get-ChildItem -LiteralPath $env:TEMP -Directory -Filter '*-*-*-*-*') {
        if ($dir.Name -notmatch '^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$') {continue}
        $file = Join-Path $dir.FullName 'KronoShelf.apk'
        if (Test-Path -LiteralPath $file -PathType Leaf) {
            $info = Read-Release $file
            if ($info -and $info.Code -lt $keep[-1] -and (Test-Signer $file)) {$info}
        }
    })
    $old += @(foreach ($file in Get-ChildItem -LiteralPath $env:TEMP -File -Filter 'bamti-public-*.apk') {
        $info = Read-Release $file.FullName
        if ($info -and $info.Code -lt $keep[-1] -and (Test-Signer $file.FullName)) {$info}
    })
    foreach ($item in $old) {
        Remove-Item -LiteralPath $item.Path
        if (Test-Path -LiteralPath ($item.Path+'.idsig')) {Remove-Item -LiteralPath ($item.Path+'.idsig')}
    }
}
Write-Output $dest
