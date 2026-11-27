param(
    [Parameter(Mandatory=$true)][string]$Device,
    [Parameter(Mandatory=$true)][string]$RunId,
    [ValidateSet('author','reader')][string]$Role='reader',
    [string]$Adb='adb'
)
$ErrorActionPreference='Stop'
if ($Device -notmatch '^emulator-[0-9]+$' -or $RunId -notmatch '^verification-[a-z0-9-]+$') { throw 'Use a dedicated verification emulator and run ID.' }
$root=Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $root
New-Item -ItemType Directory -Path tmp -Force | Out-Null
$package='edu.xjtlu.csi301.fogmap'
$runner="$package.test/$package.FogMapTestRunner"
function Phase([string]$phase) {
    $log="tmp/lifecycle-$phase.log"
    & $Adb -s $Device shell am instrument -w -r -e class "$package.LiveDeviceStateTest" -e cloudBackend true -e deviceRole $Role -e runId $RunId -e devicePhase $phase $runner *> $log
    if (!(Select-String -LiteralPath $log -SimpleMatch 'OK (1 test)' -Quiet)) { throw "Phase failed: $phase. See $log" }
    Write-Output "PASS $phase"
}
# Existing test accounts are created by LiveBackendTest. Do not use personal accounts.
$deviceTime=[long](& $Adb -s $Device shell date +%s)
if ([Math]::Abs([DateTimeOffset]::UtcNow.ToUnixTimeSeconds()-$deviceTime) -gt 5) { throw 'Device clock is stale; cold-start the dedicated AVD before scheduling.' }
Phase 'prepare_reboot'
& $Adb -s $Device shell pm grant $package android.permission.POST_NOTIFICATIONS
& $Adb -s $Device shell pm set-permission-flags $package android.permission.POST_NOTIFICATIONS user-set
& $Adb -s $Device shell input keyevent KEYCODE_WAKEUP
& $Adb -s $Device shell wm dismiss-keyguard
& $Adb -s $Device shell am start -W -n "$package/.ui.MainActivity" | Out-Null
& $Adb -s $Device shell input keyevent KEYCODE_HOME
# Persist actual foreground use before reboot so the emulator does not classify it as never used.
& $Adb -s $Device shell dumpsys usagestats --flush > tmp/usagestats-preboot.log
& $Adb -s $Device reboot
& $Adb -s $Device wait-for-device
$deadline=(Get-Date).AddSeconds(120)
do { $boot=& $Adb -s $Device shell getprop sys.boot_completed; if ($boot -eq '1') {break}; Start-Sleep -Seconds 1 } while ((Get-Date) -lt $deadline)
if ($boot -ne '1') {throw 'Device did not reboot'}
& $Adb -s $Device shell am instrument -w "$package.test/$package.ObserverRunner" *> tmp/lifecycle-observer.log
if (!(Select-String -LiteralPath tmp/lifecycle-observer.log -SimpleMatch 'OK (1 test)' -Quiet)) {throw 'Notification observation failed; see tmp/lifecycle-observer.log'}
Write-Output 'PASS reboot notification and notification click'
Phase 'after_reboot'
try {
    & $Adb -s $Device shell pm revoke $package android.permission.POST_NOTIFICATIONS
    Phase 'permission_denied'
} finally {
    & $Adb -s $Device shell pm grant $package android.permission.POST_NOTIFICATIONS
}
Phase 'reschedule_cancel_signout'
