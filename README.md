<p align="center">
  <img src="docs/logo.png" alt="DualTone logo" width="140">
</p>

<h1 align="center">DualTone</h1>

<p align="center">
  <b>Separate ringtones for each SIM.</b><br>
  Give SIM 1 and SIM 2 their own incoming-call sounds on Android 17+.
</p>

<p align="center">
  <img alt="Android 17+" src="https://img.shields.io/badge/Android-17%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.5-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="No internet permission" src="https://img.shields.io/badge/network-none-success">
</p>

---

DualTone is a small utility for dual-SIM Android phones. Pick a ringtone for SIM 1, another for SIM 2, and every incoming call plays the sound that belongs to the SIM it arrived on — no more guessing which line is ringing.

It uses Android 17's native per-SIM ringtone support, so the choice is written to the same place the system Settings app uses. That means it works with **Google Phone** and other dialers instead of fighting them, and the selected ringtone shows up under **Settings → SIMs → Ringtone**.

## Screenshots

| Light | Dark |
|:---:|:---:|
| <img src="docs/screenshot-light.png" width="300" alt="DualTone in light mode"> | <img src="docs/screenshot-dark.png" width="300" alt="DualTone in dark mode"> |

The UI follows your wallpaper palette via **Material You** dynamic color and switches automatically between light and dark mode.

## Features

- **One ringtone per SIM** — pick any sound from the system ringtone picker.
- **Silent per SIM** — mute one line without silencing the other.
- **Preview** — listen to a SIM's ringtone before assigning it.
- **Physical SIM and eSIM** — both are detected and labelled.
- **Material You** — dynamic color, light/dark theme, Material 3 Expressive.
- **Live status** — shows whether routing is active, plus the last SIM a call was routed to.
- **Self-healing** — re-applies the per-SIM values when the app opens or a call comes in, so system changes don't silently undo your setup.
- **No audio interception** — DualTone hands the ringtone to the platform; it doesn't play or record calls.
- **Offline and private** — the app has no `INTERNET` permission and collects nothing.

## Requirements

- **Android 17 (API 37) or newer.** Per-SIM ringtones are built on the platform API added in Android 17.
- A device with **two active SIMs** (physical, eSIM, or a mix).
- The permissions/roles listed below. Android grants the call-screening role to only one app at a time.

## Install

### From a release (recommended)

1. Open the [**Releases**](../../releases/latest) page of this repository.
2. Download the latest `app-release.apk` (or the `.apk` attached to the release).
3. Open the downloaded file on your phone and allow **Install unknown apps** for your browser or file manager when prompted.
4. Launch **DualTone** and complete the setup steps below.

You can also sideload it over USB:

```bash
adb install -r app-release.apk
```

> No release published yet? Use the build-from-source steps below.

### Build from source

You need JDK 17+ and the Android SDK with **API 37** installed.

```bash
git clone https://github.com/XCroatoanX/DualTone.git
cd DualTone
./gradlew :app:assembleDebug
```

The APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

For a signed release build you also need a keystore. Create `release.jks` in the project root
(or adjust `signingConfigs` in `app/build.gradle.kts`), then provide the credentials through
`KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`:

```bash
KEYSTORE_PASSWORD=... KEY_ALIAS=... KEY_PASSWORD=... ./gradlew :app:assembleRelease
```

## First-run setup

DualTone needs four grants before it can route calls reliably. Open the app and use the **Allow** buttons in the setup card — each one opens the right system screen.

| Grant | Why it is needed |
|---|---|
| **Call screening role** | Lets DualTone see an incoming call (and its target SIM) before the phone starts ringing. |
| **Modify system settings** (`WRITE_SETTINGS`) | Allows DualTone to assign the chosen ringtone to each SIM. |
| **Phone state** (`READ_PHONE_STATE`) | Identifies SIM 1/SIM 2, subscription IDs, and carrier names. |
| **Contacts** (`READ_CONTACTS`) | Android only delivers calls from saved contacts to a call-screening app when this is granted. Without it, calls from people you know would ring with the wrong sound. |

Once the card says **Active for dual-SIM calls**, tap **Change ringtone** on each SIM, choose a sound, and you're done. Use **Reset** to return a SIM to the system default, or choose **Silent** in the picker to mute that SIM.

## How it works

Android 17 introduced per-`PhoneAccountHandle` ringtones. Telecom resolves the sound for an incoming call like this:

```java
RingtoneManager.getRingtoneUriForPhoneAccountHandle(context, call.getTargetPhoneAccount());
```

That value is stored in `Settings.System` under a derived key:

```
ringtone_id_<PhoneAccountHandle.id>
```

For SIM accounts, the handle ID is the subscription ID, so a SIM with subId `4` uses `ringtone_id_4`. If the key is absent, Android falls back to the global `Settings.System.RINGTONE`.

DualTone finds the `PhoneAccountHandle` for each slot and writes the same key directly. Writing the raw setting (instead of calling the public setter) is deliberate: on devices where per-account ringtones are disabled, the unused key is simply ignored rather than overwriting the global ringtone.

On devices without native per-SIM support, DualTone keeps a fallback path that temporarily swaps the global ringtone during an incoming call and restores it afterwards.

## Troubleshooting

- **Calls from contacts use the wrong ringtone** — make sure Contacts access is granted. Android hides contact calls from screening services otherwise.
- **A SIM shows "System default" again after a system update** — open DualTone once; it re-applies the configured values on resume.
- **Ringtone doesn't change in system Settings** — check that the SIM is active and that the app has both the call-screening role and Modify system settings. Then re-open DualTone.
- **Nothing rings** — confirm the SIM isn't set to **Silent** in DualTone, and that Do Not Disturb isn't enabled.

## Tech stack

- Kotlin + Jetpack Compose (Material 3 Expressive)
- `CallScreeningService` + `TelephonyManager` / `TelecomManager`
- `RingtoneManager` per-account APIs (Android 17)
- Min SDK / target SDK: 37

## Project layout

```
app/src/main/java/com/example/dualtone/
├── data/       Ringtone selection, persistence, per-account settings
├── telecom/    Call screening service, SIM resolver, ringtone sync
└── ui/         Compose UI and Material You theme
```

---

<p align="center"><sub>Made for dual-SIM phones that deserve better than one ringtone.</sub></p>
