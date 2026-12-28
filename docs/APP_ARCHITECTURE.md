# Giggle Hollow app architecture (contract for phase 2)

Every phase-2 brief points here. It fixes the modules, the files each task owns, the signatures that cross task boundaries, and the gate. If something you need is not covered here, stop and report it rather than inventing an interface. Task 1317 wrote this; changes go through agent07 main.

## 1. Principles
- **Port the prototype; don't redesign it.** `prototype/src` is the spec for layout, art, timings and interactions:
  - `art.js` has the drawings, spots and zones.
  - `player.js` has the flow, help moments, timings and voice.
  - `player.css` has the sizes, the card and the paper look.
  
  Open `prototype/dist/player.html` (built by `python3 prototype/build.py`) to compare. `docs/STORY_FORMAT.md` and `kit/kit.json` are the data contract.
- **Platforms.** Android phones and tablets, iPad only on Apple (Jacob, 2026-12-23; `docs/PHONES.md`). Landscape only, offline-first. Bundled stories always work with no network. No accounts, ads or analytics. Nothing about the child leaves the device.
- **Network (changed by task 1949).** The one allowed network use is the story-pack download defined in `docs/PACK_FORMAT.md`: plain HTTPS GETs of static files from GitHub Pages, with no identifiers, query data, cookies or analytics, switchable off in settings. It adds the Android `INTERNET` permission and (task 1961, for the "Wi-Fi only" setting) `ACCESS_NETWORK_STATE`, a normal permission that asks the user nothing, and nothing else. Settings has the switches: downloads on or off (on by default; off means no request at all) and Wi-Fi only (on by default). A failed or partial download never changes the shelf. Every other network call is still forbidden, and no task adds one without agent07 main changing this section. The phase-2 tasks (1318-1341) make no network calls; only task 1958 adds the downloader.
- **Where the code lives.** All UI and logic are in `:shared` `commonMain` (Compose Multiplatform). Platform code goes in `androidMain`/`iosMain`, and only behind the `expect`/interface seams named below. `:app` and `iosApp/` stay thin shells.
- **No new libraries.** No task adds a dependency or edits `gradle/libs.versions.toml`, `settings.gradle.kts` or a `build.gradle.kts`, except where section 3 names an owner. If you need one, stop and report it.
- **Every tap must register.** In the browser prototype some taps were lost, so these rules apply to every task:
  1. Every tappable thing has a hit area of at least 96 dp, larger than its drawing where needed (use `Modifier.minimumInteractiveComponentSize()` or explicit padding on the pointer target, not on the drawing).
  2. Every tap gives visible feedback, even when it is not the answer: at least a small bounce on what was touched plus `Sfx.POP`. A tap on empty stage gives a soft ripple.
  3. Taps are accepted while things animate. Never disable input during an animation; queue or merge the event instead.
  4. Nothing invisible lies over the stage. The banner, card and overlays consume pointer events only inside their visible bounds.

## 2. Modules and packages
Package root `com.code7.kidsstories`, all under `shared/src/commonMain/kotlin/com/code7/kidsstories/` unless noted.

| Package / file | Owner (task) | What |
|---|---|---|
| `App.kt` | 1318, then 1329, then 1337 (HOME) | Root composable. HELP1 makes the placeholder list open stories; HOME replaces it with navigation. No one else edits it. |
| `content/` | 1325 MODEL | Story and kit models, JSON config, `ContentRepository`. Replaces `BundledContent.kt`. |
| `engine/` | 1326 ENGINE | `StoryEngine`, fill-ins, paths. |
| `progress/ProgressStore.kt` | 1326 ENGINE | Interface plus an in-memory implementation. |
| `art/` + `composeResources/drawable/` + `tools/art_export/` | 1324 ART | Exported drawings, generated geometry, `Art` lookup. |
| `stage/` | 1327 SCENE | Stage scaling, `SceneView`, layout, `SceneRefs`, `Look`. |
| `card/`, `narration/` + `composeResources/font/` | 1328 CARD | Story card, `Narrator` and its platform implementations, fonts. |
| `help/HelpMoment.kt`, `HelpHost.kt`, `HelpRegistry.kt`, `TapMoment.kt`, `SayMoment.kt`, `RubMoment.kt` | 1329 HELP1 | The help framework and three moments. |
| `player/StoryScreen.kt` | 1329 HELP1 | Puts scene, card, help and the next arrow together. |
| `help/FindMoment.kt` | 1330 FIND | Stub created by HELP1. |
| `help/CountMoment.kt` | 1331 COUNT | Stub created by HELP1. |
| `help/DragMoment.kt` | 1332 DRAG | Stub created by HELP1. |
| `help/ColorMoment.kt`, `help/ChooseMoment.kt` | 1333 CHOOSE | Stubs created by HELP1. |
| `help/Hints.kt` | 1334 HINTS | Stub created by HELP1. |
| `friends/` | 1335 LIFE | Friend reactions and idle life. |
| `sound/Sounds.kt` | 1317 (this contract) | Interface, `Sfx` and `NoSounds`. Don't change the API. |
| `sound/PlatformSounds*.kt` + `composeResources/files/sfx/` + `tools/sfx/` | 1336 SOUND | Clips and the player. |
| `nav/`, `home/` | 1337 HOME | Navigation and the home screen. Also creates the `end/` and `settings/` stubs. |
| `end/` | 1338 END | End screen and the Animal Friends book. |
| `bedtime/` | 1339 BED | Night palette and the bedtime switches. |
| `settings/` | 1340 GATE | Grown-up gate, settings, persistent stores. |
| `app/src/androidTest/`, `.github/workflows/emulator.yml` | 1341 TESTS | Instrumented smoke over all paths. |

Tests go next to the code they test: `shared/src/commonTest/kotlin/com/code7/kidsstories/<package>/...Test.kt`. Screenshot goldens are in `:app`, one file per feature: `app/src/test/java/com/code7/kidsstories/<Feature>ScreenshotTest.kt`, with goldens under `app/src/test/screenshots/<feature>_*.png`. Never append to another task's test file.

UI strings stay inline in the composables for now (English only). Story text comes from the story files.

## 3. Shared files with a single editor
- `shared/build.gradle.kts`: only 1325 MODEL, to write the story index (section 4). Later tasks: report, don't edit.
- Committed resources (drawables, fonts, sound clips) go in `shared/src/commonMain/composeResources/` as usual. Compose reads `build/generated/bundledContent` instead (its `customDirectory`), and the `copyBundledContent` task merges that folder with the stories, the kit and the story index. Never point Compose at another directory, and never commit anything under `build/`.
- `.editorconfig`, `config/detekt/detekt.yml`: only 1324 ART, to exclude `art/generated/`.
- `app/build.gradle.kts`, `.github/workflows/emulator.yml`: only 1341 TESTS.
- `app/src/main/java/com/code7/kidsstories/MainActivity.kt`: only 1328 CARD, to hand the Android context to the narrator, and 1336 SOUND, for the same reason. These are one-line, additive changes.
- Files owned by an earlier task: a later task may add an optional parameter whose default keeps today's behaviour, and must say so in its summary. Nothing else.

## 4. Content (1325 MODEL)
`content/StoryModels.kt`, `content/KitModels.kt` and `content/ContentJson.kt` decode every field of `docs/STORY_FORMAT.md` and `kit/kit.json`. `ContentJson` sets `classDiscriminator = "type"` and does not ignore unknown keys, so a field the models lack fails the test instead of vanishing. Help specs are a sealed class whose names don't clash with the UI moments:

```kotlin
@Serializable sealed class HelpSpec {
    abstract val prompt: String
    abstract val after: String?
    @Serializable @SerialName("tap") data class Tap(val target: String, override val prompt: String, override val after: String? = null) : HelpSpec()
    @Serializable @SerialName("find") data class Find(val target: String, @SerialName("hide_in") val hideIn: String, ...) : HelpSpec()
    @Serializable @SerialName("count") data class Count(val kind: String, val n: Int, ...) : HelpSpec()
    @Serializable @SerialName("say") data class Say(val target: String, val line: String, ...) : HelpSpec()
    @Serializable @SerialName("rub") data class Rub(val target: String, ...) : HelpSpec()
    @Serializable @SerialName("drag") data class Drag(val item: String, val to: String, ...) : HelpSpec()
    @Serializable @SerialName("color") data class Color(val target: String, val options: List<String>, ...) : HelpSpec()
    @Serializable @SerialName("choose") data class Choose(val options: List<ChooseOption>, ...) : HelpSpec()
}
```

The other model types:
- `Story`, `Page`, `Scene`, `FriendPlacement`, `PropPlacement`, `ChooseOption`.
- The enums `StoryMode` (DAY, BEDTIME) and `Pose` (HAPPY, SLEEPY, WORRIED), with `@SerialName` values in lower case.
- `Kit`, `KitSetting`, `KitProp`, `KitFriend`.
- Times of day stay `String` (`day`, `sunset`, `night`, as the kit lists them).

`content/ContentRepository.kt`:

```kotlin
class ContentRepository(private val read: suspend (path: String) -> ByteArray = { Res.readBytes(it) }) {
    suspend fun kit(): Kit
    suspend fun storyIds(): List<String>      // from files/stories/index.json
    suspend fun story(id: String): Story
}
```

The Gradle task `copyBundledContent` also writes `files/stories/index.json`, a sorted list of ids taken from the file names, so a new story needs no code change. Delete `BundledContent.kt` and move its test and its one use in `App.kt` to the repository.

Done when the tests decode the kit and all three edited stories, and when they check one page of every help type field by field.

## 5. Engine (1326 ENGINE)
Pure Kotlin, no Compose. `engine/StoryEngine.kt`:

```kotlin
class StoryEngine(story: Story, childName: String?) {
    val state: StateFlow<EngineState>
    fun helpDone(result: HelpResult = HelpResult.Done)  // current page's moment finished
    fun next()                                           // only when state.value.nextAvailable
    fun choose(optionIndex: Int)                         // choose pages only; goes to option.next
    fun restart()
}
data class EngineState(
    val page: Page, val pageNumber: Int, val text: String, val prompt: String, val after: String?,
    val helpDone: Boolean, val nextAvailable: Boolean, val ended: Boolean,
    val memory: StoryMemory, val path: String,          // path = choice indexes so far, e.g. "01"
)
sealed interface HelpResult {
    data object Done : HelpResult
    data class ColorPicked(val color: String) : HelpResult
    data class Chosen(val index: Int) : HelpResult
}
data class StoryMemory(
    val colors: Map<String, String> = emptyMap(),           // target -> kit colour, kept on later pages
    val attached: Map<String, List<String>> = emptyMap(),   // drag target -> items given to it (carrot nose, scarf)
)
fun allPaths(story: Story): List<String>
```

