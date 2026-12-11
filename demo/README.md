# Native local demo

Local university client demo only; no containers, hosted DB, production setup or UI redesign.

## Prerequisites

- JDK **17** (`JAVA_HOME` is the JDK root, not `bin`), Python 3.10+, native **MySQL 8.4** binaries. MariaDB is not a substitute.
- `MYSQL_HOME`: MySQL installation root containing `bin/mysqld[.exe]` or `libexec/mysqld`.
- Android SDK: platform 37, build-tools, platform-tools, emulator and `system-images;android-31;google_apis;x86_64`; virtualization enabled. Keep the SDK and database outside Git.
- Build the backend from this checkout before running the launcher. No populated `.properties` files are distributed.

Fedora without sudo (tested): download official Fedora packages, extract under a user-owned prefix, and check `ldd .../usr/libexec/mysqld` for missing libraries. This is native MySQL, not a system service:

```sh
mkdir -p "$HOME/.local/share/outly-dev/mysql-rpms" "$HOME/.local/share/outly-dev/mysql-native"
dnf --disable-repo='*' --enable-repo=fedora --enable-repo=updates download --resolve \
  --destdir="$HOME/.local/share/outly-dev/mysql-rpms" mysql-server mysql
for rpm in "$HOME/.local/share/outly-dev/mysql-rpms/"*.rpm; do
  rpm2cpio "$rpm" | (cd "$HOME/.local/share/outly-dev/mysql-native" && cpio -idm --quiet)
done
export MYSQL_HOME="$HOME/.local/share/outly-dev/mysql-native/usr"
ldd "$MYSQL_HOME/libexec/mysqld"
```

Windows: install/extract the official native MySQL 8.4 Windows ZIP (including its Visual C++ runtime prerequisite), JDK17 and Python with `py -3`. Set `MYSQL_HOME` to the extracted MySQL root; do **not** point this launcher at an existing system datadir/service. No Windows execution was performed here. Serena's checkout is not accessible: fetch this branch, rebuild both components there, then repeat the steps below.

## Initialize, seed and run

Linux, from the repository root:

```sh
export JAVA_HOME=/path/to/jdk-17
export PATH="$JAVA_HOME/bin:$PATH"
(cd backend && bash mvnw -B verify)
sh demo/demo.sh init
sh demo/demo.sh seed       # explicit opt-in synthetic data, idempotent
sh demo/demo.sh start
python3 demo/smoke.py      # real local API flow; creates/reconfirms then cancels one demo booking
sh demo/demo.sh status
sh demo/demo.sh stop
```

Windows CMD, from the repository root:

```bat
set "JAVA_HOME=C:\path\to\jdk-17"
set "MYSQL_HOME=C:\path\to\mysql-8.4"
set "PATH=%JAVA_HOME%\bin;%PATH%"
cd backend
call mvnw.cmd -B verify
cd ..
call demo\demo.bat init
call demo\demo.bat seed
call demo\demo.bat start
py -3 demo\smoke.py
call demo\demo.bat status
call demo\demo.bat stop
```

Ports **3307** (DB) and **8080** (backend) bind **127.0.0.1 only**. The launcher owns a separate `.local-demo/mysql` datadir, random local root/application passwords, config and logs; all are ignored by Git. It never resets an existing database or seeds on start. Back up `.local-demo` with the server stopped; do not copy this credential directory into submissions or Git. Windows inherits local user ACLs: keep the checkout private to your user. Startup logs are `.local-demo/mysql.log` and `backend.log`; API unexpected errors log class/location/SQLState/vendor only, not exception messages or request bodies.

Public **synthetic** account: `cliente.demo@example.invalid` / `OutlyDemo1!`. Organizer/admin fixtures also use reserved `.invalid` addresses; no remote person/account was copied. The seed calls the application's actual PBKDF2 `PasswordService`. New seeds insert three distinct activities with dates computed only at insertion:

| Activity | Type / city | Cost / duration | Sociality / technical / physical | Date offset |
|---|---|---|---|---|
| Laboratorio teatrale demo | Arte / Salerno | €20 / 90 min | MEDIA / NESSUNA / NESSUNA | +7 days |
| Trekking demo sul sentiero | Natura / Cava de' Tirreni | €10 / 120 min | ALTA / MEDIA / ALTA | +8 days |
| Ceramica demo in atelier | Arte / Vietri sul Mare | €25 / 120 min | BASSA / BASSA / NESSUNA | +9 days |

