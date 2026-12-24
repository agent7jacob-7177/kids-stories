# Store forms: answers for Giggle Hollow 1.0

Task 1990. Settled: name Giggle Hollow, free, US first, no purchases, subscriptions or ads, no accounts, no analytics (`docs/PLAN.md`); age band Apple 5 and under, Google 5 and under plus 6-8 and the AI wording (`docs/STORE_COMPLIANCE.md` sections 1 and 4); support address support@agent7jacob.com; privacy page <https://agent7jacob.com/privacy/giggle-hollow/>; story downloads on by default. Limits and sources: `SOURCES.md`. The texts: `texts.json`. The claims and their proof: `CLAIMS.md`.

Status words: **Answer** (fill in as written), **DECIDED** (the owner decided on 2026-12-23, #2101), **UNVERIFIED** (the exact form wording was not readable). Jacob does the final click at #1995.

## 1. App Store Connect

| Field | Answer |
|---|---|
| Name, subtitle, promotional text, keywords, description, What's New, support URL, privacy URL | `texts.json`, `apple` |
| Support URL | The privacy page, because it holds the contact address. **OPEN for Jacob**: a dedicated support page would be better, none exists |
| Marketing URL | leave empty |
| Copyright | 2026 and the owner's name, the same as on our other apps' listings (**DECIDED** 2026-12-23) |
| Price | Free. Availability: United States first (#1350) |
| Primary category | **UNVERIFIED**: Apple's category list was not read. Pick the nearest of Books or Entertainment; avoid Education (we make no learning claim) |
| Kids Category | Yes ("Made for Kids"), age band **5 and under**. Apple's help says the choice cannot be changed once App Review approves the app (summary). A one-way door, decided in `STORE_COMPLIANCE.md` section 1 |
| Devices | iPad only (`iosApp/project.yml`) |
| Export compliance | No non-exempt encryption (`ITSAppUsesNonExemptEncryption` is false in `iosApp/iosApp/Info.plist`) |
| App Review notes | `texts.json`, `apple.review_notes`. No sign-in, so no demo account |

### 1.1 Age rating

Apple's questions and answer labels were not readable here, so the labels below are from Apple's definitions page (summary). Match them to the form. Expected result: **4+**, which the Kids Category needs.

| Descriptor | Answer | Why |
|---|---|---|
| Parental Controls | None | The grown-up area changes settings; it does not restrict a child's access to content. Re-read the definition on the form: if Apple counts it, answer yes (4+ either way) |
| Age Assurance | None | No age check, no accounts |
| Unrestricted Web Access | None | One link to our privacy page, behind the gate |
| User-Generated Content | None | The child types nothing and shares nothing |
| Messaging and Chat | None | |
| Social Media | None | |
| Shared Location | **No** (agent07, #1983) | No location at all |
| Advertising | None | |
| Profanity or Crude Humor | None | |
| Horror/Fear Themes | None | Stories are checked to be gentle (`tools/validate_story.py`, task 1950) |
| Alcohol, Tobacco, or Drug Use | None | |
| Dating and Relationships | **No** (agent07, #1983) | |
| Medical or Treatment Information; Health or Wellness Topics | None | |
| Mature or Suggestive Themes; Sexual Content or Nudity | None | |
| Cartoon or Fantasy Violence | None | No violence in the stories. Re-read before 1.0 if the pilot stories add any |
| Realistic Violence; Guns or Other Weapons | None | |
| Gambling, Simulated Gambling, Contests, Loot Boxes | None | |

The new descriptors (Shared Location, Dating and Relationships) are due for all apps by 2027-01-12 (#2102).

### 1.2 App Privacy (nutrition label)

| Part | Answer |
|---|---|
| Privacy policy URL | <https://agent7jacob.com/privacy/giggle-hollow/> |
| Do you or your third-party partners collect data from this app? | **DECIDED: No** ("No, we do not collect data from this app", shown as "Data Not Collected"). Basis: Apple defines collect as off-device transmission "in a way that allows you and/or your third-party partners to access it for a period longer than what is necessary to service the transmitted request in real time", and says an IP address "sent on a server call and not retained" need not be disclosed. We never receive any data and never see GitHub's logs. Known doubt: GitHub, the web host, may keep the IP address of a download in its own logs. No lawyer has checked this |
| Tracking | No. Matches `iosApp/iosApp/PrivacyInfo.xcprivacy` (no tracking, no collected data) |

If the answer ever becomes yes, `PrivacyInfo.xcprivacy` and the privacy page change in the same release (G1, #2100).

## 2. Google Play Console

| Field | Answer |
|---|---|
| App name, short description (80), full description (4000), release notes | `texts.json`, `google` |
| App or game | App |
| Category | **Books and Reference** (nearest to a picture book with narration). Alternative: Entertainment. Not Education (no learning claim) and not Parenting (that is for pregnancy and childcare). There is **no Kids or Families category** (`SOURCES.md`). Whether to add tags is UNVERIFIED (the tag list was not read); at most five |
| Free or paid | Free |
| Contact email | support@agent7jacob.com |
| Privacy policy | <https://agent7jacob.com/privacy/giggle-hollow/> |
| Contains ads | **No** |

### 2.1 Target audience and content

| Question | Answer |
|---|---|
| Target age groups | **Age 5 and under** and **Ages 6-8** (agent07, #1983). Both groups are children, so the Families policy applies to everything. Google's Families page says babies, toddlers and preschoolers "should only have" 5 and under; choosing only that group is also fine and the choice only changes who Play shows the app to |
| Appeals to children | Yes (children are the audience) |
| Ads (the step inside this section) | The app has no ads, so no self-certified ad SDK question applies (the form asks it only when ads exist) |
| Mixed audience / age screen | Not applicable, no age screen |
| Families policy | The app is child-only: no ads, no advertising ID, no location, no accounts |

Answered in Play Console on 2026-12-23: ages 5 and under and 6-8; the owner gave the certification on children's laws himself; Teacher Approved program: not included (can be changed later).

**AI asset declaration (store listing, Review step):** "Label assets as created or edited using AI", all 17 pictures. The art is our own vector code made with AI help (`docs/licenses/RIGHTS.md`), so the label is the honest answer.

### 2.2 Content rating

Entered in Play Console on 2026-12-23 (task 1992), category "All Other App Types", contact support@agent7jacob.com. Result: ESRB Everyone, PEGI 3, USK all ages, ClassInd all ages, 3+ elsewhere.

| Question (short) | Answer |
|---|---|
| Ratings-relevant content (sex, violence, language) in the app package | No |
| Users can interact or exchange content | No |
| Features content that is not part of the first download | **Yes**: the daily stories are downloaded. The summary then says "App features or promotes online content" |
| That content can be violent, sexual, offensive, or show drugs (4 questions) | No (`tools/validate_story.py` and the human review) |
| Promotes or sells age-restricted items; shares location; sells digital goods; cash rewards; browser or search engine; news or educational product (6 questions) | No |

### 2.3 Data safety

| Question | Answer |
|---|---|
| Does your app collect or share any required user data types? | **DECIDED: No.** Basis: the download sends only the request for a public file; the app sends nothing about the user (name, play, device identifiers), and we infer nothing from the request. Known doubt: Google also says to disclose "collection, use and sharing of IP addresses based on their particular usage and practices", and GitHub Pages sees the IP address. No lawyer has checked this. If Google objects: Approximate location, collected, purpose App functionality |
| Data encrypted in transit | Yes (HTTPS only, `docs/PACK_FORMAT.md` section 8). The form asks this only if data is collected |
| Users can request deletion | The app holds nothing on a server, so there is nothing to delete; only asked if the answer above is yes |
| Independent security review | No |
| Families commitment | Yes, the app follows the Families policy (UNVERIFIED label wording) |

Other App content declarations, entered on 2026-12-23: privacy policy URL; ads No; sign in details "No part is restricted"; advertising ID No (no `AD_ID` in the merged manifest of 0.2.0); government No; financial features none; health features none. The target-audience form also asks the owner to certify that the app complies with all laws on children (COPPA and GDPR are named); only the owner can give that answer.

## 3. Do the store answers agree with the privacy page?

Compared on 2026-12-22 with the live page (effective 2026-12-22). No disagreement with an answer that does not hang on the IP question.

| Point | Store texts and answers | Privacy page | Match |
|---|---|---|---|
| No accounts, ads, purchases, analytics, crash tools | listings, review notes, labels | same | yes |
| Only network use is the story download, from GitHub Pages, over HTTPS | listings, review notes | same; at most once a day, after an hour if the last try failed | yes |
| What GitHub sees | review notes: IP address of any request | IP address, time, file, app name | yes (the page names more; the review note is a summary) |
| What is not sent | review notes: no identifier, cookie, query, child data | child's name or play, device or advertising IDs, model, language, cookies, accounts | yes |
| Downloads can be off; Wi-Fi only | listings | grown-up settings, Wi-Fi only unless changed | yes |
| Link behind the gate | review notes, listings | one link in the grown-up area behind a 3-second hold and a multiplication question | yes |
| AI wording | listings, in the same words as `AboutScreen.kt` | same meaning | yes |
| Permissions | "no camera, microphone, location, contacts or notifications" | same, plus internet and network state on Android | yes |
| Name of the publisher | copyright line as on our other apps | the page names the publisher | check on the live forms that they are the same |
| COPPA or other law | never mentioned | never mentioned | yes |
| IP address collected? | No (sections 1.2 and 2.3) | says GitHub can see it, and that the publisher gets no logs | yes: both say that we collect nothing and that GitHub, as the host, sees the request |

If this answer is ever changed, the privacy page, `PrivacyInfo.xcprivacy`, both store forms and the "Data" lines of the listing change together.