- **Fill-ins** (`engine/FillIns.kt`): `{child}` becomes the child's name, or `friend` when no name is set. `{color}` becomes the colour picked on the latest colour page. Both apply to `text`, `prompt` and `after`.
- **Memory:** colours and attached items carry into later pages. The scene draws them (prototype `snowmanStart`, `afterHelp`).
- **Progress:** `progress/ProgressStore.kt` holds this interface and `InMemoryProgressStore`. 1340 GATE adds the persistent one.

  ```kotlin
  interface ProgressStore {
      suspend fun pathsFound(storyId: String): Set<String>
      suspend fun addPathFound(storyId: String, path: String)
      suspend fun friendsMet(): Set<String>
      suspend fun addFriendsMet(ids: Collection<String>)
  }
  ```

- **Tests:** walk all 12 paths of the three stories and compare the page sequences with `python3 prototype/render.py smoke` (pages listed in `docs/design/prototype/README.md`). Also test fill-ins, memory carry-over, and that `next()` is refused before the help is done.

- **Decisions (task 1326, from `player.js`):**
  - A choose page's pick is its help moment. `choose(i)` works without `helpDone()` first, and `helpDone(Chosen(i))` does the same as `choose(i)`. A plain `helpDone()` on a choose page does nothing.
  - `nextAvailable` is false on choose pages and on the end page. `pageNumber` counts pages shown, from 1, so a choice moves it on by one, just as `next()` does.
  - A second `helpDone()` on the same page is ignored, so an item is never attached twice. A `ColorPicked` colour that isn't one of the page's options is not remembered.
  - `{color}` is the raw kit colour id (`red`), as in `afterHelp`, and it is empty before any pick. The prototype fills `{color}` only in `after`. The engine also fills it in `text` and `prompt`, though no bundled story uses it there.
  - `{child}` is the name as given, or `friend` when it is null or blank. Narration clips (`files/voice/manifest.json`, task 1363) are looked up by these exact filled-in strings, so fill-ins must not change without re-rendering.
  - A story that links to a missing page id throws.

## 6. Art (1324 ART)
- **Export.** `tools/art_export/` (Node, no npm packages) loads `prototype/src/art.js` with a fake `window` and writes one SVG per item into `build/art-svg/`, which is not committed. The items are:
  - every friend in every pose: `friend_<id>_<pose>`, plus `friend_<id>_portrait` where the friend has a `pv` viewBox;
  - every prop: `prop_<kind>`, plus `prop_<kind>_<color>` for colourable props in the 7 kit colours;
  - each setting's far and mid layers per time: `setting_<id>_<time>_far` and `_mid`;
  - `sun`, `moon`, `cloud`, `hand`.
  
  Resource names use underscores (`lily-pad` becomes `lily_pad`).
- **Convert.** Phase 6 replaces this art, so a faithful copy matters more than an elegant one, and the cheapest route that passes is the right one. The converted files go under `shared/src/commonMain/composeResources/` and are committed, so builds need no Node or browser.
  - Start with a spike on 3 items: `friend_pip_happy`, `prop_apple` and `setting_pond_day_far`. Render them on Android (Roborazzi) and compile for iOS. Take the first route that passes:
    1. **Android-vector XML** in `drawable/`. Path data carries over as it is; circles, ellipses and rects become paths, transforms become groups, and gradients become `aapt:attr` gradients.
    2. **PNG rasters** of the same SVGs, rendered by headless Chromium (Playwright, as `prototype/render.py` does) into `drawable-xxhdpi/`. A setting layer is 2360 x 1640 px, twice the stage, and friends and props are three times their stage size. This route keeps the prototype's gradients and filters exactly. Keep the whole set under 20 MB.
  - Mixing routes is fine, e.g. vectors for friends and props and PNGs for setting layers.
  - Write the choice and the reason into this section.
  - Filters (blur, drop shadow) never go into vectors; SCENE draws the shadows.
- **Geometry.** The same tool writes `art/generated/ArtGeometry.kt` from `art.js`: spots and zones per setting, `ZONE_OF`, prop sizes (`w`, `h`, origin bottom-centre), friend scale and facing, sky gradients, sun and moon positions per setting and time, and `PAINT` colours. Numbers are never typed by hand.
- **API** (`art/Art.kt`):

  ```kotlin
  object Art {
      fun friend(id: String, pose: Pose): DrawableResource
      fun portrait(id: String): DrawableResource
      fun prop(kind: String, color: String? = null): DrawableResource
      fun settingLayer(setting: String, time: String, layer: SettingLayer): DrawableResource?   // FAR, MID
      val sun: DrawableResource; val moon: DrawableResource; val cloud: DrawableResource; val hand: DrawableResource
  }
  ```

