# Store limits and forms: where each one comes from

Read on **2026-12-22** (task 1990). Rules change; re-read at task 1994 and before each submission. A page marked "summary" was only available as a machine summary, not verbatim. Anything not confirmed is **UNVERIFIED**.

## Apple

| Item | Value used | Source | Status |
|---|---|---|---|
| Promotional text | 170 characters | <https://developer.apple.com/help/app-store-connect/reference/app-information/platform-version-information> | summary |
| Description | 4000 characters | same | summary |
| Keywords | 100 bytes | same | summary |
| What's New | 4000 characters | same | summary |
| Support URL, Marketing URL | whole URL with protocol; no length given | same | summary |
| App Review notes | 4000 bytes (checked as 4000 characters, stricter for ASCII text only) | not on the pages read | **UNVERIFIED** |
| App name, subtitle | 30 characters each | task brief (agent07). The two help pages that should state it (`required-localizable-and-editable-properties`, `localize-app-information`) gave no limit | **UNVERIFIED** on Apple's pages |
| Kids Category age band | "Choose whether your app or game is appropriate for ages 5 and under, 6-8, or 9-11." The selection cannot be changed once App Review approves the app (summary) | <https://developer.apple.com/app-store/kids-apps/> and <https://developer.apple.com/help/app-store-connect/manage-app-information/set-an-app-age-rating> | verbatim / summary |
| Age-rating descriptors | the list used in `FORMS.md` | <https://developer.apple.com/help/app-store-connect/reference/app-information/age-ratings-values-and-definitions> | summary. The exact questions and answer labels in App Store Connect were **not read**: answer in the form, and compare with the table |
| New descriptors due by 2027-01-12 | Shared Location, Dating and Relationships | <https://developer.apple.com/news/?id=yxkh08us> (read for task 1983) | |
| Privacy label: "collect" | "transmitting data off the device in a way that allows you and/or your third-party partners to access it for a period longer than what is necessary to service the transmitted request in real time" | <https://developer.apple.com/app-store/app-privacy-details/> | verbatim |
| IP address | not collected if "sent on a server call and not retained"; collected and stored: "declare the relevant data types based on how you use IP address" | same | verbatim |
| Privacy policy URL | "Privacy Policy (Required): The URL to your publicly accessible privacy policy." | same | verbatim |
| "Data Not Collected" | the form answer is "No, we do not collect data from this app" | <https://developer.apple.com/help/app-store-connect/manage-app-information/manage-app-privacy> | summary |

## Google Play

| Item | Value used | Source | Status |
|---|---|---|---|
| App name | 30 characters | <https://support.google.com/googleplay/android-developer/answer/9859152> | read |
| Short description | **80** characters | same | read |
| Full description | 4000 characters. "Character limits apply to both full-width and half-width characters." | same | read |
| Release notes ("What's new") | 500 characters | not on the pages read | **UNVERIFIED** (the checker uses 500) |
| Categories | Apps list (exact names): Art and Design; Auto and Vehicles; Beauty; Books and Reference; Business; Comics; Communications; Dating; Education; Entertainment; Events; Finance; Food and Drink; Health and Fitness; House and Home; Libraries and Demo; Lifestyle; Maps and Navigation; Medical; Music and Audio; News and Magazines; Parenting; Personalization; Photography; Productivity; Shopping; Social; Sports; Tools; Travel and Local; Video Players and Editors; Weather. **There is no Kids or Families category.** Games are genres (action, adventure, arcade, board, card, casino, casual, educational, music, puzzle, racing, role playing, simulation, sports, strategy, trivia, word). At most five tags. | <https://support.google.com/googleplay/android-developer/answer/9859673> | read |
| Target age groups | Age 5 and under; Ages 6-8; Ages 9-12; Ages 13-15; Ages 16-17; Ages 18 and over. Babies, toddlers and preschoolers "should only have the age group 'Ages 5 & Under' selected" (Families policy) | <https://support.google.com/googleplay/android-developer/answer/9867159>, <https://support.google.com/googleplay/android-developer/answer/9893335> | read |
| Ads declaration | Yes or No; must be done before "Target audience and content"; misrepresenting ads is a violation | <https://support.google.com/googleplay/android-developer/answer/9859455> | read. The exact question wording was not on the page |
| Content rating | Start from the App content page, "Select a category", complete the questionnaire. The question list is **not** on the help page | <https://support.google.com/googleplay/android-developer/answer/9859655> | the questions are **UNVERIFIED**; answers in `FORMS.md` are by topic |
| Data safety: "collect" | "transmitting data from your app off a user's device". Data "only processed locally on the user's device and not sent off device does **not** need to be disclosed." Ephemeral server processing need not be on the form. "Approximate location that is inferred, such as via IP address or Access Point Name, must be disclosed here." "You should disclose your collection, use and sharing of IP addresses based on their particular usage and practices." | <https://support.google.com/googleplay/android-developer/answer/10787469> | read |
| Data types and purposes | 14 type groups (location, personal info, financial info, health and fitness, messages, photos and videos, audio files, files and docs, calendar, contacts, app activity, web browsing, app info and performance, device or other IDs); purposes: app functionality, analytics, developer communications, advertising or marketing, fraud prevention/security/compliance, personalization, account management | same | read |
| Feature graphic (task 1972) | Required to publish. "JPEG or 24-bit PNG (no alpha)", "Dimensions: 1024px by 500px". No file-size limit stated for it (1024KB is the icon's, 8 MB the screenshots'). Advice: "Keep prominent visuals and the focal point towards the center"; "Avoid placing key elements (for example, brand logo, app name, primary slogan, and main UI) in the cutoff zones"; "Restrict background elements to the edges"; avoid pure white, black or dark gray; avoid fine detail; "Do not use prominent branding that is similar to your app icon"; no device imagery, store badges, third-party trademarks; avoid words such as "Best", "#1", "New", "Free", "Discount", "Sale". A play button is overlaid when a preview video does not autoplay. Alt text 140 characters or less. | <https://support.google.com/googleplay/android-developer/answer/9866151> (read 2026-12-23, machine-fetched; page shows no update date) | read. The cutoff zones are only red areas in diagrams that could not be read: their pixel size is **UNVERIFIED**, and so is the play button's size. The art keeps all words and faces at least 50 px from every edge and clear of the middle (x 412-612, y 150-350) |
| Families policy | Not mixed audience: no age screen. No AAID. Ads only from Families self-certified SDKs (we have none). | <https://support.google.com/googleplay/android-developer/answer/9893335> | read |

