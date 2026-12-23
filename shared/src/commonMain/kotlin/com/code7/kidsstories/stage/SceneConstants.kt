package com.code7.kidsstories.stage

/**
 * Numbers for the scene that are not in `ArtGeometry` (the export only covers `art.js`). Each one names the
 * prototype line it was read from, so a change in the prototype can be followed here.
 */
internal object SceneConstants {
    /** player.css:22 `.layer{transform:scale(1.04)}`: every scene layer is drawn 4% larger, about the stage centre. */
    const val LAYER_SCALE = 1.04f

    /** player.js:184-187 `renderScene`: sky gradient is `linear-gradient(top, bottom 60%)`. */
    const val SKY_BOTTOM_STOP = 0.6f

    /** A cloud: centre, scale of the 160 x 100 drawing, and drift duration in seconds (player.js:185). */
    class CloudSpec(
        val x: Float,
        val y: Float,
        val scale: Float,
        val driftSeconds: Float,
    )

    /** player.js:185, only on settings with `clouds` and only by day. */
    val CLOUDS = listOf(CloudSpec(470f, 186f, 0.85f, 64f), CloudSpec(770f, 262f, 0.6f, 80f))

    /** player.css:29,218 `.cloud` / `@keyframes drift`: translateX from -50 to 60 units, alternating, ease-in-out. */
    const val CLOUD_DRIFT_FROM = -50f
    const val CLOUD_DRIFT_TO = 60f
    const val CLOUD_BASE_W = 160f
    const val CLOUD_BASE_H = 100f

    /** player.js:195 twinkles at night: 28 dots at ((i*137+40) % 1180, 16 + (i*71) % 300), 4 units across. */
    const val TWINKLE_COUNT = 28
    const val TWINKLE_X_MUL = 137
    const val TWINKLE_X_ADD = 40
    const val TWINKLE_Y_ADD = 16
    const val TWINKLE_Y_MUL = 71
    const val TWINKLE_Y_MOD = 300
    const val TWINKLE_SIZE = 4f

    /** player.css:30,219 `.twinkle` and `@keyframes tw`: 2.8 s, opacity .25 to 1, delay (i % 7) * .4 s. */
    const val TWINKLE_SECONDS = 2.8f
    const val TWINKLE_MIN_ALPHA = 0.25f
    const val TWINKLE_DELAY_STEP = 0.4f
    const val TWINKLE_DELAY_MOD = 7

    /** player.js:197-198 snow: 34 flakes falling over 7-12 s, 5-11 units across, opacity .9 (player.css:31,220). */
    const val FLAKE_COUNT = 34
    const val FLAKE_ALPHA = 0.9f
    const val FLAKE_TOP = -12f
    const val FLAKE_MID_DX = 18f
    const val FLAKE_MID_DY = 430f
    const val FLAKE_END_DX = -6f
    const val FLAKE_END_DY = 860f

    /** player.css:33-34 `.tint.t-night` and `.t-sunset`: RGBA multiplied over everything below the emit layer. */
    const val TINT_NIGHT = 0x80181E60L
    const val TINT_SUNSET = 0x26FF8046L

    /** player.css:35-36 `.halo`: 230 unit circle, screen-blended radial gradient; shown when it is not day. */
    const val HALO_SIZE = 230f
    const val HALO_LANTERN_RISE = 48f // player.js:232: the lantern halo sits 48 units above the lantern's foot
    const val HALO_STOP_MID = 0.42f
    const val HALO_STOP_END = 0.7f
    const val HALO_INNER = 0xCCFFE496L // rgba(255,228,150,.8)
    const val HALO_MID = 0x4DFFC861L // rgba(255,200,97,.3)
    const val HALO_OUTER = 0x00FFC861L // rgba(255,200,97,0)

    /** player.css:71 `[data-time=night] .friend .fpop{filter:brightness(.9) saturate(.92)}`. */
    const val NIGHT_FRIEND_BRIGHTNESS = 0.9f
    const val NIGHT_FRIEND_SATURATION = 0.92f

    /**
     * player.css:51-52 and player.js:face(): a friend that faces left is mirrored left of x=560, right-facing right
     * of 620.
     */
    const val FACE_SPLIT_LEFT = 560f
    const val FACE_SPLIT_RIGHT = 620f

