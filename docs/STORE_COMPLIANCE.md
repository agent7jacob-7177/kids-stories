# Store rules checklist (task 1983)

Checked on 2026-12-22 against the live pages linked below. **This is a checklist, not legal advice.** Items that need a lawyer are marked **LAWYER**. Anything I could not confirm on the source page is marked **UNVERIFIED**. Rules change, so re-read the linked pages again at task 1994 (release candidate) and before each submission.

Decided already (docs/PLAN.md): name Giggle Hollow, free, US first, no purchases, subscriptions or ads, no accounts, no analytics, nothing about the child leaves the device. The only network use is the story-pack download (docs/PACK_FORMAT.md, task 1949).

What the app does today, from the repo: no Android permissions are declared (`app/src/main/AndroidManifest.xml`, `allowBackup="false"`); the iOS `PrivacyInfo.xcprivacy` declares no tracking and no collected data, and `ITSAppUsesNonExemptEncryption` is false. The grown-up gate is a 3-second hold that opens Settings (name, sound, a "nothing leaves the device" note).

Status words: **Met** (true today), **Planned** (a task covers it), **Decision** (needs Jacob), **GAP** (no task covers it; see "Gaps" at the end), **LAWYER**.

## 1. Decisions this checklist asks for

| Question | Recommendation | Why | Who / task |
|---|---|---|---|
| Age band | Apple: **5 and under**. Google: **Ages 5 and under** and **Ages 6-8** | The main reader is 4-6, listens, is starting to read (docs/CONCEPT.md). Apple's page says "Choose whether your app or game is appropriate for ages 5 and under, 6-8, or 9-11" and does not say whether you may pick two, so pick one (UNVERIFIED for two). Google's rule: select more than one group "only if you have designed your app for and ensured that your app is appropriate for users within each of the selected age group(s)". The stories suit 6-8 too, and both groups are child-only, so the same Families rules apply either way. Choosing only "5 and under" on Google is also fine; the choice only changes who the store shows it to. | Jacob, at 1990 (forms) and 1995 |
| Enter the Apple Kids Category? | Yes | Our app already meets its rules (no ads, no analytics, no links out), and "For kids" wording in the metadata is reserved for it (guideline 2.3.8). Note it is a one-way door: once customers expect Kids Category rules the app must keep meeting them in later updates, even if you deselect the category (guideline 1.3). Apple's age-rating help page (summary only, UNVERIFIED verbatim) says the Kids selection cannot be changed once the app is approved. | Jacob, at 1995 |
| Is the 3-second hold a good enough parental gate? | **No, not for anything that links out.** Fine as the only door to Settings today. Replace it with a hold plus an adult-level task before About (privacy, credits, contact links) ships. | Apple's Kids page defines gates as "adult-level tasks that must be completed in order to continue using your app or game". Holding a button for 3 seconds needs no adult knowledge: a 5-year-old can do it. Apple's page shows a math gate and a question gate as examples. Apple gives no rule on hold gates (NOT FOUND) and Google's Families page gave no gate rule I could find (UNVERIFIED), so this is my reading of "adult-level". Keep the 96 dp slots and the "no non-touch way in" choice, and test the new gate with a real 5-year-old and a grown-up. Apple suggests a voiceover prompt for pre-literate children; for a gate that would help the child pass it, so do not read the challenge aloud. | 1985 (spec above) |
| Age assurance (Apple's Declared Age Range API, state app-store laws) | Do not adopt the API for 1.0. Ask counsel to confirm. | See row A8 and gap G2. | LAWYER |

## 2. Apple App Store

Guidelines page, last updated October 16, 2026: <https://developer.apple.com/app-store/review/guidelines/>. Kids page: <https://developer.apple.com/kids/>. Parental gates: the guideline links to <https://developer.apple.com/app-store/parental-gates/>, which currently shows the Kids page, so there is no separate gates text.

| # | Rule | Our status | Task |
|---|---|---|---|
| A1 | **1.3 Kids Category.** No links out, purchase opportunities or other distractions unless in a designated area behind a parental gate. | Met today (no links, no purchases). About, privacy and contact links need the new gate. | 1985 |
| A2 | **1.3.** Must comply with privacy laws on children's data. No personally identifiable or device information to third parties. | Met for the app's own data. The pack download sends an IP address and request headers to GitHub Pages (a third party). Whether that counts is **LAWYER** and the request must carry nothing extra. | 1949, gaps G1, G2 |
| A3 | **1.3 and 5.1.4(b).** No third-party analytics or advertising in the Kids Category. | Met. Keep it that way: no crash SDK either. | 1994 (audit, G4) |
| A4 | **1.3.** Kids Category requirements persist in updates. | Decision (see section 1). | 1995 |
| A5 | **Kids page: age band.** Pick 5 and under, 6-8 or 9-11 in App Store Connect. | Decision: 5 and under. | 1990, 1995 |
| A6 | **Kids page: parental gates** ("adult-level tasks"). | Gap in the gate, covered by 1985 once the spec in section 1 is used. | 1985 |
| A7 | **2.3.6.** Answer the age-rating questions honestly. Kids Category needs a calculated rating of 4+ or 9+ (summary of Apple's help page, UNVERIFIED verbatim). Help: <https://developer.apple.com/help/app-store-connect/manage-app-information/set-an-app-age-rating>. | Planned. Also: Apple's news post of 2026-11-02 says App Store Connect has new content descriptors (Shared Location, Dating and Relationships) and "All apps must have these declarations completed by January 12, 2027": <https://developer.apple.com/news/?id=yxkh08us>. That is before release, and nothing in the plan does it. | 1990 for the release answers; gap G3 for the January date |
| A8 | **Age assurance.** Apple says that in certain regions, where legally required, apps must check users' age with the Declared Age Range API, and the API "is available worldwide": <https://developer.apple.com/support/age-assurance/>. Utah (from 2026-05-06) and Louisiana (from 2026-07-01) share age categories for new accounts through the API: <https://developer.apple.com/news/?id=f5zj08ey>. Australia, Brazil and Singapore block 18+ apps for unconfirmed adults (same post). | Our app is rated for young children, has no accounts, and does not need to know a user's age. I found no exemption for such apps, so this is not confirmed. Texas SB2420: Apple's pages I read do not mention it (NOT FOUND). Whether any law applies to us is **LAWYER**. Do not adopt the API without that answer, since reading a child's age range is itself data handling. | Gap G2 |
| A9 | **5.1.1(i).** Privacy policy linked in App Store Connect and inside the app, easy to reach. It must say what data is collected, how, and all uses, plus retention, deletion and how to revoke consent. | Planned. The policy is a page on agent7jacob.com. The in-app link sits behind the gate. | 1986, 1985 |
| A10 | **5.1.4(a), (b).** Care with children's data, COPPA and GDPR; a privacy policy is required for Kids Category apps; the gate is "generally not the same as" parental consent. | Planned. We collect no personal data, so no consent flow is needed in 1.0. Phase 5 (recordings, photos of drawings) changes that, see A15. | 1986, 1975, 1981 |
| A11 | **5.1.1(iii) data minimisation, 5.1.1(v) no login.** | Met: no accounts, no data requested. The child's name is typed by a grown-up and stays on the device (`AppSettings`, DataStore). Store version must not ship a default name. | 1984 |
| A12 | **2.3.8.** Metadata, icons and screenshots suitable for 4+. "For Kids" and similar terms are reserved for the Kids Category. | Planned, with a gap: nothing lists an audit of icon, screenshots and listing text for this rule, nor for family names showing in screenshots. | 1991, 1972, gap G6 |
| A13 | **Privacy manifest and nutrition label.** `PrivacyInfo.xcprivacy` exists with the required-reason entries. The App Store privacy answers ("Data Not Collected") must match the app, including the pack download. Whether the download's IP address changes that answer is **LAWYER** and UNVERIFIED. I did not read Apple's privacy-details page. | Planned | 1990, G1 |
| A14 | **Generative AI.** Apple's guidelines list "AI content creation apps" under 1.2 (user-generated content safeguards) and, in 5.1.2(i), require explicit permission before sharing personal data with third-party AI. I found no rule that asks a developer to declare AI use for a story, voice or art. NOT FOUND, and I read only part of the page verbatim. | Not triggered: the app has no chat or runtime generation, and no personal data goes to any AI. Voluntary wording in section 4. | G5 |
| A15 | **Phase 5 (1.1 or later):** recordings, camera and photos. 5.1.4(b) names photos, videos, drawings and persistent identifiers as personal information. | Not in 1.0. The family pack (1974) imports a file the family already holds; recordings and drawings stay on the device by the rules of 1975. Re-run this checklist at 1981. | 1974, 1975, 1981 |
| A16 | **TestFlight, build and review basics** (SDK minimums, export compliance). Export compliance is declared in `Info.plist`. Apple's "upcoming requirements" page, <https://developer.apple.com/support/upcoming-requirements/>, shows an iOS 13 minimum "since September 9, 2026"; I did not read the whole page. UNVERIFIED for our build SDK. | Check at 1947 and 1994 | 1947, 1994 |

## 3. Google Play

Families policy: <https://support.google.com/googleplay/android-developer/answer/9893335>. Target audience and content: <https://support.google.com/googleplay/android-developer/answer/9867159>. Data safety: <https://support.google.com/googleplay/android-developer/answer/10787469>. None of these pages shows a date. All were read on 2026-12-22.

| # | Rule | Our status | Task |
|---|---|---|---|
| P1 | **Target audience and content.** Pick the age groups (5 and under, 6-8, 9-12, 13-15, 16-17, 18+). Any app with children in its target audience must follow the Families policy requirements. A privacy policy must be added first. | Decision: 5 and under plus 6-8 (section 1). Both are children, so Families applies in full. | 1990, 1986 |
| P2 | **Families: ads.** Only Families Self-Certified Ads SDKs for children. | Met: no ads at all. | – |
| P3 | **Families: identifiers.** Child-only apps "must not transmit Android advertising identifier (AAID)" and "should not request AD_ID permission when targeting Android API 33 or higher". | Met today (no permissions). A library can add `AD_ID` through manifest merge, so check the merged manifest. | G4, 1994 |
| P4 | **Families: permissions and location.** No location permission or precise location. | Met | – |
| P5 | **Families: APIs and SDKs** must be approved for child-directed services. | Met: no Play services (PLAN.md); the shared libraries are Compose, DataStore, Kotlin. The download client needs a check. | G4 |
| P6 | **Families: content appropriate for children.** | Planned: the story checker and Sonnet edit pass (1950-1954). | 1952, 1954 |
| P7 | **Families: privacy policy** "accurately reflects data collection and handling". | Planned | 1986 |
| P8 | **Mixed audience** needs a neutral age screen. | Not applicable: we target children only, so no age screen. If Jacob later adds 9-12 or older groups this changes. | – |
| P9 | **Data safety form.** All developers must complete it, "even developers with apps that do not collect any user data", and give the privacy policy link. Google defines "collect" as "transmitting data from your app off a user's device". The page says approximate location inferred from an IP address must be disclosed. Whether a plain download's IP address must be declared is NOT FOUND, so: **LAWYER**/UNVERIFIED. | Planned | 1990, G1, G2 |
| P10 | **Closed test for new personal accounts:** at least 12 testers opted in for 14 days in a row before production (<https://support.google.com/googleplay/android-developer/answer/14151465>). The page covers personal accounts created after 2023-11-13 and says nothing on organisation accounts (NOT FOUND). Whether our account is personal is UNVERIFIED. | Planned | 1350, 1992, 1993, 1997 |
| P11 | **AI-generated content policy.** <https://support.google.com/googleplay/android-developer/answer/14094294> says developers must make sure their generative AI apps "do not generate offensive content" and covers chatbots, text/voice-to-image apps and AI voice or video of real people. The main policy is at answer/13985936 and I did not read it. No developer declaration of AI use was found (NOT FOUND). | Our app ships fixed, reviewed stories and generates nothing on the device, so it is probably outside this policy. UNVERIFIED. The voice is synthetic and not a real person's voice. | G5 |
| P12 | **US state app-store laws.** Google says "A few U.S. states have passed laws requiring app stores to provide users' age information to developers", offers the Play Age Signals API (beta), "doesn't mandate" its use, and says "It is your responsibility to determine whether and how these laws apply": <https://support.google.com/googleplay/android-developer/answer/16569691>. States and dates NOT FOUND. | **LAWYER**. Not adopted in 1.0. | G2 |
| P13 | **Release basics:** target API level (we target API 37 per APP_ARCHITECTURE section 13), signing, 64-bit, app content declarations (ads: none; target audience; data safety; news and so on). The target-API page, answer/11926878, was not read. UNVERIFIED. | Planned | 1988, 1989, 1990, 1987 |

## 4. Wording of AI use (where a store asks, and in About)

I found no field in either store that asks for a declaration of AI use in a story, a voice or art (Apple: NOT FOUND; Google: NOT FOUND). Both stores' AI rules are about apps that generate content for the user, or share personal data with an AI. Giggle Hollow does neither. Still, to be honest and ready for review questions, say it plainly in About, on the privacy page and in the listing. Draft text (Jacob approves; the art line waits for task 1348):

- **Stories.** "The stories are written with the help of AI and are read and checked by people before they appear in the app. The app itself has no chatbot and makes nothing up while a child is using it."
- **Voice.** "The narrator's voice is computer-made. It is not a recording of a real person." (The voice is Qwen3-TTS, an open-weight model, picked as sample D; licence record in task 1973.)
- **Art.** If the art source is AI-drawn: "The pictures are made with the help of AI and edited by hand." If it is bought or drawn by a person, say that instead. Decided at 1348 (options in 1963).
- **Privacy.** "No part of the app sends a child's name, voice or anything about them to an AI service or to anyone else." This holds only while the app keeps its rules. Stories are written and edited on our own machines before publishing; none of that involves a child's data.
- If a reviewer asks (Apple review notes, Play policy form): the content is pre-generated, human-reviewed and shipped as fixed files; there is no runtime generation, no user prompt and no user-generated content.

## 5. COPPA basics (US)

Sources: FTC six-step plan <https://www.ftc.gov/business-guidance/resources/childrens-online-privacy-protection-rule-six-step-compliance-plan-your-business> (page dated May 2026) and the FAQ <https://www.ftc.gov/business-guidance/resources/complying-coppa-frequently-asked-questions> (FTC staff views, not binding). The Rule text on eCFR (16 CFR Part 312) could not be fetched here, so rule definitions below come from the FTC pages and are UNVERIFIED against the rule itself.

| # | Point | Our status | Task |
|---|---|---|---|
| C1 | COPPA "applies to operators of websites and online services that collect personal information from kids under 13." It applies "only to those websites and online services that collect, use, or disclose personal information from children" (FAQ C.1). | The app collects none. Data kept only on the device is not collected: "You are not collecting personal information simply because your app interacts with personal information" stored on the device (FAQ F.5). | – |
| C2 | Personal information includes persistent identifiers such as an IP address or device ID, and a photo, video or audio file with a child's image or voice. | Phase 5 recordings and photos would be personal information if they ever left the device (they must not). The download sends an IP address to GitHub. | 1975, G1 |
| C3 | Exception: persistent identifiers used only for "support for the internal operations" of the service, when no other personal information is collected (FAQ C.5). | Whether a pack download served by a third-party host fits is **LAWYER**. | G2 |
| C4 | The Rule was amended on 2025-04-22 (FAQ banner). The compliance date and which duties are new (security programme, retention policy, separate consent to third-party disclosure) are NOT FOUND on the pages I read. These duties bind operators who collect children's data. | If we collect none they should not apply. **LAWYER** to confirm. | G2 |
| C5 | No privacy policy is required under COPPA when nothing is collected; the FTC only recommends one (FAQ C.1). The stores require one anyway. | Planned | 1986 |

## 6. Task cover map

- 1984 Store version (no family content, no default name): A11, A12.
- 1985 Gate to store standard plus About (privacy, credits, contact): A1, A6, A9, section 4. Use the gate spec from section 1: hold plus an adult-level task; do not read the challenge aloud.
- 1986 Privacy page on agent7jacob.com: A9, A10, P7, C5. Must describe the pack download exactly.
- 1990 Store texts and forms: A5, A7, A13, P1, P9, P13, section 4.
- 1991 Screenshots and preview: A12.
- 1992, 1993, 1997 Play test and production: P10.
- 1994 Release candidate: re-read this page, audit A3, P3, P5.
- 1995 Final OK: age band, Kids Category, counsel answers.
- 1996 App Store submission: reviewer notes for Kids Category, the gate and the download.

## 7. Gaps found, and where they went

G1 and G4: #2100. G2: #2101, decided on 2026-12-23: both stores get "no data collected", without a lawyer check. G3: #2102 (Apple's page confirms the January 12, 2027 date for all apps; it asks for the answers with an app update or questionnaire change, so Build 3 on TestFlight does not wait for it). G5: added to #1985, #1986 and #1990. G6: added to #1991.

| ID | Title | Why | Size | Blocks |
|---|---|---|---|---|
| G1 | Download privacy check: what the pack request reveals | Apple 1.3 forbids sending device information to third parties; Play and Apple both ask what the app sends off the device. The request goes to GitHub Pages. Check the final client sends no cookies, no device model or app-identifying header beyond what the platform forces, and no query string tied to the child; record exactly what GitHub can see (IP address, request time, file name), and use it in the privacy page and the store privacy answers. | S | 1986, 1990, 1994 |
| G2 | Lawyer review: privacy policy, GitHub IP exposure, age-assurance laws | Needs a lawyer, not us: (a) does the download's IP address count as collection under COPPA or Play's Data safety, or fit the internal-operations exception; (b) do the amended COPPA Rule, Texas, Utah or Louisiana app-store age laws, Apple's Declared Age Range duties, or Google's Play Age Signals touch a free, no-account, child-directed app; (c) read the final privacy policy; (d) whether Giggle Hollow needs a business entity or contact address in the policy. Jacob decides how far to go; at minimum, record a written "checked, not required" answer. | S (Jacob) | 1995, 1996, 1997 |
| G3 | Answer Apple's new age-rating declarations before 2027-01-12 | Apple says all apps must complete the new declarations (Shared Location, Dating and Relationships) by that date. The Giggle Hollow record already exists for TestFlight. Whether an unanswered record blocks builds is UNVERIFIED. | XS | 1947 (Build 3 to TestFlight), 1996 |
| G4 | Build audit: merged manifest, SDKs, iOS privacy manifest | Check the merged Android manifest has only the INTERNET and ACCESS_NETWORK_STATE permissions and no `AD_ID`, no location, no Play services SDK; check the download client is an approved kind of library for child-directed apps; check `PrivacyInfo.xcprivacy` still matches the code once the download exists, and no analytics or crash SDK crept in. Re-run for each release candidate. | XS | 1992, 1994 |
| G5 | AI-use wording in About, the privacy page and the listing | The texts in section 4 need a home and an owner. 1985 and 1990 do not mention AI. Needs the art source from 1348 and the voice record from 1973. | XS | 1985, 1986, 1990 |
| G6 | Store metadata audit | Apple 2.3.8 (4+ suitable icons and screenshots, "For Kids" wording only because we are in the Kids Category) and 1984's "no family content": no task checks icon, screenshots, preview, subtitle and description for children's or family names. | XS | 1991, 1996 |