## Screenshots (task 1991)

Read on **2026-12-23**. Both pages were fetched by a tool, not seen in a browser; Apple's page came as a machine summary only (the page is about 98,000 characters, the verbatim part covered the first 40,000), so every Apple row is "summary".

| Item | Value used | Source | Status |
|---|---|---|---|
| Apple, 13-inch iPad | "2064 x 2752 pixels (portrait)", "2752 x 2064 pixels (landscape)", also "2048 x 2732" / "2732 x 2048". We make **2752 x 2064** (landscape) | <https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications> | summary |
| Apple, which sets | "iPad (if your app supports iPadOS): At least one screenshot for iPad 13-inch display." 12.9-inch and 11-inch fall back to the 13-inch set. No iPhone set (iPad only, `docs/PHONES.md`). The iPad-only case is not spelled out on the page | same | summary |
| Apple, count and format | at least 1 and up to 10 per device size; `.jpeg`, `.jpg` or `.png`; "Images can't include alpha channels or transparencies." | same | summary |
| Apple, words on pictures | no rule found on the page; it only says screenshots must follow App Review Guidelines 2.3.3 and 2.3.4 ("accurately represent the app experience"). Guideline 2.3.8 (no family or child names) is in `docs/STORE_COMPLIANCE.md`. The Guidelines themselves were **not read** for this task | <https://developer.apple.com/help/app-store-connect/manage-app-information/upload-app-previews-and-screenshots> | **UNVERIFIED** whether captions are allowed; they are short and describe the screen |
| Google, phone | "Upload between 2 and 8 phone screenshots"; each side 320 to 3,840 px; longer side at most 2.3 times the shorter; JPEG or 24-bit PNG, no alpha; up to 8 MB each | <https://support.google.com/googleplay/android-developer/answer/9866151> | read |
| Google, tablets | The page groups "tablets (7-inch and 10-inch)" and Chromebooks as large screens: at least 4 screenshots (up to 8 per device type), "between 1,080 and 7,680px" (this conflicts with the 3,840 general maximum on the same page), "Use a 16:9 aspect ratio for landscape". Recommendation eligibility: at least 4 screenshots at 1080 px or more. No separate 7-inch and 10-inch rules, no large-screen file-size limit | same | read; separate 7"/10" sizes **UNVERIFIED** |
| Google, words and extras | "Add taglines only if necessary to convey the key characteristics of the app or game." "Taglines should not take up more than 20% of the image." No device imagery, no store badge, no content suggesting ranking, awards, testimonials, price or promotion ("Best", "#1", "Top", "New", "Discount", "Sale"), no calls to action ("Download now"). "Screenshots must demonstrate the actual in-app or in-game experience." "Edit excess elements in the notification bar before submitting." | same | read |
| Our sizes | Play phone 1920 x 1080, Play 7-inch tablet 1920 x 1080, Play 10-inch tablet 2560 x 1440 (all 16:9 landscape, inside every limit above), Apple 13-inch iPad 2752 x 2064. Caption band is 15 percent of the height | | |
| Format we ship | JPEG, quality 92, no chroma subsampling, RGB (24-bit, no alpha), under 1 MB each. A 24-bit PNG of the same picture is 1.2 to 3 MB because of the app's paper grain | | both stores accept JPEG |

## Our own privacy page

Live at <https://agent7jacob.com/privacy/giggle-hollow/> (effective 2026-12-22, read the same day). Linked from every listing; never copied here. See `FORMS.md` for the comparison with each store answer.