The theater supports `Sedia a rotelle` and has capacity10. Fictional second client `partecipante.demo@example.invalid` is already booked and in its group. The existing bundled photo-by-ID mapping is kept consistently across cards/details/bookings; this is not remote image loading.

Repeated `seed` leaves **all existing data unchanged**, including dates and bookings. To upgrade the original creative-lab fixture, first back up the private local database (a stopped `.local-demo` copy, or an authenticated local consistent SQL dump), then explicitly run `python3 demo/demo.py seed --upgrade-fixtures`. This checks the exact legacy synthetic activity/owners, preserves its date and bookings, and rolls back on mismatches, ID collisions or a missing open group. Already upgraded fixtures are not refreshed. No implicit reset; expired existing dates require a separate authorized data decision. `python3 demo/verify_seed.py` performs read-only local API acceptance checks against the new fixtures.

## Android emulator and Windows reverse workaround

Default debug URL remains `http://10.0.2.2:8080/`. If that bridge times out (as observed on Windows), use the explicit build override **and** ADB reverse together; never hardcode loopback without forwarding. Set `ANDROID_HOME` and add platform-tools to PATH.

```sh
# First time only: sdkmanager 'emulator' 'system-images;android-31;google_apis;x86_64'
# avdmanager create avd --name OutlyDemo_API31 --package 'system-images;android-31;google_apis;x86_64' --device pixel_4
# On Linux this script also works headlessly with the verified GPU fallback:
# emulator -avd OutlyDemo_API31 -port 5556 -no-snapshot -no-window -no-audio -gpu swangle_indirect -feature -Vulkan -cores 2 -memory 2048
emulator -avd OutlyDemo_API31 -port 5556 -no-snapshot
# Wait for adb -s emulator-5556 shell getprop sys.boot_completed to return 1.
python3 demo/demo.py reverse --serial emulator-5556
(cd android && bash gradlew -PoutlyBaseUrl=http://127.0.0.1:8080/ checkstyle testDebugUnitTest assembleDebug)
adb -s emulator-5556 install -r android/app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5556 shell am start -n it.unisa.outly/.MainActivity
```

On Windows use `demo\demo.bat reverse --serial emulator-5556`, `gradlew.bat` inside `android`, and Windows path separators. Reapply reverse after emulator/ADB restarts. Always specify the emulator serial: an attached physical phone is **not** an authorized fallback. If API31 system Toasts show the generic Android icon after repeated APK updates, inspect SystemUI logs for an obsolete APK path (`Failed to open APK`): reboot the demo emulator and reapply reverse. The manifest already uses the Outly logo for both app icons; no splash or custom Toast replacement is needed. This recovery was verified with the genuine empty-login validation Toast before/after reboot. Backend startup401 alone does not prove DB access: use `smoke.py` and the real Android flow.

Client-only walkthrough: login → activity search (Salerno/Arte, budget19 excludes,20 includes) → open Laboratorio teatrale demo → book → bookings/group/participants → cancel → logout. Home lists the generic API catalog, not personalized recommendations; chips open the search form with the exact catalog type selected. Sociality/difficulty affect compatibility, not hard exclusion. Tempo is an optional maximum activity duration in whole minutes: a blank field applies no duration filter; a supplied value must be positive. Search remains explicitly submitted with CERCA ATTIVITÀ; changing controls does not send live HTTP requests. Administrative reports/profile editing and client reports remain simulated and are not part of the verified organizer walkthrough. The in-memory bookings UI is not restored after restarting the app. Organizer management is shown only when the authenticated identity confirms that role. Both login and cookie restoration now obtain the explicit server identity; restoration uses `GET /api/sessioni/corrente`, so the backend must be updated together with the APK.

### Organizer requests and activity management

The administrator identity patch restricts every `admin*` destination and menu to a verified administrator. HTTP403 is an error, never a role signal. Logout resets UI identity/history immediately, but the persisted cookie is cleared only in the asynchronous callback (including failure). Do not claim immediate durable local sign-out while that callback is pending; offline logout does not prove server revocation.

