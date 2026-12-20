# Persistent startup diagnostics

This change is based on version 14.6.5 / code 71 and keeps the existing release signing key.
Only diagnostic recording is added; startup policies, retry delays, permissions,
and feature settings are unchanged. The process header contains `journal=1`.

Recorded events include process start and recent Android process exit reasons,
boot/update broadcasts, ADB recovery scheduling and attempts, discovery errors,
chosen ports, native starter output, Binder state transitions, and watchdog logs.
State snapshots include lock/unlock, relevant ADB/Wi-Fi settings, startup mode,
boot/TCP options, permission to arm ADB, and explicit stop state. A snapshot is
also requested after one minute and every 15 minutes while the process is alive.
No wake lock or additional recovery task is introduced.

The journal uses a single background writer with a bounded queue. Five UTF-8
files, each approximately 1 MiB, are kept under device-protected internal
storage (`files/startup-logs`). They survive reboot and are available before
first unlock. Export uses a read-only ContentProvider restricted to ADB shell,
root and the app's own UID. Other apps cannot read the journal. It accepts only
the five fixed file names and rejects write requests and arbitrary paths.
This avoids the vivo ROM restriction on ADB access to `Android/data`.

Files are `startup.log` (newest), `startup.log.1`, through `startup.log.4` (oldest).
Old records are rotated out; retention depends on event volume. Uninstalling or
clearing app data removes the logs. The last queued records can be lost if the
process is killed abruptly. Android may suspend the heartbeat while the app is
not scheduled, so missing heartbeats alone do not prove a crash.

After a failure, connect USB and collect before restarting/retrying service.
No application data or settings need to be cleared. To collect all retained
files from a connected device, run:

```powershell
$destination = Join-Path $PWD ('startup-logs-' + (Get-Date -Format yyyyMMdd-HHmmss))
New-Item -ItemType Directory -Path $destination | Out-Null
foreach ($name in @('startup.log', 'startup.log.1', 'startup.log.2', 'startup.log.3', 'startup.log.4')) {
    & adb shell content read --uri "content://cn.ying.sherverying.diagnostics/$name" 2>$null |
        Set-Content -LiteralPath (Join-Path $destination $name) -Encoding utf8
}
```

Validation: `:manager:testDebugUnitTest --tests '*diagnostics.*Test'`
and `:manager:assembleRelease -PtargetAbi=arm64-v8a -PrequireReleaseSigning=true`.
