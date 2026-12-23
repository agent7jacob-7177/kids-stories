# Data safety: Giggle Hollow (`com.code7.kidsstories`)

Audit date: 2026-12-22, source at `origin/main`. File references are `path:line` in the repository root.

## 1. Code audit

### Headline: nothing contradicts "no accounts, no analytics, no ads"

No sign-in, advertising or analytics/crash SDK was found. A few facts are easy to miss and are listed in the "Surprises" subsection.

### 1.1 Network hosts the app contacts

| Host | When | What is sent | What comes back | Reference |
|---|---|---|---|---|
| `agent7jacob-7177.github.io` (GitHub Pages) | At most once every 24 h (see section 1.3) | An HTTPS GET for `/kids-stories/packs/v1/index.json`, with an `If-None-Match` header holding the ETag the server gave earlier. No query string, no body, no custom headers, no account or device identifier added by the app. As with any HTTP request, the server sees the device's IP address and the OkHttp default User-Agent. | `index.json` or 304 | `shared/src/androidMain/kotlin/com/code7/kidsstories/pack/HttpUrlPackTransport.kt`; base URL compiled into the app |

That is the only network code in the app: the pack download client is the only user of the HTTP client. HTTPS is used; the manifest sets no `usesCleartextTraffic`.

Not present: no search-term request, no analytics, no crash reporting, no ads SDK, no WebView, no in-app browser.

### 1.2 Permissions (merged release manifest)

Generated with `./gradlew :app:processReleaseManifest --offline`; result read from `app/build/intermediates/merged_manifests/release/processReleaseManifest/AndroidManifest.xml`. The app's own manifest is `app/src/main/AndroidManifest.xml`.

| Permission | Declared by | Why |
|---|---|---|
| `INTERNET` | app (`AndroidManifest.xml:5`) | Story-pack download (section 1.1) |
| `POST_NOTIFICATIONS` | app (if present) | Not in 1.0; planned only if daily reminders are added |

No location, contacts, camera, microphone, storage, phone or account permissions. `<queries>` (`AndroidManifest.xml:8-12`) only checks that the system text-to-speech engine exists.

`android:allowBackup="false"` (`AndroidManifest.xml:15`): Android Auto Backup is disabled.

### 1.3 Data stored on the device

| Store | Content | Reference |
|---|---|---|
| DataStore preferences (`giggle_hollow.preferences_pb`) | `childName` (cleaned to letters/spaces/hyphens/apostrophes, max 20), `soundOn` (boolean) | `settings/AppSettings.kt`; path from `settings/PersistentStores.kt` |
| DataStore preferences (same file) | Progress: `paths_<storyId>` (set of path strings), `friends_met` (set of friend ids) | `settings/PersistentProgressStore.kt` |
| `packs/installed.json` | Applied `pack_version` and per-story sha256 of downloaded files | `pack/` package |