This branch connects Profile → RICHIESTA ORGANIZZATORE to `POST /api/richieste-organizzatore`. Fill all six exercise fields, including an 11-digit VAT number and a complete HTTP(S) document reference accessible to the administrator. This is **a reference, not a file upload**; do not enter a private phone URI. The demo used the public W3C dummy PDF. Administrator login → GESTIONE RICHIESTE ORGANIZZATORE loads persistent pending requests; open the real request ID, enter a mandatory reason, then APPROVA or RIFIUTA. Administrative reports and deletion remain outside this integration.

Approval promotes the **same client account**: use the same email/password, not a new organizer account. Log out/login, restart for session restoration, or choose Profile → AGGIORNA RUOLO DAL SERVER. Profile → GESTIONE ATTIVITÀ appears only for the server-confirmed organizer role. Organizer/create/edit routes are guarded locally; the backend remains authoritative for role and ownership.

`GET /api/attivita/mie` returns only the current organizer's activities through the existing owner-filtered DAO query, including past activities. INSERISCI collects the complete write DTO: title, HTTP(S) photo reference (not upload or remote image rendering), description, date `dd/MM/yyyy`, time `HH:mm`, street/city/province, cost, duration, capacity, sociality, technical/physical difficulty, type and optional accessibility selections. Select MODIFICA #ID to load that activity's persisted details before editing. Server validation and the existing 48-hour modification rules are unchanged. Success is shown only after a successful HTTP response; return to the own list and reopen the same ID to reread it. Do not retry an uncertain network write blindly: refresh the list first.

Verification: backend `mvn -B verify` (49 tests), Android `checkstyle testDebugUnitTest assembleDebug` (26 tests), launcher (6 tests). Real API31 emulator → backend → isolated native MySQL acceptance exercised submission, admin approval/rejection with reason, same-account login/explicit refresh, owned-list empty/populated states, creation, selected-ID prefill/edit and SQL read-back. Negative HTTP checks covered duplicate pending/already-organizer requests, missing motivation, unauthorized roles, unauthenticated access, cross-owner edits, repeated decisions and incomplete activity data. Repository tests cover HTTP400/401/403/409/500 and network errors. Windows remains unverified. Full Android lint retains known pre-existing failures; no suppression was added. Build backend and APK from this branch together.

Search API: `POST /api/attivita/ricerca` accepts optional JSON `minutiDisponibili` (positive integer minutes, same unit as `durataMinuti`). Omitted or `null` means no duration filter; otherwise `durataMinuti <= minutiDisponibili` is required, including equality. Zero/negative values return HTTP400 `DATI_NON_VALIDI` with the existing validation response. No additional product maximum, date/time window or travel allowance is applied. For the 90-minute theater, 89 excludes and 90/91 include. The criterion does not affect the compatibility score.

Real screen recording, only after the walkthrough succeeds:

```sh
adb -s emulator-5556 shell settings put system show_touches 1
adb -s emulator-5556 shell settings get system show_touches # must return 1
adb -s emulator-5556 shell screenrecord --time-limit 180 /sdcard/outly-demo.mp4
# Exercise the UI while recording from another terminal; stop early with Ctrl+C.
adb -s emulator-5556 pull /sdcard/outly-demo.mp4 .local-demo/outly-demo.mp4
ffprobe -v error -show_entries format=duration,size .local-demo/outly-demo.mp4
# Emulator stop (separate from backend/DB stop):
adb -s emulator-5556 emu kill
```

## Schema provenance

`backend/src/main/resources/db/schema.sql` (relative to the repository root) is imported explicitly by `demo.py init`, never automatically at backend startup (`spring.sql.init.mode=never`). It is a one-time TLS-verified structure-only export using `SHOW FULL TABLES` and 12 `SHOW CREATE TABLE` calls. No remote table rows were selected/exported and no remote writes occurred. Exported auto-increment **counters** were removed; column attributes, keys and constraints were preserved. Temporary remote credentials were deleted after export. Local import was exercised on MySQL8.4.13; synthetic data live only in `Database.java`'s opt-in seed, separate from the schema.

Actual delivery evidence and PR/video links are provided in the attached `DELIVERY.md`; native Windows behavior must still be verified on the target laptop.
