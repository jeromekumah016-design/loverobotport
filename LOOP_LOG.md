# LOOP_LOG

## 2026-11-17 - [loop pass, run 23] extractor reads only companion apps; pairing compiles and resists guessing
- Repo check: `git rev-parse --show-toplevel` = /home/user/loverobotport, branch claude/busy-dijkstra-dml4jx.
- Found:
  - **Reads other apps.** The periodic task (every 3 s, read + auto-scroll) started when a companion app came to the front and never stopped when the user left it: Android only sends events for the listed packages, so no event announced the switch, and `getRootInActiveWindow()` then returned the next app's window (banking, email). It read and scrolled those.
  - **Logs chat text.** Every extracted message was written to logcat (readable over adb and in bug reports).
  - **Crash.** When the root node itself was the scrollable list, auto-scroll recycled it twice ("Already in the pool").
  - **Store.** Unbounded list, O(n^2) dedupe on (sender, text) that dropped repeated messages forever.
  - **PairingManager.java was cut off mid-method** and did not compile; its code check threw NullPointerException before a code existed and allowed unlimited guesses.
- Fixed: every read and scroll checks the active window's own package (`TargetApps`) and the periodic task stops when it is not a companion app; logs carry counts only; no double recycle; `MessageStore` is bounded (5,000) and de-duplicates per screen read; `PairingManager` completed: SecureRandom codes from an unambiguous alphabet, 5 attempts, 5-minute expiry, single use, constant-time compare, size-limited personality data accepted only while paired.
- Verify: `./run-tests.sh <junit> <hamcrest>` -> 20/20 (MessageStore, TargetApps, PairingManager). `ChatExtractorService.java` compiles against minimal Android stubs; the original `PairingManager.java` fails with "reached end of file while parsing".
- NOT verified: on a device or with the real Android SDK; the companion-app package names and view ids are unconfirmed (as before).
- Note: this repo is two loose Java files with no Gradle project, and its service duplicates `companion-port`'s; merging them is an owner decision.