None of the user-created data (child's name, progress, settings) is sent anywhere by the app. There are no identifiers (no advertising ID, no install ID) in the code.

### 1.4 Accounts, analytics, ads, payments

- Accounts or login: none (no auth code, no sign-in strings).
- Analytics, crash reporting, attribution, ads: none. Dependencies are in `app/build.gradle.kts` and `gradle/libs.versions.toml`: Compose, DataStore, Kotlin. No Firebase, Crashlytics, AdMob, Play Services or Facebook SDKs.
- In-app purchases/subscriptions: none (no billing library).
- User-generated content or sharing between users: none.

### 1.5 Third-party content and licences

| Content | Source | Licence | Where credited in app/repo |
|---|---|---|---|
| Code | This repository | MIT (`LICENSE`) | `README.md` |
| Fonts (Andika, Fredoka) | SIL Open Font License 1.1 | `docs/licenses/` |
| Sound effects | Rendered locally by `tools/sfx/render_sfx.py` (stdlib `wave`/`math`) | MIT (same as code) |
| Narration clips | Qwen3-TTS, VoiceDesign sample D | Apache-2.0 | `docs/design/voice/` |
| Stories | Local model (Qwen3.6-35B-A3B) + human edit | MIT (same as code) |

### 1.6 Surprises worth a look

1. The pack download sends an IP address to GitHub Pages (a third party). Whether this counts as "collection" under COPPA or Google's Data Safety is **LAWYER** / UNVERIFIED. The request carries no user data, identifiers, or query parameters beyond what any plain HTTP GET reveals.
2. The child's name, if entered by a grown-up, is stored in DataStore and used locally for fill-ins (`{child}` becomes the name or `friend`). It never leaves the device.
3. The app uses the platform's TTS engine as a fallback for lines with no clip. A third-party TTS engine could use the network; that is the engine's behaviour and outside the app's control.

## 2. Google's definitions that decide the answers

Quoted from https://support.google.com/googleplay/android-developer/answer/10787469:

- "Collect" means transmitting data from your app off a user's device. This includes data sent by libraries and SDKs.
- "Sharing" refers to transferring user data collected from your app to a third party.
- Data processed only on the device is not "collected", because nothing is transmitted off-device.

### 2.1 Does on-device processing count? No

The child's name, progress, settings, and downloaded stories never leave the device through the app, so they are not "collected".

### 2.2 Does the pack-download request count? OPEN

The only transmitted data is an HTTP GET to GitHub Pages for a static file, with an ETag. The app does not transmit any user-provided data, search term, identifier, location or content. The one thing every network request reveals is the IP address and User-Agent to the receiving server.

Assessment: Google's form asks about "user data types" in the listed categories. The app adds no identifier or user data to the request. The IP address that the server inevitably receives is not data the app collects or stores. However, whether a plain download's IP address must be declared as "approximate location" or "device or other IDs" is **NOT FOUND** / UNVERIFIED.

Risk: a stricter reviewer could argue the IP address transmitted to a third-party host is "Device or other IDs" or "approximate location" collected. If you want to be maximally conservative, declare nothing but keep this reasoning on file.

## 3. Play Console Data safety form, question by question

### Data collection and security

| Question | Answer | Basis |
|---|---|---|
| Does your app collect or share any of the required user data types? | **No** | 1.1, 1.3, 1.4, 2.1, 2.2 |
| Is all of the user data collected by your app encrypted in transit? | Not asked when the answer above is No. If shown: Yes (HTTPS only) | 1.1 |
| Do you provide a way for users to request that their data be deleted? | Not asked when nothing is collected. If shown: not applicable; no data is held by the developer. Users can delete all on-device data by clearing app storage or uninstalling. | 1.3 |
| Committed to the Play Families Policy? | **Yes** | The app targets children 4–6 |
| Independent security review (optional) | No | |
| Account creation method (App access / data deletion URL) | The app has no accounts, so no account-deletion URL is needed. | 1.4 |

### Per data type (Console categories)

Because the first answer is No, the per-type sections are skipped. For the record, each category is "Not collected, not shared":

| Category | Types | Collected | Shared | Reason |
|---|---|---|---|---|
| Location | Approximate, precise | No | No | No location permission or API |
| Personal info | Name, email, user IDs, address, phone, race, political or religious beliefs, sexual orientation, other | No | No | No accounts or forms. The child's name (if entered) stays on the device. |
| Financial info | Payment info, purchase history, credit score, other | No | No | No billing |
| Health and fitness | Health, fitness | No | No | Not used |
| Messages | Emails, SMS/MMS, in-app messages | No | No | Not used |
| Photos and videos | Photos, videos | No | No | No camera access |
| Audio files | Voice or sound recordings, music, other audio | No | No | The app only plays bundled clips; no microphone |
| Files and docs | Files and docs | No | No | No file access permission |
| Calendar | Calendar events | No | No | Not used |
| Contacts | Contacts | No | No | Not used |
| App activity | App interactions, in-app search history, installed apps, other user-generated content, other actions | No | No | Progress and settings stay on the device |
| Web browsing | Web browsing history | No | No | The app has no browser; no WebView |
| App info and performance | Crash logs, diagnostics, other performance data | No | No | No crash or analytics SDK |
| Device or other IDs | Device or other IDs | No | No | No advertising ID or install ID is read. See 2.2 for the IP address caveat. |

### Other Play Console declarations related to this audit

- Ads: **No, the app contains no ads.**
- Permissions declaration: none of the sensitive/restricted permission forms apply.
- Privacy policy URL: https://agent7jacob.com/privacy/giggle-hollow/
- Government app: No. News app: No. Financial features: none. Health features: none.
