# Personal touches: rules for recordings and drawings (task 1975)

The rules for tasks 1977 (say the child's name), 1978 (family voices and own animal sounds), 1979 (photograph a drawing), 1980 (the drawing comes alive) and 1981 (the build and privacy texts). The screens are in `docs/mockups/personal-touches/index.html`; the owner approves them at #1976 before any microphone or camera code is written.

Sources were read on 2026-12-28. **This is not legal advice.** "Our choice" marks a decision of ours that no outside rule requires; the reason is next to it. **UNVERIFIED** marks what I could not confirm.

## 1. In short
- Only a grown-up, past the gate, can record or take a picture. The child's screens can only play what is stored.
- Nothing leaves the device. No upload, sharing, export, cloud backup or third-party code that receives it.
- The app asks for consent on its own page before the system asks for the microphone or camera.
- While recording, a large red sign is on screen, with a timer and a Stop button.
- Every item can be deleted by itself, and everything at once.

## 2. Consent and permissions

| # | Rule | Source |
|---|---|---|
| C1 | Every recording, camera and list screen is behind the existing gate (3-second hold, then a multiplication). No child screen has a record or camera button, and no story page asks a child to record. | [App Review Guidelines](https://developer.apple.com/app-store/review/guidelines/) 1.3 (Kids Category, parental gate); gate spec in `STORE_COMPLIANCE.md` section 1 |
| C2 | The gate is not consent. The first time, a consent page says what is recorded, where it is kept and how to delete it. Nothing is turned on until the grown-up presses "Yes, turn it on". "Not now" is equally easy, and the rest of the app works the same. | Guidelines 5.1.4 ("the parental gate requirement ... is generally not the same as securing parental consent"), 2.5.14, 5.1.1(ii) (consent, and an easy way to withdraw it); [Play User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311) (prominent disclosure, affirmative action, no auto-dismissing) |
| C3 | The consent page comes before any system permission prompt. | Play User Data policy (disclosure "before requesting any permissions") |
| C4 | The microphone is asked for at the first press of Record, the camera at the first press of Take a picture. Never at launch, never both at once. | [Request runtime permissions](https://developer.android.com/training/permissions/requesting) ("in context"); Guidelines 5.1.1(iii) (only what is needed) |
| C5 | If refused, a screen says what is off and how to turn it on in the device's settings. No repeat prompting, and nothing else is blocked. | Same Android page ("Don't block the user", "gracefully degrade"); Guidelines 5.1.1(iv) |
| C6 | "Turn off and delete everything" withdraws consent: it deletes all items and shows the consent page again next time. The app keeps only the date and the version of the consent text, on the device. A changed text (new kind of data or new use) asks again. | Guidelines 5.1.1(ii); 5.1.1(i) (describe how to revoke consent) |
| C7 | No photo library, contacts, location or notification permission. The drawing comes from the camera inside the app only. | Our choice: no access to the family's photos. Guidelines 5.1.1(iii) |

### 2.1 Permission texts

**iPad** (`Info.plist`). Without the key, using the microphone or camera fails or crashes ([protected resources](https://developer.apple.com/documentation/uikit/requesting-access-to-protected-resources); the text must be specific and accurate).

| Key | Text |
|---|---|
| `NSMicrophoneUsageDescription` | Giggle Hollow uses the microphone only while a grown-up records a name, a story page or an animal sound. Recordings stay on this iPad. |
| `NSCameraUsageDescription` | Giggle Hollow uses the camera only while a grown-up takes a picture of a drawing. The drawing is cut out and kept on this iPad. The photo itself is not saved. |

**Android.** The manifest gets `RECORD_AUDIO` and `CAMERA`. The system writes its own prompt and an app cannot change its words, so the consent page and the screen behind the prompt give the explanation. Add `<uses-feature android:required="false">` for `android.hardware.camera`, `android.hardware.camera.autofocus` and `android.hardware.microphone`, or Play hides the app from devices without them ([uses-feature](https://developer.android.com/guide/topics/manifest/uses-feature-element)).

**Camera in the app, not the camera app** (our choice). A preview inside the app keeps the picture out of the photo library and lets us show our own sign. It needs the `CAMERA` permission. (Handing off to the camera app with `ACTION_IMAGE_CAPTURE` would leave the saving to another app. If it is ever used instead, note that [declaring `CAMERA` and not holding it makes that call fail](https://developer.android.com/reference/android/provider/MediaStore#ACTION_IMAGE_CAPTURE).) A new library for the preview (such as CameraX) goes into `docs/licenses/` and must be fit for a child-directed app (`STORE_COMPLIANCE.md` P5).

## 3. The visible sign while recording

| # | Rule | Source |
|---|---|---|
| V1 | While the microphone is open: a red bar across the top with a pulsing dot and the word "Recording", a timer counting up to the limit, a level meter that moves with the voice, and a Stop button at least 96 dp high. Recording starts only from a press on Record. | Guidelines 2.5.14 ("explicit user consent and ... a clear visual and/or audible indication"), which names the camera, microphone and other inputs |
| V2 | While the camera is on: the live picture fills the screen under a bar that says "Camera is on". The camera is off on every other screen. | Guidelines 2.5.14 |
| V3 | The system's own indicators stay visible; the app never covers them. They are extra, not our sign: older Android versions have none. | [iPhone and iPad indicators](https://support.apple.com/en-us/108331) (page is written for iPhone; iPad **UNVERIFIED**), [Android privacy indicators](https://source.android.com/docs/core/permissions/privacy-indicators) |
| V4 | No recording in the background. Leaving the app, locking the screen or pressing Back stops the microphone or camera at once, drops the unsaved take and closes the grown-up area. iOS gets no background audio mode for this. | Our choice: nothing records unseen |
| V5 | Limits: a name 5 seconds, a story page 60 seconds, an animal sound 10 seconds. At the limit it stops by itself and offers Listen, Save, Again. | Our choice: a forgotten recording ends |
| V6 | A take is stored only after "Save". "Record again" and "Back" delete it. | Our choice; Guidelines 5.1.1(iii) |

## 4. Where files are kept

| # | Rule | Source |
|---|---|---|
| F1 | **Android:** `getNoBackupFilesDir()/keepsakes/`. Internal app storage: other apps cannot read it, and it is removed on uninstall. | [App-specific storage](https://developer.android.com/training/data-storage/app-specific) |
| F2 | **Android backup:** that folder is never in a cloud backup or a device-to-device transfer. `allowBackup="false"` stays but is not enough alone: on some makers' Android 12+ devices it does not stop device-to-device transfer. | [Auto Backup](https://developer.android.com/identity/data/autobackup) (`getNoBackupFilesDir()` is always excluded), [Android 12 changes](https://developer.android.com/about/versions/12/behavior-changes-12) |
| F3 | **iPad:** `Library/Application Support/keepsakes/`, with `isExcludedFromBackup = true` on the folder, set again after each save. Not `Documents`; not `Caches` or `tmp`, which the system may empty. | [Optimizing backup](https://developer.apple.com/documentation/foundation/optimizing-your-app-s-data-for-icloud-backup), [isExcludedFromBackup](https://developer.apple.com/documentation/foundation/urlresourcevalues/isexcludedfrombackup) |
| F4 | Apple calls the exclusion guidance to the system, **not a guarantee**. Texts say the files are "left out of backups", never that a copy is impossible. | Same Apple page |
| F5 | Files: `name.m4a`, `voices/<story id>/<page id>.m4a`, `sounds/<friend or drawing id>.m4a`, `drawings/<id>.png`, and `index.json` (label, kind, date, size). The app keeps the dates itself and does not read file timestamps. No file name holds a person's name. | Our choice. Reading timestamps or disk space needs a declared reason on iOS ([required reason APIs](https://developer.apple.com/documentation/bundleresources/describing-use-of-required-reason-api), check at build time) |
| F6 | The photo stays in memory only. Only the cut-out drawing is written, as a PNG with no location or camera data. A take not yet saved lives in the cache and is deleted on Save, discard and next launch. | Our choice: a photo may show a room or a face. COPPA counts a photo or audio file with a child's image or voice as personal information ([16 CFR 312.2](https://www.law.cornell.edu/cfr/text/16/312.2)) |
| F7 | Cut-out runs on the device, in our own code. No network call, no online model, no SDK that sends usage data. | `APP_ARCHITECTURE.md` section 1; Guidelines 1.3 |
| F8 | No share, export or "save to photos" button. Family packs never contain these files. | Our choice; keeps section 7's answers true |
| F9 | A new or wiped device starts empty. The consent page says so. | Follows from F2 and F3 |

## 5. Deleting

| # | Rule | Source |
|---|---|---|
| D1 | "What is stored" lists every item (name, pages, sounds, drawings) with its date, size, and Play or View, plus the total. | [Privacy rules](https://developer.apple.com/app-store/review/guidelines/) 5.1.1(i) (retention and deletion explained); our choice of form |
| D2 | Each item has Delete, with a confirmation that names it. | Same |
| D3 | "Delete everything" removes all items and keeps consent. "Turn off and delete everything" also withdraws consent (C6). Both are on the list screen and ask once more. | Guidelines 5.1.1(ii), (i) |
| D4 | Delete removes the file, its index line and any temporary copy at once. There is no bin and no backup, so the confirmation says it cannot be undone. | Follows from F2 and F3 |
| D5 | Kept until a grown-up deletes it or deletes the app. On iPad, "Offload App" keeps an app's data (**UNVERIFIED**), so the texts say "delete the app". | [App-specific storage](https://developer.android.com/training/data-storage/app-specific) (Android uninstall) |
| D6 | After a delete the app goes back to its own narrator, sound or nothing. A missing or broken file is skipped silently for the child and marked in the list. | Our choice |

## 6. COPPA
- The app collects nothing, so it needs no verifiable parental consent: the FTC staff FAQ F.5 says, of an app that edits photos on the device, "You are not collecting personal information simply because your app interacts with personal information" that is stored on the device and never transmitted ([FAQ](https://www.ftc.gov/business-guidance/resources/complying-coppa-frequently-asked-questions)). F.5 is about photos. That it covers recordings the same way is our reading (**UNVERIFIED**; I did not find an answer on device-only audio, and did not read the whole page).
- Uploading or sharing any of these files would change this answer. That is a new task with new rules, not a small change.
- The owner decided on 2026-12-23 not to use a lawyer for the store answers (`STORE_COMPLIANCE.md` section 7, #2101). That was before recordings.

## 7. Privacy policy and store forms (task 1981, before the release that has these features)

All of these change in the same release. None changes before it.

### 7.1 Privacy policy (<https://agent7jacob.com/privacy/giggle-hollow/>)
Sources: Guidelines 5.1.1(i) (what, how, all uses, retention, deletion, revoking); Guidelines 5.1.4 (photos, videos and drawings are named as personal information); [Play User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311) (policy in the app and in Play Console); [Play Families](https://support.google.com/googleplay/android-developer/answer/9893335) (disclose microphone and camera sensor data collected from children).

Add this section, and set a new effective date:

> **Voices and drawings.** A grown-up can record a child's name, story pages and animal sounds, and take a picture of a drawing. This is off until a grown-up turns it on in the grown-up area. The microphone is used only while you record and the camera only while you take a picture, with a sign on screen. We keep only the recordings you save and the cut-out drawing, not the photo. They are used only to play them back in the app. They stay on this device: they are never sent to us or anyone else, and they are left out of iCloud and Google backups and device transfers. So they do not move to a new device. You can delete one, or all of them, in the grown-up area under "Voices and drawings". "Turn off and delete everything" also takes back your permission. Deleting the app deletes them.

Also change on the same page:
- "Android": the app now asks for the camera and microphone, only for this feature. Still no location, contacts, photos or notifications.
- "iPad": the same. The sentence saying a backup may include the app's data gets "except voices and drawings".
- "What stays on the device": add the recordings and cut-out drawings.
- "Deleting the data": add the deleting above.

### 7.2 App Store Connect
| Item | Answer | Source |
|---|---|---|
| App Privacy label | Stays **Data Not Collected**. "Collect" means sending data off the device; audio and photos kept only on the device are not sent. | [App privacy details](https://developer.apple.com/app-store/app-privacy-details/) |
| `PrivacyInfo.xcprivacy` | No new collected data types, tracking stays false. Check required reason APIs (F5). | Same; required reason APIs page |
| Age rating, User-Generated Content | Stays **None**: Apple's definition is "broad distribution of content created by users", and nothing is distributed. | [Age rating definitions](https://developer.apple.com/help/app-store-connect/reference/age-ratings-values-and-definitions) |
| Kids Category | Unchanged. No third party receives anything. | Guidelines 1.3 |
| Privacy policy URL | Unchanged; page updated (7.1). | Guidelines 5.1.1(i) |
| Review notes (`texts.json`) | Replace "The app uses no camera, microphone, ..." with the text below. | It would be false |

Review notes text:

> Grown-ups can record a name, story pages and animal sounds, and photograph a child's drawing. Go through the grown-up gate, then "Voices and drawings". A consent page comes first, then the system permission. A red "Recording" bar is shown while recording, and "Camera is on" while the camera is on. Files stay on the device, are excluded from backup, and can be deleted one by one or all at once. Nothing is uploaded. The app uses no location, contacts, photo library or notifications.

### 7.3 Google Play Console
| Item | Answer | Source |
|---|---|---|
| Data safety | Stays **no data collected or shared**. Data "only processed locally on the user's device and not sent off device does not need to be disclosed", which covers voice recordings and photos. | [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469) |
| Target audience, Families | Unchanged age groups. The in-app disclosure (C2), permissions and policy text above are what the policies ask for. | Play Families; Play User Data |
| Content rating questionnaire | "Users can interact or exchange content" stays No. | `store/FORMS.md` 2.2 |
| Privacy policy | Unchanged URL, page updated. | Play User Data |
| Listing | No new claim needed. If it mentions the feature: "Grown-ups can add their own voice and your child's drawings. They stay on your device." | Our choice |

### 7.4 In the app and the repo
- About, privacy summary: add "Voices and drawings you save stay on this device."
- `store/CLAIMS.md`: the row "No camera, microphone, ..." and `store/FORMS.md` section 3 (permissions) are rewritten.
- The merged-manifest audit (`STORE_COMPLIANCE.md` G4) expects `RECORD_AUDIO` and `CAMERA` and nothing else new.

## 8. Open points for the owner (#1976)
1. **Where is the recorded name heard?** The bundled and downloaded public stories never say a child's name (`PACK_FORMAT.md` rule 5); only a family pack does. The mockups assume it is also played when the home screen opens and at the end of a story. Without that, most users would record a name they never hear.
2. **The typed name is backed up on iPad today.** The settings file is in `Documents` (`SettingsFile.ios.kt`), which backups include; the live policy says a backup may include app data. F3 covers only the new files. Moving the settings file would be a separate task.
3. **No backup means a lost tablet loses the recordings.** That is what this task asked for. The other choice (letting them into the family's own backup) would need different texts.
4. **Camera only, no photo picker.** The brief of #1979 allows "camera or photo picker"; C7 drops the picker, so the app never opens the family's photos. A drawing already photographed has to be photographed again. If the picker is wanted, C7, F6 and the texts in 2.1 and 7 change.

Kept from the task briefs: the child picks who reads, the family voice or the narrator, and pages without a recording use the narrator (#1978). The cut-out has a simple eraser (#1979).

## 9. As built: the family voice (task 1978)
- `Narrator.sayPage(pageId, text, rate, onWord)` reads a story page (default: `say`). `readingPage` and `awaitPage()` hold the story back while a recording plays, also after a pick on a choose page.
- `keepsakes/FamilyNarrator` plays the recording of that page id. Every other line, and every page without a whole recording, goes to the narrator it wraps. The word highlight is an estimate from the recording's length.
- `keepsakes/OwnSounds` plays a friend's recorded sound wherever the app's own sound for that friend plays.
- The child picks who reads (`WhoReads`) each time a story with a recording opens. This screen is not in the mockups.

## 10. As built: the drawing as a friend (task 1980)
- Child screens read `Keepsakes.drawingFriends()`: whole files only, and none without consent of the current text (version 3). Under "What is stored" a grown-up can still view and delete.
- **Animal Friends book:** drawings come first, each with a page of its own. A tap makes it hop and sound, a held press pets it (wiggle, hearts, purr).
- **Sound:** `sounds/<drawing id>.m4a` if there is one, else the chosen friend's (`Keepsake.voice`), which is the family's own recording of that friend if there is one. Deleting a drawing deletes its sound.
- **Own sound:** recorded from the naming page ("Save and record its own sound") or from the drawing's view under "What is stored".
- **Scenes:** every second page of a story, one drawing in turn, behind the props and friends, in the spot farthest from the friends and the sun or moon. It takes no touches, so it is petted in the book only. The end screen and Home have no visitor.
- **Motion:** a move, then 3 s of rest. None when the device asks for less motion (Android "Remove animations", iOS "Reduce Motion") or in goldens.