    /** player.js draws a hiding friend this far right of its hiding prop (`x + 10`); `reveal` measures from there. */
    const val HIDDEN_DX = 10f

    /**
     * player.css:67-68 `.in-water`: bottom 15% clipped, a white ripple ring (8% side inset, 8% up, 22 high, 5
     * thick).
     */
    const val WATER_CLIP_BOTTOM = 0.15f
    const val RIPPLE_INSET = 0.08f
    const val RIPPLE_HEIGHT = 22f
    const val RIPPLE_STROKE = 5f
    const val RIPPLE_ALPHA = 0.75f

    /** art.js:184 friend ground shadow: ellipse rx 60, ry 9 at (0, -1) in friend view-box units, #2B1E10 at .16. */
    const val FRIEND_SHADOW_RX = 60f
    const val FRIEND_SHADOW_RY = 9f
    const val FRIEND_SHADOW_ALPHA = 0.16f

    /** art.js:226 prop ground shadow (zones ground and front): rx = w * .42, ry = max(4, w * .06), at .15. */
    const val PROP_SHADOW_RX = 0.42f
    const val PROP_SHADOW_RY = 0.06f
    const val PROP_SHADOW_MIN_RY = 4f
    const val PROP_SHADOW_ALPHA = 0.15f

    /** The strip the front grass fills, as `export_art.mjs` GRASS_TOP cuts it. */
    const val GRASS_TOP = 750f
    const val GRASS_H = 70f

    /**
     * On snow the ground shadows are stronger, a little wider and a cool blue-grey, so white Bo, the snowman and the
     * snow pile stand out (task 1966; note N642).
     */
    const val SNOW_SHADOW_COLOR = 0xFF2E3F63L
    const val SNOW_FRIEND_SHADOW_ALPHA = 0.34f
    const val SNOW_FRIEND_SHADOW_RX = 66f
    const val SNOW_FRIEND_SHADOW_RY = 11f
    const val SNOW_PROP_SHADOW_ALPHA = 0.30f
    const val SNOW_PROP_SHADOW_RX = 0.50f

    /**
     * player.css:239-240 pop-up: .75 s, delays far 0, mid .08, props .18, friends .28 s, starting at
     * rotateX(-78deg).
     */
    const val POP_MS = 750f
    const val POP_START_DEG = -78f
    const val POP_CAMERA = 1100f // perspective(1100px)
    const val POP_DELAY_FAR = 0f
    const val POP_DELAY_MID = 80f
    const val POP_DELAY_PROPS = 180f
    const val POP_DELAY_FRIENDS = 280f
    const val POP_OPACITY_AT = 0.6f // opacity reaches 1 at 60% of the keyframes

    const val POP_TOTAL_MS = POP_DELAY_FRIENDS + POP_MS

    /**
     * Order values for hit ties: props in the prop layer, then props in the emit layer, then friends, each in draw
     * order.
     */
    const val ORDER_EMIT = 1_000
    const val ORDER_FRIENDS = 2_000

    /** The sun or moon sits behind everything, so anything else wins a tie. */
    const val ORDER_CELESTIAL = -1

    /** player.css `.rays` spin: one turn in 40 s. `float` on a firefly: 3 s, 8 right and 14 up at the middle. */
    const val SUN_SPIN_MS = 40_000f
    const val FIREFLY_FLOAT_MS = 3_000f
    const val FIREFLY_DX = 8f
    const val FIREFLY_DY = -14f

    /**
     * player.css `.glow` on a firefly: `ffpulse` 1.6 s, opacity .55 to 1 and back.
     * `.halo`: `glow` 3.2 s, scale 1 to 1.08.
     */
    const val FIREFLY_PULSE_MS = 1_600f
    const val FIREFLY_PULSE_MIN = 0.55f
    const val HALO_PULSE_MS = 3_200f
    const val HALO_PULSE_SCALE = 1.08f

    /** Tinted copies per ring in a counted prop's glow. */
    const val GLOW_DIRECTIONS = 10

    /** Where the frozen clock stands for goldens and `animate = false`. */
    const val FROZEN_MS = 1400L

    /**
     * Section 1 rule 1: every target is at least this many dp across; the drawing is also grown by HIT_MARGIN each
     * side.
     */
    const val HIT_MIN_DP = 96f
    const val HIT_MARGIN = 24f
}
