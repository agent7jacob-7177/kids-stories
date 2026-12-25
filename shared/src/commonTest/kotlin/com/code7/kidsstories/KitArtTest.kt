package com.code7.kidsstories

import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.help.friendVoice
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.stage.FriendNecks
import com.code7.kidsstories.stage.HIDE_KINDS
import com.code7.kidsstories.stage.tintFor
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** The kit and what the app holds for it in code stay in step (task 1968). */
class KitArtTest : PlatformTestBase() {
    @Test
    fun everyKitItemHasItsArtSpotsAndTimes() =
        runTest {
            val kit = ContentRepository().kit()
            assertEquals(kit.friends.keys, ArtGeometry.FRIENDS.keys)
            assertEquals(kit.props.keys, ArtGeometry.PROPS.keys)
            assertEquals(kit.settings.keys, ArtGeometry.SETTINGS.keys)
            for ((id, setting) in kit.settings) {
                val geo = ArtGeometry.SETTINGS.getValue(id)
                assertEquals(setting.spots.toSet(), geo.spots.keys, id)
                assertEquals(setting.times.toSet(), geo.sky.keys, id)
            }
        }

    @Test
    fun everyFriendHasItsOwnVoiceAndAScarfRow() =
        runTest {
            val kit = ContentRepository().kit()
            for (id in kit.friends.keys) assertNotEquals(Sfx.BOING, friendVoice(id), id)
            assertEquals(kit.friends.keys, FriendNecks.ALL.keys)
        }

    @Test
    fun everyHidingPropHidesAFriend() =
        runTest {
            val kit = ContentRepository().kit()
            assertEquals(kit.props.filterValues { it.hide }.keys, HIDE_KINDS)
        }

    @Test
    fun indoorsHasNoNightWash() {
        assertNull(tintFor("night", ArtGeometry.SETTINGS.getValue("burrow").indoors))
    }
}
