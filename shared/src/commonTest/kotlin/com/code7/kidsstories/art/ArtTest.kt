package com.code7.kidsstories.art

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Pose
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ArtTest : PlatformTestBase() {
    private val repository = ContentRepository()

    @Test
    fun everyFriendInEveryPoseResolves() =
        runTest {
            val kit = repository.kit()
            assertEquals(kit.friends.keys, ArtGeometry.FRIENDS.keys)
            for (id in kit.friends.keys) {
                for (pose in Pose.entries) assertNotNull(Art.friend(id, pose), "$id $pose")
                assertNotNull(Art.portrait(id), "$id portrait")
            }
        }

    @Test
    fun everyPropAndColourResolves() =
        runTest {
            val kit = repository.kit()
            for ((kind, prop) in kit.props) {
                assertNotNull(Art.prop(kind), kind)
                assertEquals(prop.colorable, ArtGeometry.PROPS.getValue(kind).colorable, kind)
                if (prop.colorable) {
                    for (color in kit.colors) assertNotNull(Art.prop(kind, color), "$kind $color")
                }
            }
            assertEquals(kit.colors.toSet(), ArtGeometry.PAINT.keys)
        }

    @Test
    fun snowmanNoseAndScarfResolve() =
        runTest {
            assertNotNull(Art.snowmanNose)
            assertNotNull(Art.snowmanScarf())
            for (color in repository.kit().colors) assertNotNull(Art.snowmanScarf(color), color)
            assertTrue(
                assertFailsWith<IllegalArgumentException> { Art.snowmanScarf("teal") }.message!!.contains("teal"),
            )
        }

    @Test
    fun everySettingTimeAndLayerResolves() =
        runTest {
            val kit = repository.kit()
            for ((id, setting) in kit.settings) {
                for (time in setting.times) {
                    for (layer in SettingLayer.entries) {
                        assertNotNull(
                            Art.settingLayer(id, time, layer),
                            "$id $time $layer",
                        )
                    }
                }
                assertTrue(
                    ArtGeometry.SETTINGS
                        .getValue(id)
                        .spots.keys
                        .containsAll(setting.spots),
                    id,
                )
            }
        }

    @Test
    fun skyAndCelestialBodiesResolve() {
        assertNotNull(Art.sun)
        assertNotNull(Art.moon)
        assertNotNull(Art.cloud)
        assertNotNull(Art.hand)
        assertNotNull(Art.fireflyBody)
        assertNotNull(Art.fireflyGlow)
        assertNull(Art.settingLayer("pond", "night", SettingLayer.FAR))
    }

    @Test
    fun unknownIdsThrowNamingTheId() {
        assertTrue(
            assertFailsWith<IllegalArgumentException> { Art.friend("dragon", Pose.HAPPY) }.message!!.contains("dragon"),
        )
        assertTrue(assertFailsWith<IllegalArgumentException> { Art.portrait("dragon") }.message!!.contains("dragon"))
        assertTrue(assertFailsWith<IllegalArgumentException> { Art.prop("spoon") }.message!!.contains("spoon"))
        assertTrue(assertFailsWith<IllegalArgumentException> { Art.prop("flower", "teal") }.message!!.contains("teal"))
        assertTrue(
            assertFailsWith<IllegalArgumentException> { Art.settingLayer("moon-base", "day", SettingLayer.FAR) }
                .message!!
                .contains("moon-base"),
        )
    }
}