- **Review.** `tools/art_export/contact_sheet.py` puts every exported item on one PNG next to the prototype's own rendering, for a vision check (`docs/design/art/contact_sheet.png`).
- **Route chosen (task 1324).** `tools/art_export/run.sh` regenerates everything (SVGs, `ArtGeometry.kt`, drawables, contact sheet). The spike items `friend_pip_happy`, `prop_apple` and `setting_pond_day_far` came out identical to Chromium as Android-vector XML, so route 1 is the default. `convert.py` falls back to route 2 per item when the SVG uses something VectorDrawable cannot carry:
  - **Vector (80 items, `drawable/*.xml`):** seven of the nine friends in every pose, every prop except the blanket (all colours), snowman body, firefly and lantern, the snowman overlays, every `_far` layer, sun, cloud and hand.
  - **PNG (24 items):** Matt and Misha (hound's-tooth and plaid patterns), the six `_mid` layers (linear gradients on a bounding box), the moon, firefly and lantern (radial gradients), the blanket and snowman (`stroke-dasharray`).
  - Props and friends are PNG at 3x in `drawable-xxhdpi/`. The `_mid` layers are 2x (2360 x 1640) and so live in `drawable-xhdpi/`, where 1 dp equals 1 stage unit. Total committed art is about 1.5 MB.
  - Callers size every drawing explicitly (`Modifier.size`), so the intrinsic size of a PNG does not matter. Vector drawings are drawn in stage units: 1 dp = 1 stage unit.
  - Not verified: how iOS draws the vector XML (only `compileKotlinIosSimulatorArm64` runs here). If iOS renders a vector wrongly, force the kind to PNG with `convert.py --force png`.
- **What the export bakes in.**
  - Poses: the exporter applies `player.css` for them. Happy has open eyes, sleepy has the closed-eye arcs, worried has open eyes plus brows. The `eh` (bliss) eyes are not exported.
  - Shadows: friend shadows and grounded-prop shadows are removed, so SCENE draws them. The paper filter is not applied.
  - Friend size: a friend is drawn into a `FRIEND_BOX_W x FRIEND_BOX_H` box (180 x 187, from `player.css` `.friend`) times `FriendGeo.scale`, with its feet at the bottom-centre of the view box. It is not drawn at its view box size. `IN_TREE_SCALE` is the extra scale for the `tree` spot.
  - Props: each is drawn at `w + 2*PROP_PAD` by `h + 2*PROP_PAD`, origin at the bottom-centre of the unpadded box.
  - Setting layers: both are 1180 x 820 and drawn at the stage origin. The window colour of the snowy hill at night is baked into its layers.
- **Additions to the list above.** `prop_snowman` is the bare snowman. `player.css` shows the nose and scarf only after the story gives them, so they are overlays in the same box: `prop_snowman_nose`, `prop_snowman_scarf` and `prop_snowman_scarf_<color>`, reached by `Art.snowmanNose` and `Art.snowmanScarf(color)`.
- **Gaps for SCENE (1327).** Not in `art.js`, so not in `ArtGeometry`: cloud positions, sizes and drift (`player.js` `renderScene`), the time tints (`player.css` `.tint.t-*`), twinkle and halo positions. Read them from `player.js` and `player.css`. `Art.portrait` returns the happy pose for friends without a `pv` view box, which has the full friend view box. Committed drawables reach the app through `copyBundledContent` (section 3). `Res` is `internal` to `:shared`, so `:app` tests reach drawings only through `Art`.

- **Final art in the app (task 1966).** `tools/art_export/run.sh` was re-run on the final kit art of task 1965: friends, props, settings, sun and moon come from `art.js` as before, and `ART.GRASS` is new. Everything below is on top of that.
  - **Grass.** `export_art.mjs` writes `grass_<setting>_back` and `grass_<setting>_front` (1180 x 70 vectors, only the strip from stage y 750 down: a stage-sized vector costs about 16 MB of bitmap on a tablet, `Art.grass(setting, GrassRow)`). SCENE draws them as their own layer (`GrassLayer`) after the friends and before the light and grain, so it is in front of the friends and props and behind the card and controls, which are drawn by the screen above the scene. It is two images with no pointer input and no `TrackBounds`: it takes no touch, and the scene's gesture handler still sees every tap and drag under it. The lowest spot or zone point is y 656 and the grass starts near y 760, so no tap target, drag target, hint or friend's face is under it. It is multiplied by the same time tint as the scene (the tint is drawn below the friends, so the grass gets it as a colour filter).
  - **Worried mouth.** `art.js` gives every friend whose mouth smiles (Fern, Tully, Bo, Luna, Matt, Misha; Pip, Olive and Hazel have a beak or a nose only) a `smile` group and a `wmouth` group. `player.css`, `render_kit.py` and `poseSvg` in `export_art.mjs` show `wmouth` and hide `smile` in the worried pose only; happy, sleepy and bliss keep the smile (bliss and sleepy show no `wmouth`). The blink variants come from the same pose export. `docs/design/style/worried-mouths.png` shows happy next to worried.
  - **Cookie clear of the card (task 2289).** The pond's third front place moved from (58, 694) to (58, 668): a cookie there (50 high) reached 16 units into the text card, which starts at y 678 (820 - 14 - 128), on a tablet and a sideways phone. `WindowSizeScreenshotTest.storyCookiesTablet`/`storyCookiesPhone` check every ground-level pond place is above the card. Goldens that changed: `scene_pond_sunset`, `end_pip`, `end_pip_phone`, `home_end`, `hints_color`, `color_choose_swatches` (only the cookie moved).
  - **Look, matched to the approved scenes (`docs/design/style/scene-*.jpg`).** Shadows now depend on how far a drawing is from the page (`ShadowDepth`: far, mid, props, friends, and the grass, which throws its shadow up), with the offsets, blur widths and strengths of `render_kit.py`, as five tinted copies, no blur filter. A warm light high on the right and a faint brown vignette are two radial gradients, drawn once into one 295 x 205 picture that is stretched over the finished scene (`Modifier.sceneLight`). Ground shadows on snow are stronger and blue-grey, so white Bo, the snowman and the snow pile stand out.
  - **What still differs from the scene JPGs.** The shadow is five copies, so its edge is a little steppier than a real blur. The paper fibre is the app's 256 px noise tile at a lower alpha, not `feTurbulence`. The night friends' brightness is the app's own (`nightFriendFilter`). Clouds drift and the halo is plain alpha (section 7, "Look"). The JPGs have no pop-up, no snow and no card.
  - **Prop places.** At the pond the fifth water place moved from (590, 545), which sat right behind a friend standing at `middle`, to (478, 552) on the pond's left shore, and the third front place moved from (120, 646), which touched the tree trunk, to (58, 694) beside the root. Spots, zones and drag targets are otherwise as they were.

## 7. Stage and scene (1327 SCENE)
- **Stage** (`stage/Stage.kt`): a fixed stage of 1180 x 820 units (`kit.stage`), scaled to fit and centred, with letterbox bars in the look's paper colour.

  ```kotlin
  @Composable fun Stage(modifier: Modifier = Modifier, content: @Composable StageScope.() -> Unit)
  interface StageScope : BoxScope { val scale: Float; fun Float.su(): Dp }   // stage units -> dp
  ```

- **Scene** (`stage/SceneView.kt`):

  ```kotlin
  @Composable fun SceneView(
      scene: Scene, memory: StoryMemory, refs: SceneRefs, look: Look = Look.PAPER,
      modifier: Modifier = Modifier,
      onTap: (TargetRef?) -> Unit = {},                    // null = empty stage
      friendModifier: (id: String) -> Modifier = { Modifier },
  )
  sealed interface TargetRef { data class Friend(val id: String) : TargetRef; data class Prop(val kind: String, val index: Int) : TargetRef }
  class SceneRefs { fun bounds(ref: TargetRef): Rect? }  // stage units, updated as things move
  ```

  - **Layers**, back to front, follow `player.js` `renderScene` and `DEPTH`: the sky gradient for the time; the sun or moon; clouds drifting slowly; the setting's far layer; its mid layer; props laid out in their zones (`ZONE_OF`, in zone order, `count` copies); friends at their spots in their pose. A `hidden` friend is not drawn until its find moment reveals it.
  - Colours and attached items from `memory` are drawn too.
- **Paper look** (`stage/Look.kt`, `enum class Look { PAPER }`): match `player.css` `.look-paper`, i.e. soft drop shadows under props and friends, the pop-up lift, and the paper grain. Other looks come later.
- **Built (task 1327).** Files: `stage/{Stage,SceneView,SceneRefs,SceneLayout,SceneConstants,Look}.kt`. Decisions and gaps:
  - **Extra optional parameters** (defaults keep the contract's behaviour): `Stage(look = Look.PAPER)`; `SceneView(..., animate = true, snowmanItems = emptySet())`. `animate = false` freezes drift, twinkles, snow and the pop-up entrance (goldens). `snowmanItems` is what the snowman wears from page 1; use `snowmanStartItems(story)` (port of `snowmanStart`). **SceneView only sees a scene, so STORY SCREEN (1329) must pass it**; the engine's `memory.attached["snowman"]` and `memory.colors["scarf"]` add what the child gave.
  - **Taps.** One tap = release within touch slop; it is not consumed, and a tap a `friendModifier` consumes is not reported. Hit area = the live drawing bounds grown by 24 units each side, and at least 96 dp (`SceneRefs.minHitUnits`, set from the screen). Where areas overlap the nearest centre wins, then the one drawn on top. `SceneRefs.bounds` is the visible footprint (friend box, prop `w x h` without padding), read from layout on each call, so it includes the 1.04 layer scale, the pop-up and `friendModifier` moves. `SceneRefs.all()` lists targets back to front. The sun and moon are a target since task 1335 (`TargetRef.Celestial`: the sun shows its bliss face, section 10); clouds are not.
  - **Layers.** Every layer is drawn at 1.04 about the stage centre, as `player.css .layer` does, so positions on screen are `centre + (p - centre) * 1.04`. Parallax (`DEPTH`) is not implemented: there is no tilt input seam in the contract. The halo is drawn with plain alpha, not `screen`: in the prototype `.emit` is an isolated layer, so screen has nothing to blend with.
  - **Look.** Shadows are five tinted copies of the drawing (no blur filter, so Android and iOS match), plus the ground ellipses. The paper filter's edge wobble is not drawn. The grain is a 256 px tile built once; alpha is lower than the CSS because a tile of independent pixels reads coarser than `feTurbulence`.
  - **Not drawn / not in the contract.** Hidden friends have no reveal mechanism: FIND (1330) needs a way to show one (the prototype draws it behind the hide prop). The lantern dim (prototype `S.mem.lanternDim`) is `StoryMemory.lanternDim`, from task 1339 (section 12). Star twinkle is not animated. Sun ray spin, firefly float and the friends' breathing and blinking came with task 1335 (section 10); the firefly's glow pulse came with task 1482 (below). `StoryMemory` is the contract's class, added in `engine/StoryMemory.kt` because the engine had not landed.
  - **Comparison.** `docs/design/scene/compare_*.png` (prototype left, app right) are made by `docs/design/scene/make_compare.py` from the goldens `app/src/test/screenshots/scene_*.png`.
- **Peek, reveal, glow and pulses (task 1482, part A).** Files: `stage/SceneReveal.kt`, additions in `stage/{SceneLayout,SceneView,SceneItems,SceneLayers,SceneRefs,SceneConstants}.kt`, `help/{HelpMoment,HelpHost,CountMoment,FindMoment}.kt`, `sound/Sounds.kt`.
  - **Peek.** A hidden friend that is not in `revealed` is in `SceneLayout.peeking` and drawn by `PeekingFriendItem` in the prop layer just before its hiding prop (the first prop of a hide kind, as `revealedSpot` already used): placed by its eyes against the prop's top edge (task 2424), no shadow, not a tap target. At rest the eyes are 8 units (`PeekMotion.SINK`) under the edge, so ears, spines or the top of the head show; with `animate` true it rises 16 units 60-100% of each 2.8 s (`PeekMotion.lift`), which brings the eyes over it; goldens show it at rest. Nothing is drawn below the prop's base (`PeekingFriend.clipY`). The numbers are `eye` per friend and `peek` (eye x, edge height, cut-off height) per hiding prop in `art.js`, exported to `ArtGeometry`; `ART.peekAt` is the prototype's copy of the placement. **A new friend needs an `eye`, a new hiding prop a `peek`** (`PeekRevealTest` checks the placement for every pair; `PEEK_SHEET=all` with `PeekContactSheetTest` draws them to `build/peek-sheet.png`; `docs/design/peek-2424/sheet.png` is the short, middle and tall sheet).
  - **Reveal arc.** A revealed friend has `PlacedFriend.arcFrom` (where it was seen hiding). `Modifier.revealArc` (passed to `FriendItem` through its existing `extra` modifier) moves it over 650 ms along player.js's three keyframes (start, midpoint at 110 above the higher end, end; eased as a whole, so the path has a corner at the apex as the prototype's does), read while drawing. `animate` false lands at once. Friends are keyed by id in the friend layer. `FindMoment` shows the bubble when the arc ends (650 ms, the prototype's 300 ms is measured from a spot the friend is not yet at).
  - **Counted glow.** `HelpMoment.glowProps` (default none; `CountMoment` returns its counted props) is passed by `StoryScreen` into `SceneView(glowProps = ...)` (task 1522 removed the temporary `SceneRefs.glowSource` hook). The glow is tinted copies of the drawing at 2.5, 5.5 and 8.5 units (no blur, which Android before 12 lacks), in the prop layer and in `EmitLayer` alike (a counted star or firefly glows too).
  - **Pulses (animate true only).** Lantern and window halo scale 1 to 1.08 over 3.2 s; a dimmed lantern halo stays at alpha .3 and still. The firefly's glow goes .55 to 1 over 1.6 s: `tools/art_export/export_art.mjs` exports `prop_firefly_body` (glow-less vector) and `prop_firefly_glow` (the 20-unit glow circle at `(0, -22)`) separately, and `FireflyImage` draws `Art.fireflyGlow` at that alpha under `PaperImage(Art.fireflyBody)` as two layers (`Art.prop("firefly")` remains for frozen goldens, task 1522).
  - **Chimes.** `Sfx.CHIME_1..CHIME_6` (523, 587, 659, 784, 880, 1047 Hz) and `countChime(n)`, which plays player.js's `notes[Math.min(n, 5)]`: the first count is `CHIME_2` (587 Hz), each count one note higher, and 5 and above replay `CHIME_6`. `CHIME_1` is rendered with the set but not played. `Sfx.CHIME` stays.
  - **Goldens.** `peek_{pond_log,snowy_pile,forest_night_bush}.png`, `count_pip_lily_pads.png` (`PeekGlowScreenshotTest`); `count_two_of_three.png` and `hints_count.png` changed (glow); `find_revealed.png` changed (the bubble waits for the arc and is anchored to the landed friend). Side-by-sides: `docs/design/polish-1372/a/`.
- **Given things (task 2190).** Rules: `docs/STORY_FORMAT.md` "Given things". `engine/GivenThings.kt` has `GivenRules.stateFor(story, trail, currentPage)`, one pure function from the pages finished on the path (`TrailStep`: page id and the colour picked there) to who has what (`GivenState`: `GivenThing` list plus per-kind ground limits). `StoryEngine` keeps the trail and puts `given` in `EngineState` (`restart()` clears it; nothing is saved); `StoryScreen` and `EndScreen` pass it to `SceneView(given = ...)`. `layoutScene(scene, revealed, given)` drops ground copies beyond the limits, adds a thing dragged to a prop at that prop, and puts worn, over and held things on `PlacedFriend.worn`. `stage/GivenDrawing.kt` draws them: `FriendNecks` has the scarf's place per friend (all nine), `FriendScarf` draws the band, then the friend's own drawing again over its top edge so the chin stays in front, then the hanging end; `FriendHeldThings` draws held things and the blanket in front of the feet. The snowman keeps `snowmanStartItems` and `StoryMemory.attached`; given only takes its ground copy away. The prototype has the same rule in `prototype/src/given.js` (player, review page). Tests: `GivenRulesTest` (table), `GivenAllStoriesTest` (every path of every bundled, pilot and trial story: each help target is still on the stage), `tests/test_given.py` (the JS), goldens `given_*.png` (`GivenScreenshotTest`, sheet in `docs/design/given-things.png`).
- **Done when** each setting and time matches the prototype screens (`prototype/render.py shots`), checked with vision on Roborazzi goldens in `SceneScreenshotTest.kt`.

## 8. Card and narration (1328 CARD)
- **Card** (`card/StoryCard.kt`) lays out as the prototype's `#card`:

  ```kotlin
  @Composable fun StoryCard(text: String, highlightedWord: Int, nextVisible: Boolean, bedtime: Boolean = false,
                            onNext: () -> Unit, onSpeak: () -> Unit, onWordTap: (index: Int) -> Unit, modifier: Modifier = Modifier)
  ```

  - Text is set in Andika, and titles and buttons in Fredoka. Both fonts go in `composeResources/font/` from `prototype/fonts/`; the licences are in `docs/licenses/`.
  - The next arrow appears only after the help moment, at least 96 dp.
- **Narrator** (`narration/Narrator.kt`):

  ```kotlin
  interface Narrator { suspend fun say(text: String, rate: Float = 1f, onWord: (index: Int) -> Unit = {}); suspend fun sayWord(text: String, wordIndex: Int, rate: Float = 1f) /* default: say(wordsOf(text)[wordIndex]) */; fun stop() }
  expect fun platformNarrator(): Narrator
  ```

  - Android uses `TextToSpeech`, with `onRangeStart` giving the word index. iOS uses `AVSpeechSynthesizer`, with `willSpeakRangeOfSpeechString`. The Android context comes from a small holder that `MainActivity` sets.
  - The prototype voice is rate 0.9 and pitch 1.1, and bedtime multiplies the rate by 0.82. Map these to each platform's scale; iOS's default rate is 0.5.
  - With no voice, or with sound off, highlight words on a timer: 250 ms plus 22 ms per letter for each word, as in the prototype.
  - Tapping a word says it: `StorySession.sayWord` calls `Narrator.sayWord(line, index, rate)`; with a clip, `ClipNarrator` plays just that word's span of the line's clip (task 1395), otherwise the platform voice says the word.
- **Built (task 1328).** Files: `card/{StoryCard,Fonts}.kt`, `narration/{Narrator,WordIndex,TimerNarrator,EngineNarrator}.kt`, `androidMain/.../AndroidNarrator.kt`, `iosMain/.../IosNarrator.kt`. Decisions and gaps:
  - **Fonts.** `tools/fonts/convert_fonts.py` writes static TTFs to `composeResources/font/`: `andika_regular`, `andika_bold`, and Fredoka instances `fredoka_medium` (500), `fredoka_semibold` (600), `fredoka_bold` (700), the weights `player.css` uses. Compose loads font resources inside composition, so `andikaFontFamily()` and `fredokaFontFamily()` are `@Composable` functions, not vals.
  - **Card placement.** `StoryCard` fills the box it is given (put it in the `Stage` box) and sizes itself from that box's width: 1132 x min 128 stage units, 24 from the sides, 14 from the bottom. The box itself takes no pointer events; only the card's own words and buttons do. Pass `Modifier.offset`/`graphicsLayer` for the prototype's slide-away (`#card.away`); the card has no slide animation of its own.
  - **96 dp.** The speaker and the next arrow are drawn 72 units wide inside a touch slot of at least 96 dp. The slot's extra size comes out of the padding and gap beside it, so the text keeps the prototype's width. On a stage under about 1011 dp wide the padding and gap are used up: they stop at 0 and the text gives up the rest (task 1387; a negative padding threw and crashed every story page). The slot stays when the arrow is hidden, as in the prototype, but is not tappable then.
  - **Feedback and sound.** The signature has no `Sounds`, so the card does the visual half (buttons squash and spring back; a tapped word's pill pops) and the caller plays `Sfx.POP` in `onNext`, `onSpeak` and `onWordTap`. STORY SCREEN (1329) must do that.
  - **Narrator.** `rate` is a multiplier (`1f`, `0.82f` for bedtime). `onWord(-1)` is called once when a line ends or is stopped, to clear the highlight. A new `say` stops the previous one. To say one word, call `sayWord(text, i, rate)` (its default says `wordsOf(text)[i]`; `wordsOf` and `wordRanges` are in `WordIndex.kt`). A narrator that wraps another one (`SettingsNarrator`, `ClipNarrator`'s `inner`) must forward every `Narrator` method, `sayWord` included, or the default runs instead of the wrapped narrator's.
  - **Shape.** `EngineNarrator` (common) does the shared work over a small `VoiceEngine` (Android `TextToSpeech`, iOS `AVSpeechSynthesizer`): range offsets to word indexes, stop, a safety timeout, falling back to `TimerNarrator` when the engine is null or will not start, and a guessed 380 ms word step when an engine speaks but sends no ranges (prototype). 1362's `ClipNarrator` can sit in front of any `Narrator`: it plays the pre-rendered clip of a line (voice D, `files/voice/manifest.json`, keyed by the normalised spoken text; unknown fields ignored, an unreadable manifest or a missing clip falls back to `inner`) through `ClipPlayer` (`play(clipBytes, wordTimings, rate, onWord)`, `playSpan(clipBytes, startS, endS, rate)`, `stop()`; `AndroidClipPlayer` on MediaPlayer, `IosClipPlayer` on AVAudioPlayer). Bedtime story clips are rendered slowed and play at 1.0; `common/` clips play at `ClipNarrator.BEDTIME_COMMON_RATE` (0.85) when `say` gets a rate below 1f (tasks 1392-1395). **Clip pace (task 2235).** `Narrator.startStory(id)` (default no-op; `StorySession` calls it, `SettingsNarrator` forwards it) tells `ClipNarrator` which story plays. It looks a line up in that story's own downloaded clips (`PackStore.voiceLinesByStory`), then the bundled ones, then any other story's, and changes the speed when the clip's story has the other pace (0.85 in a bedtime story, 1/0.85 in a day story; `isBedtime(id)` comes from the repository). Word times stay in clip time.
  - **Rates.** Android `setSpeechRate(0.9 * rate)`, `setPitch(1.1)`; iOS `rate = 0.5 * 0.9 * rate`, `pitchMultiplier = 1.1`. These are mappings from the prototype, not tuned by ear on a device.
  - **Sound off.** `platformNarrator()` has no sound switch. When settings (1340) say sound is off, use `TimerNarrator()` instead.
  - **Android manifest.** `<queries>` for `TTS_SERVICE` added. `MainActivity` needed no change: it already sets `AppContext.app`, which the narrator reads.
  - **Not verified.** Nothing here ran on a real tablet or simulator: iOS is compile-checked only (`AVAudioSession` playback/spokenAudio and the delegate callbacks are untested), and Android `TextToSpeech` is tested only through its failure and fallback paths under Robolectric.
  - **Comparison.** `docs/design/card/compare_*.png` (prototype left, app right, card enlarged below) come from `docs/design/card/make_compare.py` and the goldens `app/src/test/screenshots/card_*.png`. Only real differences are in the soft shadows (stacked layers, no blur) and sub-pixel text spacing.

## 9. Help moments (1329 HELP1, then 1330-1334)
- **The interface** (`help/HelpMoment.kt`):

  ```kotlin
  interface HelpMoment {
      val spec: HelpSpec
      @Composable fun Overlay(scope: HelpScope)                 // its own drawings and gestures on the stage (count numbers, drag item, swatches, choice cards)
      fun onTap(target: TargetRef?, scope: HelpScope): Boolean   // true = consumed
      fun hintTargets(scope: HelpScope): List<TargetRef>         // where the hint finger points, in order
      suspend fun auto(scope: HelpScope)                         // do it by itself after the timeout
  }
  class HelpScope(val refs: SceneRefs, val sounds: Sounds, val narrator: Narrator, val complete: (HelpResult) -> Unit)
  data class HelpTimings(val hintMs: Long = 5_500, val autoMs: Long = 16_000)   // player.js beginHelp
  ```

- **The host** (`help/HelpHost.kt`) shows the prompt banner and says the prompt. It starts the hint timer (`Hints`) and the auto timer, which shows and says "Let's do it together!" and then calls `auto()`. On completion it shows and says `after` (fill-ins applied) and unlocks the next arrow. On choose pages it goes straight on.
- **The registry** (`help/HelpRegistry.kt`) maps each `HelpSpec` type to its moment. HELP1 writes Tap, Say and Rub, and creates `FindMoment`, `CountMoment`, `DragMoment`, `ColorMoment`, `ChooseMoment` and `Hints` as small stubs:
  - each moment stub completes on any tap on its target;
  - `ChooseMoment` picks the option tapped;
  - `ColorMoment` picks the first option;
  - `Hints` draws nothing.
  
  Every story then plays end to end from the first build. Tasks 1330-1334 replace only the stub file they own.
- **Behaviour per type** is in `player.js` `HELPS.<type>` (tap, find, count, say, rub, drag, color, choose) and `hint()`. Match it, including the sounds and the "Peekaboo!" and number bubbles.
- **Story screen** (`player/StoryScreen.kt`):

  ```kotlin
  @Composable fun StoryScreen(story: Story, kit: Kit, narrator: Narrator, sounds: Sounds, progress: ProgressStore,
                              childName: String?, timings: HelpTimings = HelpTimings(),
                              friendModifier: (String) -> Modifier = { Modifier },
                              onUnconsumedTap: (TargetRef?) -> Unit = {}, onEnd: (path: String) -> Unit)
  ```

  It drives a `StoryEngine` and lays out `Stage { SceneView; help Overlay; Hints }`, with `StoryCard` and the banner placed as in the prototype.
  - Tap routing: a scene tap goes first to the active moment; if it isn't consumed, to `onUnconsumedTap` (friend reactions, 1335). Every tap gets the bounce and pop from section 1.
  - When it ends, it records the path and the friends seen in the `ProgressStore`.
- **Until HOME lands,** HELP1 makes the placeholder titles in `App.kt` tappable so they open `StoryScreen`. That gives the "Pip playable" build.

- **Built (task 1329).** Files: `help/{HelpMoment,HelpHost,HelpFx,HelpEnv,HelpRegistry,Hints,ObservePointers}.kt`, `help/{Tap,Say,Rub}Moment.kt`, the stubs `help/{Find,Count,Drag,Color,Choose}Moment.kt`, `player/{StoryScreen,StorySession,PromptBanner}.kt`. Decisions and gaps:
  - **Moment constructors** are `XMoment(spec: HelpSpec.X, env: HelpEnv)`; the registry is `HelpRegistry.momentFor(spec, env)`. `HelpEnv(kit, bedtime, childName, fx)` carries what moments need; a task that needs more adds a defaulted field. A replacement keeps this constructor.
  - **Additions with defaults.** `HelpScope.reveal: (friendId) -> Unit = {}` (the find moment calls it; the screen keeps the set and passes it to `SceneView(revealed = ...)`). `SceneView(revealed: Set<String> = emptySet())` draws each revealed hidden friend at the free spot nearest the first hiding prop (player.js `reveal`, without the hop across; the pop-up entrance plays instead). `LocalAnimateScene` (a `CompositionLocal`, default true) lets goldens freeze the scene without changing `StoryScreen`'s signature.
  - **Host.** `HelpHost` is plain Kotlin on a `CoroutineScope` (virtual time in tests), one per page. Taps count from the moment it exists, before `start()` and while the narrator speaks. `StorySession` (internal) does everything `StoryScreen` does that isn't drawing, and the all-paths tests drive it. The `after` line is read from the engine after `helpDone`, so `{color}` is filled. The next arrow shows when the `after` line has been said.
  - **Shared drawings.** `HelpFx` (one per screen) draws bubbles, sparkles, hearts, z's, the tap ripple, and moves friends (`friendModifier` is combined with the caller's `friendModifier`). Moments call it; `Hints` and later moments can too. Moves needing friend parts (`headspin`, `flap`, `howl`, `wag`) play as a hop.
  - **Rub.** Its overlay uses `observePointers` (a `PointerInputModifierNode` that shares touches with the scene below and consumes nothing), so a drag is seen without hiding scene taps. The ring and sparkles follow player.js; at bedtime a rubbed friend gets z's (the sleepy pose is not set).
  - **Stubs.** Each completes on a tap on its target (`Find` also reveals the friend, `Color` picks the first colour, `Count` takes any prop of the kind, `Drag` the item). `ChooseMoment` shows plain cards (portrait and label on a dimmed stage). `Hints` records `shown` and `targets` and draws nothing.
  - **Gaps.** (1) `Sfx` has no per-friend voice clips; friends use `BOING`, Matt and Misha `JINGLE` (task 1336; fixed by task 1335, see section 10). (2) `SceneView` has no prop modifier and its `onTap` has no position, so a touched prop gets only the moment's sound and the ripple (the screen reads the tap position itself); only friends bounce. (3) The "too many taps and she rests" rule and the `bliss` pose are done by task 1335 (section 10). (4) The card's slide-away (`#card.away`) is not used. (5) Friends met are all non-hidden friends of the pages shown, plus hidden ones once revealed. (6) The banner wraps at 590 units, as the prototype does (`left: 50%` leaves half the stage), balanced like `text-wrap: balance`.
  - **Comparison.** `docs/design/help/compare_{banner,after}.png` (prototype left, app right, banner and card enlarged below) come from `docs/design/help/make_compare.py` and the goldens `help_*.png`. Real differences: the soft shadow under the banner is stacked layers, and the sparkle's outline is heavier.
- **Drag (task 1332, agent07 review).** `HelpMoment.hiddenProps: Set<TargetRef.Prop>` (default empty) lists props the scene must not draw right now because the moment draws them itself. `SceneView(hiddenProps = ...)` still lays them out, so their bounds stay known, and `StoryScreen` passes `host.moment.hiddenProps`. `DragMoment` hides its item while it is pressed, carried or springing back, and once it is given away. At rest the scene's copy, with its ground shadow, shows under the overlay's. Without this, a second item stayed at home while the child carried the first (golden `drag_carried`).
- **Hints and the finger (tasks 1334 + 1370).** `PR 18` (`t1334-hints`) is superseded and not merged. Files: `help/Hints.kt`, `help/StageFinger.kt`, additions in `help/HelpMoment.kt`; every moment's `auto()` changed.
  - **`HintSpot` / `hintSpots`.** `HelpMoment.hintSpots(scope): List<HintSpot>` (additive, default derived from `hintTargets` and `scope.refs` bounds; `hintTargets` stays). `HintSpot(center, size, style = GLOW | RING, done, radius)` is in stage units, ordered; `size` is the glow's size before the 70 x 60 minimum (props `w+34` x `h+34`, friends bounds x0.82 x0.86, a ring's own box). `ColorMoment` returns its swatches and `ChooseMoment` its cards as RING spots, using the same layout functions as their overlays (`swatchCenters`, `cardCenters`); `DragMoment` returns the item where it is drawn now plus the target; `CountMoment` marks counted items `done`. `Hints` draws every spot and the finger taps the first one not done.
  - **`HelpScope.finger`.** Additive, default `NoFinger` (`tap` waits `AUTO_FINGER_MS`, `path` steps the points over `ms`). `HelpFinger` has `tap(at, keep = false)`, `path(points, ms, onStep)` and `hide()`: `keep` and `hide()` are additions to the brief's two calls, so the count's finger stays between items. `StorySession` gives the scope the real `StageFinger`, the same object `Hints` draws, so there is one finger on the stage. `Hints.show` has an optional `coroutines` argument (the host passes its own) and `Hints(finger = StageFinger())`.
  - **Live vs static finger.** Live (`LocalAnimateScene` true): the finger moves in over 600 ms, from 140 right and 160 below when it was hidden, presses 170 ms, releases 140 ms, waits 500 ms, twice, then hides; a choose page gets rings and no finger. Static (`LocalAnimateScene` false, goldens): no taps; the hand is drawn still at `x + w*(low ? .5 : .34)`, `y + (low ? -h*.05 : h*.22)` of the first spot not done, rotated -62 when `y > 520`, and the glow does not pulse. The fingertip (27, 4) of the 64 x 80 hand is the point it is placed at.
  - **Goldens and gaps.** `hints_{tap,count,color,choose,drag_auto}.png`; `docs/design/hints/compare_{tap,color}.png` from `make_compare.py`. Real differences left: the prototype's friend element is about 4% larger than the app's friend bounds, so the ellipse is a little smaller; the prototype's colour pill sits in the 1.04-scaled layer (swatches 85 apart, 7 units lower), so there the still finger is turned -62 and the app's is upright.

### Reduce motion: `LocalAnimateScene`
`LocalAnimateScene` is no longer only for goldens. It is the app's one reduce-motion switch: `App()` provides `!isReduceMotionEnabled()` at its root and reads it again on each resume. **Every new animation must read it.** No second flag and no copy per screen.
- With it false nothing bounces, wiggles, slides, scales or flies. A thing appears at its end state, or fades. Friends' moves are dropped, sparks, hearts, z's and the ripple are not shown, a speech bubble stands still for its usual time, the banner only fades, a dropped item is home at once, the auto help's hand stays where it starts, and the shelf arrows jump.
- Every tap still plays its sound, gives its answer and calls the same callback, and every story can be finished. Never let an animation's end be the only way something happens.
- Time anything a child has to see or wait for with `delay`, not with an animation: with Android's animator scale at 0 every animation ends on its first frame.
- Code that runs outside composition takes the value from its composable (`SideEffect`, as `Hints`, `StageFinger` and `DragMoment` do).

## 10. Friends come alive (1335 LIFE)
`friends/FriendLife.kt` provides a `FriendLife` state holder and `Modifier.friendLife(id, life)`, which StoryScreen applies through `friendModifier`. It is wired in through `onUnconsumedTap`.
- A tap plays the friend's sound and a move from `player.js` `MOVES` (hop, bighop, hop2, jump, bob).
- Repeated taps give a bigger reaction, then the friend gets sleepy.
- Holding pets the friend, and hearts float up.
- Idle friends blink and breathe, and they doze at bedtime.

- **Built (task 1335).** Files: `friends/FriendLife.kt`, `stage/{FriendLook,HoldDetector}.kt`, additions in `stage/{SceneView,SceneItems,SceneLayers,SceneParts,SceneConstants,SceneRefs}.kt`, `art/Art.kt`, `help/{HelpFx,HelpEnv,RubMoment,DragMoment,HelpMoment}.kt`, `player/{StoryScreen,StorySession}.kt`, `App.kt`, `tools/art_export/export_art.mjs`, `tools/sfx/render_sfx.py`. Decisions and gaps:
  - **Wiring.** `App.kt` makes `FriendLife()` per story screen and passes `friendModifier = { Modifier.friendLife(it, life) }`, `onUnconsumedTap = life::onTap` and the new `StoryScreen(life = life)`. `life` (default null, so nothing else changes) is what the screen binds (`LifeStage`: refs of the current page, `HelpFx`, sounds, kit, the session's scope), runs the idle clock for (`life.RunIdle(LocalAnimateScene.current)`), asks for each friend's pose, and tells about a held press. `HelpFx.life` is set by the session; `HelpFx.pose(friend, pose, ms?)`, `bliss(friend, ms)` and `rubbed(friend, bedtime)` reach it (no-ops without it). `newPage()` clears every pose, rest and tap count.
  - **Tap.** `FriendLife.onTap(target)`: the friend's voice, its kit word in a bubble, the move `moves[tapCount % size]` of `ART.FRIENDS[id].moves`, and 5 sparkles for Matt and Misha. Taps count per friend over 8 s; the sixth makes it rest: sleepy pose 2.6 s, z's, `PURR`, and no voice; taps while it rests only show z's. A help moment's own `react` never counts. `HelpFx.move` now replaces a move still running on the same friend (the squash every tap gives would otherwise fight the real move).
  - **Moves.** `waddle` is player.js's rotation sequence. The part-based moves are **approximated with a whole-friend transform**, because the art is one drawing per pose with no head, wings or tail to move: `flap` hops while widening and narrowing, `headspin` turns the whole friend about its upright axis once (scaleX 1, 0, -1, 0, 1) with a hop, `howl` leans back and holds it for 1.1 s, `wag` sways quickly with a small rise.
  - **Hold.** `HoldDetector` (pure, virtual-time tested): 520 ms with under 14 units of travel in all. `SceneView(onHold = ...)` starts one on a press that lands on a friend; it fires while the finger is still down, and the release of a held press reports no tap (so neither the moment nor `onUnconsumedTap` sees it). Tap rules are unchanged (touch slop, 96 dp areas, taps while things move). **The petted face lasts 1.5 s from the hold even if the finger lifts sooner** (player.js clears it on release; the brief says 1.5 s).
  - **Eyes.** The art export adds `friend_<id>_bliss` (the `.eh` happy eyes, no `.eo`, `.es` or brows), and `friend_<id>_happy_blink` and `friend_<id>_worried_blink` (the `.eo` group squashed to scaleY .1 about its centre), 27 drawables (6 PNG for Matt and Misha, the rest vector). `Art.friendBliss`, `Art.friendBlink`. A sleepy friend does not blink. `FriendLook(pose, bliss, blink)` is what `SceneView(friendLook = ...)` takes; `FriendItem` picks the drawable.
  - **Idle** (only with `LocalAnimateScene` true; goldens stay still). Breath: `Modifier.friendLife` scales the whole friend 1.015 x 1.03 from its feet, 3.4 s, ease-in-out (whole friend, not just `.fbody`: the shadow is Compose's and the body is the drawing). Blink: the blink drawable shows between 93.5% and 97% of a 5.2 s loop (the prototype eases scaleY from 92% to 95% and back by 100%; this is one closed frame, about 0.2 s). Every friend breathes and blinks in step, as in the prototype.
  - **Poses from moments.** At bedtime, the blanket sets the friend's pose to sleepy for the page and shows z's (`DragMoment.attachBlanket`). A completed rub gives bliss for 1.3 s and, at bedtime, then the sleepy pose for the page and z's (`FriendLife.rubbed`; `RubMoment` no longer schedules its own z's).
  - **Sun and moon.** `TargetRef.Celestial` (a `data object`): `SceneRefs` tracks the sun by day and the moon at night, and `HelpEnv.touch` and `spotFor` (hint sizing) know it. A tap shows the sun's happy face for 1.5 s with 5 sparkles and `SPARKLE` (`SceneView(celestialBliss = ...)`; `sun_bliss`, `sun_disc`, `sun_disc_bliss`, `sun_rays`). The moon has no face in `art.js`, so it only sparkles. The rays turn once in 40 s and the firefly floats 8 right, 14 up every 3 s, only with `animate` true (the sun is two drawings then: rays and disc).
  - **Voices.** `Sfx.VOICE_<FRIEND>` for all nine kit friends, rendered by `render_sfx.py` from `SFX.voice` (vibrato added to its tone generator; Matt and Misha are the jingle). `friendVoice(id)` returns them, so help moments and the friends book play the real ones. `SfxResourcesTest` counts 20 clips now.
  - **Not done / gaps.** (1) `DEPTH` parallax (player.js `DEPTH`) is out of scope and still missing. (2) The firefly's `.glow` pulse (`ffpulse`) came with task 1482 (section 7). (3) Moves with parts are the whole-friend stand-ins above. (4) Blink is one closed frame, not an eased squash. (5) Friends do not breathe or blink out of step. (6) The prototype's `S.mem.lanternDim` and the dimmed lantern halo came with task 1339 (section 12).
  - **Goldens.** `life_pip_petted.png` (bliss and hearts, `pips-big-paddle` p5), `life_bo_resting.png` (sleepy and z's, `goodnight-bo` p1), `life_sun_bliss.png` (the sun's happy face with sparkles, `pips-big-paddle` p1), in `FriendLifeScreenshotTest`. `FriendLifeTouchTest` drives real touches (tap, hold, hold that moves, quick press).

## 11. Sounds (1336 SOUND)
`sound/Sounds.kt` is fixed by this contract (`interface Sounds`, `enum class Sfx`, `object NoSounds`).
- **Clips.** `tools/sfx/render_sfx.py` (stdlib `wave`/`math` only) renders the prototype's synthesised effects (`player.js` `SFX`) to `composeResources/files/sfx/<name>.wav`: short, mono, 22.05 kHz.
- **Player.** `sound/PlatformSounds.kt` declares `expect fun platformSounds(): Sounds`, with the actuals in `androidMain` (SoundPool) and `iosMain` (AVAudioPlayer). Volume is capped at 0.6, and the sound-off setting is respected.

## 12. Home, end, bedtime, settings
- **1337 HOME.** HOME owns these files:
  - `App.kt` (an `AppContainer` holding the repository, narrator, sounds, progress store and settings);
  - `nav/AppNav.kt` (state-based navigation, no library: `Home`, `Story(id)`, `End(id, path)`, `FriendsBook`, `Settings`);
  - `home/HomeScreen.kt`: today's story as a gift to open, the shelf of earlier stories, and tomorrow's silhouette, as in the prototype. Today's story comes from the daily schedule (`pack/DailySchedule.kt`, task 1959; rules in `docs/PACK_FORMAT.md` section 5).
  
  HOME also creates the `end/` and `settings/` stubs with these signatures, which END and GATE then fill:

  ```kotlin
  @Composable fun EndScreen(story: Story, path: String, pathsFound: Set<String>, allPaths: List<String>, onReadAgain: () -> Unit, onHome: () -> Unit)
  @Composable fun FriendsBook(kit: Kit, met: Set<String>, sounds: Sounds, onBack: () -> Unit)
  @Composable fun GrownUpGate(onOpen: () -> Unit)        // hold 3 s
  @Composable fun SettingsScreen(settings: AppSettings, onBack: () -> Unit)
  ```

- **Built (task 1337).** Files: `App.kt` (`AppContainer`, `App`), `nav/{AppNav,SystemBack,Buttons}.kt` (+ `PlatformBackHandler` actuals in `androidMain`/`iosMain`), `home/{HomeScreen,HomeModel,BounceTap}.kt`, and the stubs `end/{EndScreen,FriendsBook}.kt`, `settings/{GrownUpGate,SettingsScreen,AppSettings}.kt` with exactly the signatures above. Decisions and gaps:
  - **Container.** `AppContainer(repository, settings, progress, clock, narratorFactory, soundsFactory)`; `AppContainer.shared` lives as long as the process, so progress survives a rotation. The narrator and sounds are `lazy`, so goldens never touch the Android context. Swap points are commented in `App.kt`: 1340 replaces `settings` and `progress`, 1362 replaces `narratorFactory`.
  - **Navigation.** `AppNav` holds one `Destination` (`Home`, `Story(id)`, `End(id, path)`, `FriendsBook`, `Settings`) and is saved with `rememberSaveable` as a string. `back()` goes Home from anywhere and does nothing on Home (the press is swallowed, not passed to the system). Compose Multiplatform's `BackHandler` is in `ui-backhandler`, which the project does not depend on, so `PlatformBackHandler` is an `expect` with activity-compose's on Android and nothing on iOS. Leaving a story silences the narrator.
  - **Home.** Today's story comes from the schedule: `DailySchedule` (one object, state `unlocked`/`lastDay`/`replay` in the settings DataStore) counts the local day on every `view()`, which runs at app start, on resume and whenever Home is shown, and also gives the unlocked count to `PackUpdater` and `ContentRepository`. `pack/ScheduleRules.kt` ports `tools/pack_schedule.py`; `planHome` turns the schedule and the stories on the device into today's gift (the newest unlocked installed story when today's is not installed), the shelf (every other unlocked story in schedule order, plus stories played before the schedule existed and bundled stories no index lists, i.e. the family story until task 1974) and tomorrow's silhouette (the next story's `teaser_friend`, else a friend from its cast). The schedule order is the applied index, or the bundled ids sorted. No streak and no "missed" text. (`DayClock` is injectable, the real one counts the tablet's local days through `localUtcOffsetSeconds()`, an expect/actual on `java.util.TimeZone` and `NSTimeZone` added in review, so the gift changes at local midnight and not at 7 pm in New York; on iOS it also adds the whole days of an optional `KS_DAY_SHIFT` environment variable, a test hook for simulator walks: `SIMCTL_CHILD_KS_DAY_SHIFT=2 xcrun simctl launch` opens the story of two days ahead, task 1541; Android walks set the emulator's date instead). The silhouette falls back to the prototype's `tomorrowFriend` only when nothing else is known. Bedtime and family books use the prototype's purple and teal covers and their tags (that is all the "night look" the prototype has on the shelf). The title reads "Giggle Hollow", not the prototype's "Pop-Up Pals". The prototype's lock is only in the story HUD, which is hidden on Home, so Home has a corner `GrownUpGate` (hold 3 s) that opens Settings. `HomeScreen(animate = false)` freezes the title, the gift's wiggle and the lid for goldens. Every button uses `Modifier.bounceTap` (96 dp minimum, press shrink, tap bounce, `Sfx.POP`); a second tap on the gift while it unwraps only bounces and pops.
  - **`AppSettings`** is a plain in-memory holder (`childName = "Aditi"`, `soundOn = true`, both Compose state). 1340 replaces it with DataStore and keeps the property names.
  - **Gaps.** (1) `EndScreen` and `SettingsScreen` take no `Sounds`, so their buttons bounce but play no `POP` (the signatures are fixed here); 1338 and 1340 need a `sounds` parameter. (2) `AppSettings.soundOn` is not wired to anything: `platformSounds()` does not read it. (3) Fixed in review: the day is now the local day (platform UTC-offset hook, `HomeModelTest`). (4) The shelf is one row, centred, with no scrolling; it holds about 5 books. (5) There is no "tomorrow's story" yet, only a friend's silhouette, as in the prototype. (6) The prototype's `index.html` is not built; `prototype/dist/player.html` is the page with the home screen (`?screen=home&shot=1`).
  - **Goldens.** `home_gift.png` (empty shelf), `home_shelf.png` (two stories read) and `home_end.png` are in `app/src/test/screenshots/`; `docs/design/home/compare_{gift,shelf}.png` (prototype left, app right) come from `docs/design/home/make_compare.py`. Real differences: the title, and soft shadows done as stacked rounded rectangles. The 1329 placeholder test and golden (`PlaceholderScreenshotTest`, `placeholder_tablet_landscape.png`) are removed, as Home replaced that screen.

- **1338 END** fills the end screen and the Animal Friends book: paths found as dots, read again, home, and the friends she has met (tap one to hear it).
- **Built (task 1338).** Files: `end/{EndScreen,FriendsBook}.kt`, additive `EndRoute` arguments in `App.kt`, `shared/src/commonTest/.../end/EndModelTest.kt`, `app/src/test/.../End{Tap,Screenshot}Test.kt`. Decisions and gaps:
  - **Signatures.** Kept the 6-arg `EndScreen` and 4-arg `FriendsBook` signatures and added defaulted parameters to `EndScreen`: `sounds: Sounds = NoSounds`, `childName: String = ""`, `bedtime: Boolean = story.mode == StoryMode.BEDTIME`, `kit: Kit? = null` (so the bedtime title resolves `kit.friends[first].name`, falling back to capitalised id), and `animate: Boolean = true`. `App.kt` passes `container.sounds`, `container.settings.childName`, `story.mode == StoryMode.BEDTIME` and `library.kit`.
  - **EndScreen.** Plays `Sfx.YAY` once on appearance, traces `path` to render the ending page's frozen `SceneView` behind the `#end` scrim (falling back to a solid dark backdrop if a test story has an unmapped setting), shows the day/bedtime/family title, up to 4 cast friends in pop-up paper art (first friend `Pose.SLEEPY` at bedtime), paw dots for `allPaths`, `96 dp`-minimum "Read again" and "Home" buttons (`Sfx.POP` + bounce), and tomorrow's silhouette card. At bedtime, dims the scrim to `rgba(6,6,22,.86)` (`0xDB060616`) over 5 s after 3.5 s (`animate = true`).
  - **FriendsBook.** Shows the `58 dp` Back button inside a `96 dp` touch slot (`Sfx.POP`), "Animal Friends" heading, and a 5-column grid in `kit.friends` order plus the dashed "New friends coming soon" cell. Friends in `met` show pop-up art and name and play `friendVoice` on tap; unmet friends show the `0.55` black silhouette with "?" and no name (silent bounce). Non-public friends show the red "Family" tag.
  - **Gaps.** (1) `HomeScreenshotTest.endStub` calls `EndScreen` directly and asserts against `home_end.png`, so replacing the `EndScreen` stub changed `home_end.png`; `home_end.png` was re-recorded so `verifyRoborazziDebug` passes. (2) When `EndScreen` renders `SceneView` for `the-snowy-surprise`, it does not receive `StoryMemory`, so carried scarf/carrot state is not shown in the dimmed backdrop (only `snowmanStartItems`). (3) `BackButton` in `nav/Buttons.kt` has no drop shadow and uses a `←` glyph rather than the prototype SVG arrow.
  - **Goldens & comparisons.** `end_pip.png`, `end_bedtime.png` (before dim), `end_friends.png` (`pip`, `bo`, `luna` met), and updated `home_end.png` in `app/src/test/screenshots/`; `docs/design/end/compare_{pip,friends}.png` from `docs/design/end/make_compare.py`.
- **1339 BED** adds `bedtime/Bedtime.kt` (night palette and a dimmed ending) and `bedtime = false` parameters in the scene, card and story screen. Bedtime is `story.mode == BEDTIME`.
- **Built (task 1339).** All story-screen `.bedtime` chrome was already built by earlier tasks; 1339 wired the **lantern dim** (`goodnight-bo` p5) across `engine/StoryMemory.kt` (`lanternDim: Boolean = false`), `engine/StoryEngine.kt` (`helpDone` toggles `lanternDim` on `HelpSpec.Tap` with `target == "lantern"`), `tools/art_export/export_art.mjs` (`prop_lantern_dim.png` with `.lglass` gradient stops transformed by `brightness(0.55) saturate(0.6)`), `art/Art.kt` (`Art.lanternDim`), `stage/SceneItems.kt` (`PropItem`), `stage/SceneLayers.kt` (`Halo` for lantern props at `alpha = 0.3f`), `LanternDimTest.kt`, and `LanternScreenshotTest.kt` (golden `lantern_dim.png`).
  - **`.bedtime` rules in `player.css`:**
    - `player.css:110` (`.bedtime #banner`, `.bicon`, `.after`) -> **task 1329** in `player/PromptBanner.kt` (`bannerColors`).
    - `player.css:125-127` (`.bedtime #card`, `.text`, `.w.on`, `.speak`) -> **task 1328** in `card/StoryCard.kt` (`BedtimeColors`).
    - `player.css:148` (`.bedtime .choice`) -> **task 1333** in `help/ChooseMoment.kt` (`BedtimeCard`).
    - `player.css:211-213` (`.bedtime #end`, `#end.sleep`, `.card2`, `.theend`, `.paths`) -> **task 1338 END** (`end/EndScreen.kt`).
    - `player.css:38-39` (`.halo.dim`, `.prop.dim .lglass`) -> **task 1339** (`SceneLayers.kt`, `SceneItems.kt`, `prop_lantern_dim.png`).
  - **Gaps.** (1) `player.css:211-213` (`.bedtime #end` and its `.sleep` dim) came with task 1338, which merged after this note was first written: `EndScreen` dims to `rgba(6,6,22,.86)` 3.5 s after a bedtime story ends. (2) `bedtime/Bedtime.kt` was not created because the story-screen chrome already lived in 1328/1329/1333. (3) `Halo` in `SceneLayers.kt` (from 1327) had no `glow` pulse animation (`player.css:35, 221`), because `SceneCtx` has no `animate` flag and scaling from `ctx.time` would alter frozen goldens `scene_forest_night.png` and `scene_snowy-hill_night.png` at `FROZEN_MS = 1400L`; `Halo(..., dim = true)` sets `alpha = 0.3f` with no glow animation. The halo pulse (and the firefly's) is on polish row 1372. (4) `tools/art_export/contact_sheet.py` (review fix) renders `prop_lantern_dim`'s reference as the prototype's lantern with `.prop.dim`; its glass colours match the exported drawable exactly. The sheet step of `run.sh` still stops at task 1335's new sun art (`sun_bliss`, `sun_rays`, `sun_disc`), and `ArtContactSheetTest` renders none of 1335's 32 new items or `prop_lantern_dim`; both are on polish row 1372.
- **1340 GATE** fills the gate and settings screens and adds `settings/AppSettings.kt` (child's name, sound on or off) and `settings/PersistentProgressStore.kt`. Both use DataStore preferences, already in the catalog; on iOS the file goes in the app's documents directory. GATE swaps them into `App.kt` with additive lines.
  - **Built (task 1340).**
    - **Signatures.** `SettingsScreen(settings, onBack, sounds: Sounds = NoSounds)` is the one additive parameter. `GrownUpGate(onOpen)` is unchanged.
    - **Settings.** `AppSettings(childName, soundOn, store: DataStore<Preferences>? = null, scope: CoroutineScope? = null)` keeps both properties as Compose state. Assigning one writes to DataStore on `scope`. `suspend load()` reads the saved values and `App` calls it before Home shows. `awaitSaved()` is for tests. `childName` is always cleaned (`cleanChildName`: letters, spaces, hyphens and apostrophes only, trimmed, at most 20, empty gives "friend").
    - **Files.** `settings/PersistentStores.kt` has `createPreferencesDataStore(path, scope)` (a damaged file is replaced by an empty one), `expect settingsFilePath()` (actuals in `androidMain`: `filesDir`, and `iosMain`: Documents) and `persistentContainer()`, which `AppContainer.shared` uses. Settings and progress share one file, `giggle_hollow.preferences_pb`. `PersistentProgressStore` keeps `paths_<storyId>` and `friends_met` string sets.
    - **Sound off.** `AppContainer.sounds` and `.narrator` are now `SettingsSounds` and `SettingsNarrator`, which check `soundOn` on every call. Off means no effects, and the narrator behaves as `TimerNarrator` (the platform voice is never made). On works at once.
    - **Gate.** One animation drives the ring and the 3 s: when the ring is full, `onOpen` runs. Letting go early empties the ring. The banner shows while held and for 2 s after a release. The touch area is 96 dp, and the tag is `grown-up-gate`.
    - **Settings screen.** Name field, sound switch (a row), and a "nothing leaves the device" note. Every control is at least 96 dp, bounces and plays POP. Turning sound off is silent, as the pop is played after the change.
    - **Gaps.** (1) The grown-up gate has no non-touch way in (no keyboard or screen-reader path), which is on purpose. (2) Fixed in review: a disk error never crashes the app. Reads that fail count as empty (`readOrEmpty`), writes that fail are skipped (`editOrSkip`, so a full disk only loses that change), and a damaged file is replaced by the corruption handler. `SettingsPersistenceTest` covers a damaged file and a file that cannot be written. `TempStore.closeApp()` waits for the old DataStore to let go of its file before a test reopens it, since DataStore refuses two instances on one file. (3) Changing the name does not clear a path or friend already recorded, because those are keyed by story and friend ids, not by name. (4) Goldens: `settings_gate_hold.png`, `settings_screen.png`.
- **1341 TESTS** adds the instrumented all-paths smoke test and the emulator CI workflow.
- **Built (task 1341).**
  - **Smoke test.** `app/src/androidTest/java/com/code7/kidsstories/AllPathsSmokeTest.kt` uses `createComposeRule()` on the real device clock to play every path in `allPaths(story)` for every story in `ContentRepository().storyIds()` (12 paths across the 3 bundled stories). It composes `StoryScreen` with `QuickNarrator`, `NoSounds`, `InMemoryProgressStore()`, `childName = "Aditi"`, and `HelpTimings(hintMs = 200, autoMs = 600)`, waits for each page's card text, clicks the choice card matching the filled-in `ChooseOption.label` content description on choose pages, lets auto help finish and clicks `Next page` on other pages (again only while the old page still shows, since the hidden button ignores taps until the help is done; up to 60 s per step), and asserts `onEnd` receives the exact path played.
  - **Gradle & CI.** `gradle/libs.versions.toml` adds `androidx-test-runner`; `app/build.gradle.kts` sets `testInstrumentationRunner` and adds the `androidTestImplementation` dependencies. `.github/workflows/emulator.yml` runs `connectedDebugAndroidTest` on `ubuntu-latest` (`timeout-minutes: 45`, KVM udev rule, JDK 21) using `reactivecircus/android-emulator-runner@v2` (`api-level: 35`, `target: google_apis`, `arch: x86_64`, `profile: pixel_tablet`, `disable-animations: true`, `-no-window -gpu swiftshader_indirect -no-snapshot -noaudio -no-boot-anim`), triggered on `push` to `main` (same `paths` as `ci.yml`, plus `.github/workflows/emulator.yml`), `workflow_dispatch`, and `pull_request` touching `app/src/androidTest/**` or `.github/workflows/emulator.yml`, uploading `app/build/reports/androidTests/` and `app/build/outputs/androidTest-results/` on failure. Before the tests it sets `wm size 1280x800` and `wm density 160` (review fix): the 2-vCPU runner draws with SwiftShader, and at 2560x1600 a scene frame took about 1.3 s, so the first CI run timed out on an end page. The same 1280x800 dp at mdpi keeps the layout and draws a quarter of the pixels. The test waits up to 60 s per step (a passing run is not slowed), and it clicks Next again only while the old page still shows, so a slow page turn cannot skip a page. Jacob (2026-12-16): the emulator check stays on merges to main, not every PR.
  - **Gaps.** (1) `AllPathsSmokeTest` wraps `StoryScreen` in `CompositionLocalProvider(LocalAnimateScene provides false)` (like `StoryScreenPageChangeTest`); see section 13 for why infinite scene/hint animations still block `ComposeIdlingResource` on `createComposeRule()` even when read in the draw phase. Real-clock `HelpHost` timers, `auto()` delays, `ChooseMoment` pick hold, and `End` pause still run on the device clock. (2) Composing `StoryScreen` directly with `QuickNarrator`, `NoSounds`, and `InMemoryProgressStore()` does not exercise `HomeScreen`, `EndScreen`, `AppNav`, Android TTS, `SoundPool`, or DataStore persistence. (3) Page-change detection assumes `page.text` differs across consecutive pages, as no semantics tag exposes `page.id`. (4) `.github/workflows/emulator.yml` passed on a GitHub-hosted runner (PR 28, about 20 min) after the 1280x800 mdpi review fix, and locally on `tu_tablet35` (`android-35/google_apis/x86_64`). It runs API 35 only, where `sensorLandscape` is honoured; see task 1387 for Android 16 and later.
- **Built (task 1387, part C of 1341).**
  - **Window sizes.** `app/src/test/java/com/code7/kidsstories/WindowSizeScreenshotTest.kt` (Robolectric + Roborazzi) renders `HomeScreen` and `StoryScreen` (goodnight-bo p1, frozen: `LocalAnimateScene` false, an instant narrator, help timings of 600 s) in three windows: square `w900dp-h900dp`, half a split screen `w600dp-h900dp-port`, and wide and short `w1280dp-h480dp-land`. It asserts that the stage (`Modifier.testTag("stage")` in `Stage.kt`) is inside the window, keeps 1180:820 within 1 % and is centred, and that the card text, `Next page` and Home's three buttons are inside the window. Goldens: `window_{home,story}_{square,split,wide}.png`. Home is not letterboxed: it lays out to the window it gets.
  - **Found and fixed in review.** Every story page crashed (`IllegalArgumentException: Padding must be non-negative` in `StoryCard`) when the stage was under about 1011 dp wide, because the 96 dp touch slots needed more than the card's side padding. That covers a phone in landscape, split screen, a larger display size, and any Android 16+ tablet held upright: the app targets API 37, and from API 36 Android ignores `screenOrientation` (and `resizeableActivity`) on displays of sw600dp and up, with no opt-out at API 37. iPads are safe while `UIRequiresFullScreen` is honoured (deprecated in iPadOS 26). The padding and gap now stop at 0 (section 8, 96 dp); the test fails without that.

## 13. Gate and finish (every task)
Run from the repo root, in the foreground:

```
./gradlew --no-daemon --max-workers=3 -Dorg.gradle.jvmargs=-Xmx3g assembleDebug lintDebug ktlintCheck detekt testDebugUnitTest :shared:testAndroidHostTest verifyRoborazziDebug :shared:compileKotlinIosSimulatorArm64 :shared:compileTestKotlinIosSimulatorArm64
```

- Run `ktlintFormat` first. `:shared:compileKotlinIosSimulatorArm64` and `:shared:compileTestKotlinIosSimulatorArm64` work on Linux. They catch JVM-only APIs (`String.format`, `java.*`, `System.*`) in `commonMain` and `commonTest`, which CI's ios job (iOS tests on the Mac) would otherwise fail on after the PR is open (task 1326).
- When a golden changes on purpose, record it with `recordRoborazziDebug`, look at it, and name it in the commit.
- Branch `t<task>-<slug>` off origin/main. Commit with "(task <id>)" in the title, push, open a PR, and don't merge.
- Never run `agent-task` on your tracked row.
- Also run `python3 -m pytest tests`, and after `assembleDebug` run `python3 -I tools/check_private_names.py app/build/outputs/apk/debug/*.apk` (task 1984).
- Start the final summary with what you did not do or did differently, and any gaps in this contract.
- **Why `AllPathsSmokeTest` keeps `LocalAnimateScene provides false` (task 1522):** Even though `Hints.Overlay` (`rememberPulse()`), `ChooseMoment` (`rememberCardBobY()`), and `SceneParts.rememberSceneClocks` read their animated values in the draw phase (`graphicsLayer` / `Canvas`), `ComposeIdlingResource.checkRecompositionBusy()` still checks `hadAwaitersOnMainClock` (`TestMonotonicFrameClock.hasAwaiters`). With `createComposeRule()`'s default `mainClock.autoAdvance = true`, `isIdleNow()` pumps `advanceTimeByFrame()` up to 100 times whenever `checkRecompositionBusy()` is true; any infinite frame loop (`SceneParts.rememberSceneClocks`'s `withFrameMillis` loop, `FriendLife.RunIdle`, and Compose's `rememberInfiniteTransition()` in `Hints.Overlay` and `ChooseMoment`) immediately re-registers a frame awaiter on `TestMonotonicFrameClock`, keeping `isIdleNow()` false forever. A test clock for `rememberSceneClocks` alone would not unblock it because `Hints.Overlay` (active after `hintMs = 200 ms`) and `ChooseMoment` use `rememberInfiniteTransition()`, which is bound to `MonotonicFrameClock`. Setting `mainClock.autoAdvance = false` freezes `TestMonotonicFrameClock` for `Animatable`s and `withFrameMillis`/`withFrameNanos` polls unless manually pumped, which decouples frame time from `AndroidUiDispatcher.Main`'s real-clock `HelpHost` timers and forces continuous SwiftShader scene draws across all 12 paths on the 2-vCPU CI emulator.

## 14. Store version: no family content, no default name (task 1984)
What the built app holds and shows, and how that is checked.
- **Bundled content.** Two stories (`goodnight-bo`, `pips-big-paddle`), the kit, the shared narration line and their clips. The family story, every clip that said a child's name, and the child-name default are not in the app. The family pack brings them (`docs/PACK_FORMAT.md`); the family pack's builder keeps them in a private place and git history still has the removed files (the commit before the one that made this change).
- **The child's name.** `AppSettings.childName` starts as "friend" (`ChildNameRules.FALLBACK`); a cleared name is "friend" too. Only family stories may say it, so the app never asks for it: the field shows in Settings only while a family story is installed (`Library.usesChildName`). A name saved by an older build is kept. An old install that never saved one said the old default; it now says "friend" until the name is typed in. `ClipNarratorManifestTest` checks that every bundled line, with `{child}` as "friend", has a clip.
- **Matt and Misha.** Their art, sounds and kit entries stay (a family pack that uses them is refused without them). `Library.of(kit, stories)` leaves out of the kit the friends whose `packs` lack `public` unless an installed story's cast uses them, so the Animal Friends book, its count of places, the silhouettes and the pickers show them only while a family pack that uses them is installed and hide them again when it is removed. The importer and updater still validate against the full kit. **Ids stay `matt` and `misha`** (renaming would touch art, sounds, packs and family stories for no gain); the scan allows those two words as ids (lower case or ALL CAPS) and rejects the same words written as names. The bundled `kit.json` has an empty `name` for family-only friends (the Gradle copy blanks it; `kit/kit.json` itself is unchanged for tools); `KitFriend.displayName(id)` shows the id with a capital when the name is empty.
- **Check.** `tools/check_private_names.py` scans an APK, AAB, IPA, folder or file (zip entries, nested zips, gzip, UTF-8 and UTF-16) against SHA-256 hashes of lower-case words and phrases (the list is not a list of names). CI runs it on the debug APK; the Android release workflow on the AAB (twice: after the build and before the Play upload); the iOS release script on the IPA before `altool`. It prints the entry and the first 12 characters of the hash, never the word.
- **Tests use an invented story.** `tests/fixtures/stories/snow-fixture.json` (copied as `SnowFixture` in `commonTest`, equality tested) keeps what only the removed story had: the snowy hill, day and night, bell/carrot/scarf/gift/snow pile/snowman props, a friend hiding in a pile, a colour moment on a prop, a rub on a friend and on a prop, and `{child}` lines. It is never bundled.

## 15. Large system text (task 2809)
Every text on Home, the story screen (card, prompt banner, help moments' words) and the end screen follows the system's text size through one helper, `text/LargeText.kt` (`largeText`, `textScale`). A new label on these screens uses it too.
- **The size.** The default size times the system's scale, at most 200 % (iOS goes higher), then one step smaller until no word is split and the label fits its room. It is never smaller than at 100 %. A label that does not fit even then gets more room; it is never cut.
- **Why one helper.** `Text`'s own auto-size takes the smallest step from the caller, and on a phone the smallest and the default were the same value, so nothing could shrink; it also does not keep words whole. A copy per screen drifts.
- **Default size.** While `LargeText.enlarged` is false a caller passes exactly what it passed before the helper (a `Text` keeps the theme's line height and letter spacing), so the default look and its goldens do not move.
- **More room.** With enlarged text: books are wider and taller (tag inside the book, the portrait takes what is left), Home's labels and both end cards are wider, the banner may be wider, and the story card scrolls and brings the word being read into view.
- **The card's height** stops 143 stage units above the stage's bottom (top at 663 of 820), under every drawing a help moment needs touched. A new scene with a lower target must be checked against this.
- **Pictures keep their size:** the "?" on tomorrow's friend and the sleepy "z".
- **Testing.** `LargeTextTest`. Android 14 and later (and Compose's tables) enlarge big text less than small text; above 200 % they scale evenly, so the tests use 2.05 for what iOS does at 200 %.
