package com.code7.kidsstories.content

import com.code7.kidsstories.PlatformTestBase
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class ContentRepositoryTest : PlatformTestBase() {
    private val repository = ContentRepository()

    @Test
    fun storyIdsComeSortedFromIndexJson() =
        runTest {
            assertEquals(
                listOf("goodnight-bo", "pips-big-paddle", "the-snowy-surprise"),
                repository.storyIds(),
            )
        }

    /**
     * The app loads the library again on every resume (task 1959). The player keys its session on the story and the
     * kit, so a second load must equal the first, or coming back to the app would restart a story half way through.
     */
    @Test
    fun loadingAgainGivesEqualStoriesAndKit() =
        runTest {
            val again = ContentRepository()
            assertEquals(repository.kit(), again.kit())
            repository.bundledIds().forEach { assertEquals(repository.story(it), again.story(it)) }
        }

    @Test
    fun kitDecodesSettingsAndMetadata() =
        runTest {
            val kit = repository.kit()
            assertEquals("0.1", kit.version)
            assertEquals(KitStage(width = 1180, height = 820), kit.stage)
            assertEquals(setOf("pond", "forest", "snowy-hill"), kit.settings.keys)
            assertEquals(
                KitSetting(
                    label = "Sunny pond",
                    times = listOf("day", "sunset"),
                    spots = listOf("left", "middle", "right", "water", "tree"),
                    notes =
                        "A meadow with a big apple tree on the left, a round pond in the middle, " +
                            "reeds and flowers around it.",
                ),
                kit.settings["pond"],
            )
            assertEquals(
                listOf("red", "orange", "yellow", "green", "blue", "purple", "pink"),
                kit.colors,
            )
            assertEquals(listOf(Pose.HAPPY, Pose.SLEEPY, Pose.WORRIED), kit.poses)
            assertEquals(
                setOf("tap", "find", "count", "say", "rub", "drag", "color", "choose"),
                kit.helpTypes.keys,
            )
            assertEquals("{child}", kit.childPlaceholder)
            assertEquals("{color}", kit.colorPlaceholder)
        }

    @Test
    fun kitDecodesPropsAndFriends() =
        runTest {
            val kit = repository.kit()
            assertEquals(21, kit.props.size)
            assertEquals(
                KitProp(
                    settings = listOf("pond", "forest"),
                    countMax = 5,
                    draggable = true,
                    colorable = true,
                    hide = false,
                    times = null,
                ),
                kit.props["flower"],
            )
            assertEquals(
                KitProp(
                    settings = listOf("forest", "pond"),
                    countMax = 5,
                    draggable = false,
                    colorable = false,
                    hide = false,
                    times = listOf("sunset", "night"),
                ),
                kit.props["firefly"],
            )
            assertEquals(
                KitProp(
                    settings = listOf("snowy-hill"),
                    countMax = 1,
                    draggable = false,
                    colorable = false,
                    hide = true,
                    times = null,
                ),
                kit.props["snow-pile"],
            )
            assertEquals(9, kit.friends.size)
            assertEquals(
                KitFriend(
                    name = "Pip",
                    animal = "duckling",
                    sound = "Quack!",
                    can = listOf("water"),
                    packs = listOf("public", "family"),
                    pronoun = "she",
                ),
                kit.friends["pip"],
            )
        }

    @Test
    fun allThreeBundledStoriesDecode() =
        runTest {
            val stories = repository.storyIds().map { repository.story(it) }
            assertEquals(listOf("goodnight-bo", "pips-big-paddle", "the-snowy-surprise"), stories.map { it.id })
            assertEquals(
                listOf("Goodnight, Bo", "Pip and the Big Pond", "The Snowy Surprise"),
                stories.map { it.title },
            )
            assertEquals(listOf(StoryMode.BEDTIME, StoryMode.DAY, StoryMode.DAY), stories.map { it.mode })
            assertEquals(listOf("public", "public", "family"), stories.map { it.pack })
            assertEquals(listOf("forest", "pond", "snowy-hill"), stories.map { it.setting })
            assertEquals(listOf(10, 11, 13), stories.map { it.pages.size })
        }

    @Test
    fun countHelpPageDecodesFieldByField() =
        runTest {
            val bo = repository.story("goodnight-bo")
            assertEquals(
                Page(
                    id = "p1",
                    scene =
                        Scene(
                            setting = "forest",
                            time = "sunset",
                            friends =
                                listOf(
                                    FriendPlacement(who = "bo", spot = "middle", pose = Pose.HAPPY),
                                    FriendPlacement(who = "olive", spot = "tree", pose = Pose.HAPPY),
                                    FriendPlacement(who = "hazel", spot = "left", pose = Pose.HAPPY),
                                ),
                            props =
                                listOf(
                                    PropPlacement(kind = "mushroom", count = 3),
                                    PropPlacement(kind = "flower", count = 1),
                                ),
                        ),
                    text = "The sun was going down, but Bo the bunny could not sleep.",
                    help =
                        HelpSpec.Count(
                            kind = "mushroom",
                            n = 3,
                            prompt = "Can you count the mushrooms?",
                            after = "One, two, three soft mushrooms.",
                        ),
                    next = "p2",
                    end = false,
                ),
                bo.page("p1"),
            )
        }

    @Test
    fun colorHelpPageDecodesFieldByField() =
        runTest {
            val bo = repository.story("goodnight-bo")
            assertEquals(
                Page(
                    id = "p2",
                    scene =
                        Scene(
                            setting = "forest",
                            time = "sunset",
                            friends =
                                listOf(
                                    FriendPlacement(who = "bo", spot = "middle", pose = Pose.WORRIED),
                                    FriendPlacement(who = "olive", spot = "tree", pose = Pose.HAPPY),
                                    FriendPlacement(who = "hazel", spot = "left", pose = Pose.HAPPY),
                                ),
                            props =
                                listOf(
                                    PropPlacement(kind = "blanket", count = 1),
                                    PropPlacement(kind = "log", count = 1),
                                ),
                        ),
                    text = "Olive brought Bo a cozy blanket.",
                    help =
                        HelpSpec.Color(
                            target = "blanket",
                            options = listOf("blue", "green", "purple"),
                            prompt = "Which color should the blanket be?",
                            after = "A soft {color} blanket for Bo. So warm!",
                        ),
                    next = "p3",
                    end = false,
                ),
                bo.page("p2"),
            )
        }

    @Test
    fun chooseHelpPageDecodesFieldByField() =
        runTest {
            val bo = repository.story("goodnight-bo")
            assertEquals(
                Page(
                    id = "p3",
                    scene =
                        Scene(
                            setting = "forest",
                            time = "sunset",
                            friends =
                                listOf(
                                    FriendPlacement(who = "bo", spot = "middle", pose = Pose.WORRIED),
                                    FriendPlacement(who = "olive", spot = "tree", pose = Pose.HAPPY),
                                    FriendPlacement(who = "hazel", spot = "left", pose = Pose.HAPPY),
                                ),
                            props =
                                listOf(
                                    PropPlacement(kind = "blanket", count = 1),
                                    PropPlacement(kind = "log", count = 1),
                                ),
                        ),
                    text = "Bo\u2019s friends want to help him feel calm.",
                    help =
                        HelpSpec.Choose(
                            options =
                                listOf(
                                    ChooseOption(who = "olive", label = "Olive the owl", next = "p4a"),
                                    ChooseOption(who = "hazel", label = "Hazel the hedgehog", next = "p4b"),
                                ),
                            prompt = "Who will help Bo relax?",
                            after = null,
                        ),
                    next = null,
                    end = false,
                ),
                bo.page("p3"),
            )
        }

    @Test
    fun rubHelpPageDecodesFieldByField() =
        runTest {
            val bo = repository.story("goodnight-bo")
            assertEquals(
                Page(
                    id = "p4a",
                    scene =
                        Scene(
                            setting = "forest",
                            time = "sunset",
                            friends =
                                listOf(
                                    FriendPlacement(who = "bo", spot = "middle", pose = Pose.HAPPY),
                                    FriendPlacement(who = "olive", spot = "tree", pose = Pose.HAPPY),
                                    FriendPlacement(who = "hazel", spot = "left", pose = Pose.HAPPY),
                                ),
                            props =
                                listOf(
                                    PropPlacement(kind = "blanket", count = 1),
                                    PropPlacement(kind = "log", count = 1),
                                ),
                        ),
                    text = "Olive says, \u201cLet\u2019s take slow, sleepy breaths.\u201d",
                    help =
                        HelpSpec.Rub(
                            target = "bo",
                            prompt = "Can you rub Bo\u2019s back gently?",
                            after = "Bo breathes in... and out. So calm.",
                        ),
                    next = "p5",
                    end = false,
                ),
                bo.page("p4a"),
            )
        }

    @Test
    fun tapHelpPageDecodesFieldByField() =
        runTest {
            val bo = repository.story("goodnight-bo")
            assertEquals(
                Page(
                    id = "p5",
                    scene =
                        Scene(
                            setting = "forest",
                            time = "night",
                            friends =
                                listOf(
                                    FriendPlacement(who = "bo", spot = "middle", pose = Pose.SLEEPY),
                                    FriendPlacement(who = "olive", spot = "tree", pose = Pose.SLEEPY),
                                    FriendPlacement(who = "hazel", spot = "left", pose = Pose.SLEEPY),
                                ),
                            props =
                                listOf(
                                    PropPlacement(kind = "lantern", count = 1),
                                    PropPlacement(kind = "blanket", count = 1),
                                ),
                        ),
                    text = "Now it is night. The lantern is too bright for sleeping.",
                    help =
                        HelpSpec.Tap(
                            target = "lantern",
                            prompt = "Can you tap the lantern to turn it down?",
                            after = "The light is soft and low now.",
                        ),
                    next = "p6",
                    end = false,
                ),
                bo.page("p5"),
            )
        }

    @Test
    fun findHelpPageDecodesFieldByField() =
        runTest {
            val bo = repository.story("goodnight-bo")
            assertEquals(
                Page(
                    id = "p6",
                    scene =
                        Scene(
                            setting = "forest",
                            time = "night",
                            friends =
                                listOf(
                                    FriendPlacement(who = "bo", spot = "middle", pose = Pose.SLEEPY),
                                    FriendPlacement(who = "olive", spot = "tree", pose = Pose.SLEEPY),
                                    FriendPlacement(who = "hazel", spot = "hidden", pose = Pose.SLEEPY),
                                ),
                            props =
                                listOf(
                                    PropPlacement(kind = "bush", count = 1),
                                    PropPlacement(kind = "blanket", count = 1),
                                    PropPlacement(kind = "lantern", count = 1),
                                    PropPlacement(kind = "flower", count = 1),
                                ),
                        ),
                    text =
                        "Hazel is playing a sleepy game of hide-and-seek. " +
                            "Hush, little Bo, the stars shine bright.",
                    help =
                        HelpSpec.Find(
                            target = "hazel",
                            hideIn = "bush",
                            prompt = "Can you find Hazel?",
                            after = "Peekaboo! Hazel gives a sleepy smile.",
                        ),
                    next = "p7",
                    end = false,
                ),
                bo.page("p6"),
            )
        }

    @Test
    fun sayHelpPageDecodesFieldByField() =
        runTest {
            val pip = repository.story("pips-big-paddle")
            assertEquals(
                Page(
                    id = "p4b",
                    scene =
                        Scene(
                            setting = "pond",
                            time = "day",
                            friends =
                                listOf(
                                    FriendPlacement(who = "pip", spot = "left", pose = Pose.HAPPY),
                                    FriendPlacement(who = "tully", spot = "middle", pose = Pose.HAPPY),
                                ),
                            props =
                                listOf(
                                    PropPlacement(kind = "lily-pad", count = 3),
                                    PropPlacement(kind = "stone", count = 2),
                                    PropPlacement(kind = "apple", count = 2),
                                ),
                        ),
                    text = "Tully the turtle swims up slowly. Then he says...",
                    help =
                        HelpSpec.Say(
                            target = "tully",
                            line = "Blub-blub!",
                            prompt = "Can you tap Tully to hear his sound?",
                            after = "Blub-blub! Tully gives Pip a ride on his shell.",
                        ),
                    next = "p5",
                    end = false,
                ),
                pip.page("p4b"),
            )
        }

    @Test
    fun dragHelpPageDecodesFieldByField() =
        runTest {
            val pip = repository.story("pips-big-paddle")
            assertEquals(
                Page(
                    id = "p5",
                    scene =
                        Scene(
                            setting = "pond",
                            time = "day",
                            friends =
                                listOf(
                                    FriendPlacement(who = "pip", spot = "middle", pose = Pose.HAPPY),
                                    FriendPlacement(who = "bo", spot = "left", pose = Pose.HAPPY),
                                ),
                            props =
                                listOf(
                                    PropPlacement(kind = "flower", count = 1),
                                    PropPlacement(kind = "lily-pad", count = 3),
                                    PropPlacement(kind = "stone", count = 2),
                                    PropPlacement(kind = "apple", count = 2),
                                ),
                        ),
                    text = "Hop, hop! Pip made it across. The pond is wide, but friends help Pip cross!",
                    help =
                        HelpSpec.Drag(
                            item = "flower",
                            to = "pip",
                            prompt = "Can you give Pip a flower?",
                            after = "Pip tucks the flower under her wing. So pretty!",
                        ),
                    next = "p6",
                    end = false,
                ),
                pip.page("p5"),
            )
        }

    @Test
    fun endPageDecodesEndTrueAndNullNext() =
        runTest {
            val bo = repository.story("goodnight-bo")
            val endPage = bo.page("p8a")
            assertEquals(true, endPage.end)
            assertEquals(null, endPage.next)
        }

    @Test
    fun contentJsonRejectsUnknownKeys() {
        assertFailsWith<SerializationException> {
            ContentJson.decodeFromString(
                PropPlacement.serializer(),
                """{"kind": "stone", "count": 2, "unexpected": true}""",
            )
        }
    }

    private fun Story.page(id: String): Page = assertNotNull(pages.find { it.id == id })
}
