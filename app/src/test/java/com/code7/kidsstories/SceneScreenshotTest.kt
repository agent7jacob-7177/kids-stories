package com.code7.kidsstories

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.engine.StoryMemory
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.SceneView
import com.code7.kidsstories.stage.Stage
import com.code7.kidsstories.stage.snowmanStartItems
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * One golden per setting and time in kit.json, each a real page of a bundled story, plus one with story memory applied.
 * The cloud drift, twinkles, snow and the pop-up entrance are frozen (`animate = false`). docs/design/scene/ has each
 * golden next to the prototype's own shot of the same page.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class SceneScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val repository = ContentRepository()

    /**
     * setting, time -> story id, page id. Every pair in the kit must appear; [everyKitSettingAndTimeHasAGolden]
     * checks.
     */
    private val pages =
        mapOf(
            ("pond" to "day") to ("pips-big-paddle" to "p1"),
            ("pond" to "sunset") to ("pips-big-paddle" to "p7a"),
            ("forest" to "sunset") to ("goodnight-bo" to "p1"),
            ("forest" to "night") to ("goodnight-bo" to "p5"),
            ("snowy-hill" to "day") to (TestStories.SNOW_ID to "p1"),
            ("snowy-hill" to "night") to (TestStories.SNOW_ID to "p9a"),
            ("cove" to "day") to ("cove-fixture" to "p2"),
            ("cove" to "sunset") to ("cove-fixture" to "p7"),
            ("burrow" to "night") to ("burrow-fixture" to "p3"),
            ("orchard" to "day") to ("orchard-fixture" to "p2"),
            ("orchard" to "sunset") to ("orchard-fixture" to "p6"),
            ("meadow" to "day") to ("meadow-fixture" to "p5"),
            ("puddles" to "day") to ("puddles-fixture" to "p2"),
            ("puddles" to "sunset") to ("puddles-fixture" to "p6"),
        )

    private fun golden(
        name: String,
        story: Story,
        scene: Scene,
        memory: StoryMemory,
        snowmanItems: Set<String>,
    ) {
        rule.setContent {
            Stage {
                SceneView(
                    scene,
                    memory,
                    SceneRefs(),
                    modifier = Modifier.fillMaxSize(),
                    animate = false,
                    snowmanItems = snowmanItems,
                )
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/scene_$name.png")
        check(story.setting == scene.setting)
    }

    private fun page(
        storyId: String,
        pageId: String,
    ): Pair<Story, Scene> {
        val story = runBlocking { with(TestStories) { repository.storyOrFixture(storyId) } }
        return story to story.pages.first { it.id == pageId }.scene
    }

    private fun scene(
        setting: String,
        time: String,
        memory: StoryMemory = StoryMemory(),
    ) {
        val (storyId, pageId) = pages.getValue(setting to time)
        val (story, scene) = page(storyId, pageId)
        // The engine's memory carries items the child gave; here the night page of the snow fixture has had both.
        golden("${setting}_$time", story, scene, memory, snowmanStartItems(story))
    }

    @Test
    fun everyKitSettingAndTimeHasAGolden() {
        val kit: Kit = runBlocking { repository.kit() }
        val wanted = kit.settings.flatMap { (id, s) -> s.times.map { id to it } }.toSet()
        check(wanted == pages.keys) { "kit has $wanted but the goldens cover ${pages.keys}" }
    }

    @Test
    fun pondDay() = scene("pond", "day")

    @Test
    fun pondSunset() = scene("pond", "sunset")

    @Test
    fun forestSunset() = scene("forest", "sunset")

    @Test
    fun forestNight() = scene("forest", "night")

    @Test
    fun snowyHillDay() = scene("snowy-hill", "day")

    @Test
    fun snowyHillNight() =
        scene(
            "snowy-hill",
            "night",
            StoryMemory(attached = mapOf("snowman" to listOf("carrot", "scarf")), colors = mapOf("scarf" to "blue")),
        )

    @Test
    fun coveDay() = scene("cove", "day")

    @Test
    fun coveSunset() = scene("cove", "sunset")

    @Test
    fun burrowNight() = scene("burrow", "night")

    @Test
    fun orchardDay() = scene("orchard", "day")

    @Test
    fun orchardSunset() = scene("orchard", "sunset")

    @Test
    fun meadowDay() = scene("meadow", "day")

    @Test
    fun puddlesDay() = scene("puddles", "day")

    @Test
    fun puddlesSunset() = scene("puddles", "sunset")

    /** Memory applied: the child gave the snowman a carrot nose and a pink scarf (page 6 of the snow fixture). */
    @Test
    fun memorySnowmanWithNoseAndPinkScarf() {
        val (story, scene) = page(TestStories.SNOW_ID, "p6")
        golden(
            "memory_snowy-hill_day",
            story,
            scene,
            StoryMemory(attached = mapOf("snowman" to listOf("carrot", "scarf")), colors = mapOf("scarf" to "pink")),
            snowmanStartItems(story),
        )
    }
}
