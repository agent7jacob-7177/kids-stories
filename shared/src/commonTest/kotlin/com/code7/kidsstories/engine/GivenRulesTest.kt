package com.code7.kidsstories.engine

import com.code7.kidsstories.content.FriendPlacement
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Page
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.PropPlacement
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.content.StoryMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Table tests for the given-things rule (task 2190): path so far plus colours picked, in; who has what, out. */
class GivenRulesTest {
    private fun scene(
        friends: List<String>,
        props: Map<String, Int>,
    ) = Scene(
        "snowy-hill",
        "day",
        friends.map { FriendPlacement(it, "middle", Pose.HAPPY) },
        props.map { PropPlacement(it.key, it.value) },
    )

    private fun page(
        id: String,
        help: HelpSpec,
        friends: List<String> = listOf("bo", "luna"),
        props: Map<String, Int> = emptyMap(),
    ) = Page(id, scene(friends, props), "text", help, next = null)

    private fun story(vararg pages: Page) =
        Story(
            "kids-stories/0.2",
            "t",
            "T",
            "public",
            StoryMode.DAY,
            "snowy-hill",
            "x",
            "r",
            listOf("bo"),
            pages.first().id,
            pages.toList(),
        )

    private fun tap(target: String) = HelpSpec.Tap(target, "Tap")

    private fun drag(
        item: String,
        to: String,
    ) = HelpSpec.Drag(item, to, "Drag")

    private val colors = listOf("red", "blue", "green")

    private fun color(
        target: String,
        prompt: String = "What color?",
    ) = HelpSpec.Color(target, colors, prompt)

    private fun state(
        story: Story,
        vararg steps: TrailStep,
        current: String = story.pages.last().id,
    ) = GivenRules.stateFor(story, steps.toList(), story.pages.first { it.id == current })

    private fun thing(
        kind: String,
        holder: String,
        look: GivenLook,
        color: String? = null,
    ) = GivenThing(kind, holder, look, color)

    @Test
    fun nothingIsGivenBeforeTheDrag() {
        val s = story(page("a", drag("scarf", "bo"), props = mapOf("scarf" to 1)), page("b", tap("bo")))
        assertEquals(GivenState.None, state(s, current = "a"))
    }

    @Test
    fun whatLooksLikeWhenGiven() {
        val rows =
            listOf(
                "scarf" to GivenLook.WORN,
                "blanket" to GivenLook.OVER,
                "gift" to GivenLook.HELD,
                "flower" to GivenLook.HELD,
                "lantern" to GivenLook.HELD,
                "cookie" to GivenLook.GONE,
                "carrot" to GivenLook.GONE,
                "apple" to GivenLook.GONE,
                "acorn" to GivenLook.GONE,
            )
        for ((kind, look) in rows) {
            val s = story(page("a", drag(kind, "bo"), props = mapOf(kind to 1)), page("b", tap("bo")))
            assertEquals(listOf(thing(kind, "bo", look)), state(s, TrailStep("a")).things, kind)
            assertEquals(mapOf(kind to 0), state(s, TrailStep("a")).limits, kind)
        }
    }

    @Test
    fun aThingGivenToAPlaceStaysThere() {
        val s =
            story(
                page("a", drag("acorn", "blanket"), props = mapOf("acorn" to 1, "blanket" to 1)),
                page("b", tap("bo")),
            )
        assertEquals(listOf(thing("acorn", "blanket", GivenLook.STAYS)), state(s, TrailStep("a")).things)
    }

    @Test
    fun carrotAndScarfToTheSnowmanLeaveTheGroundButAreNotDrawnOnFriends() {
        val s =
            story(
                page("a", drag("carrot", "snowman"), props = mapOf("carrot" to 1, "snowman" to 1)),
                page("b", tap("bo")),
            )
        val st = state(s, TrailStep("a"))
        assertEquals(listOf(thing("carrot", "snowman", GivenLook.GONE)), st.things)
        assertEquals(emptyList(), st.things.filter { it.look.drawnOnFriend })
    }

    @Test
    fun eatenFoodTakesOneOffTheCountButNeverGoesBelowWhatTheLaterPageHas() {
        val s =
            story(
                page("a", drag("cookie", "luna"), props = mapOf("cookie" to 4)),
                page("b", tap("bo"), props = mapOf("cookie" to 3)),
                page("c", tap("bo"), props = mapOf("cookie" to 3)),
            )
        assertEquals(mapOf("cookie" to 3), state(s, TrailStep("a"), current = "b").limits)
    }

    @Test
    fun theSameKindGivenToTwoFriendsLeavesTwoHolders() {
        val s =
            story(
                page("a", drag("flower", "bo"), props = mapOf("flower" to 1)),
                page("b", drag("flower", "luna"), props = mapOf("flower" to 1)),
                page("c", tap("bo")),
            )
        val st = state(s, TrailStep("a"), TrailStep("b"))
        assertEquals(setOf("bo", "luna"), st.things.map { it.holder }.toSet())
    }

    @Test
    fun givingTheSameThingToTheSameFriendAgainKeepsOne() {
        val s =
            story(
                page("a", drag("gift", "bo"), props = mapOf("gift" to 1)),
                page("b", drag("gift", "bo"), props = mapOf("gift" to 1)),
                page("c", tap("bo")),
            )
        assertEquals(1, state(s, TrailStep("a"), TrailStep("b")).things.size)
    }

    @Test
    fun aPageThatAsksForTheThingKeepsItWhereThePageNeedsIt() {
        val s =
            story(
                page("a", drag("scarf", "bo"), props = mapOf("scarf" to 1)),
                page("b", tap("scarf"), props = mapOf("scarf" to 1)),
                page("c", tap("bo"), props = mapOf("scarf" to 1)),
            )
        assertEquals(GivenState.None, state(s, TrailStep("a"), current = "b"))
        assertEquals(
            listOf(thing("scarf", "bo", GivenLook.WORN)),
            state(s, TrailStep("a"), TrailStep("b"), current = "c").things,
        )
    }

    @Test
    fun theSamePageReachedByTwoForksOnlyHasTheGiftFromTheForkTaken() {
        val choose = HelpSpec.Choose(emptyList(), "Pick")
        val s =
            story(
                page("start", choose),
                page("gift", drag("gift", "bo"), props = mapOf("gift" to 1)),
                page("skip", tap("bo"), props = mapOf("gift" to 1)),
                page("join", tap("luna"), props = mapOf("gift" to 1)),
            )
        assertEquals(emptyList(), state(s, TrailStep("start"), TrailStep("skip"), current = "join").things)
        assertEquals(1, state(s, TrailStep("start"), TrailStep("gift"), current = "join").things.size)
    }

    @Test
    fun scarfColourGoesToTheFriendNamedInThePrompt() {
        val s =
            story(
                page("a", color("scarf", "What color should Luna's scarf be?"), props = mapOf("scarf" to 1)),
                page("b", tap("bo"), props = mapOf("scarf" to 1)),
            )
        assertEquals(listOf(thing("scarf", "luna", GivenLook.WORN, "blue")), state(s, TrailStep("a", "blue")).things)
        assertEquals(mapOf("scarf" to 0), state(s, TrailStep("a", "blue")).limits)
    }

    @Test
    fun scarfColourWithNoFriendNamedChangesNothingExceptTheColourOfALaterGift() {
        val s =
            story(
                page("a", color("scarf", "Which color should the scarf be?"), props = mapOf("scarf" to 1)),
                page("b", drag("scarf", "bo"), props = mapOf("scarf" to 1)),
                page("c", tap("luna")),
            )
        assertEquals(GivenState.None, state(s, TrailStep("a", "green"), current = "b"))
        assertEquals(
            listOf(thing("scarf", "bo", GivenLook.WORN, "green")),
            state(s, TrailStep("a", "green"), TrailStep("b")).things,
        )
    }

    @Test
    fun aPickAfterTheGiftColoursItOnceAndALaterPickDoesNotRecolourIt() {
        val s =
            story(
                page("a", drag("blanket", "bo"), props = mapOf("blanket" to 1)),
                page("b", color("blanket"), props = mapOf("blanket" to 1)),
                page("c", color("blanket"), props = mapOf("blanket" to 1)),
                page("d", tap("bo")),
            )
        val st = state(s, TrailStep("a"), TrailStep("b", "red"), TrailStep("c", "blue"))
        assertEquals("red", st.things.single().color)
    }

    @Test
    fun blanketColourPicksAloneGiveNothing() {
        val s =
            story(
                page("a", color("blanket", "What color should Bo's blanket be?"), props = mapOf("blanket" to 1)),
                page("b", tap("bo")),
            )
        assertEquals(GivenState.None, state(s, TrailStep("a", "red")))
    }

    @Test
    fun aColourNotInTheOptionsIsIgnored() {
        val s = story(page("a", color("scarf", "What color should Bo's scarf be?")), page("b", tap("bo")))
        assertEquals(GivenState.None, state(s, TrailStep("a", "pink")))
    }

    @Test
    fun theEngineHandsOverTheGivenStateAndRestartStartsClean() {
        val s =
            story(
                page("a", drag("gift", "bo"), props = mapOf("gift" to 1)).copy(next = "b"),
                page("b", tap("bo"), props = mapOf("gift" to 1)).copy(end = true),
            )
        val engine = StoryEngine(s, null)
        assertEquals(GivenState.None, engine.state.value.given)
        engine.helpDone()
        engine.next()
        assertEquals(listOf(thing("gift", "bo", GivenLook.HELD)), engine.state.value.given.things)
        engine.restart()
        assertEquals(GivenState.None, engine.state.value.given)
    }

    @Test
    fun endScreenPathWalksTheChosenForks() {
        val choose =
            HelpSpec.Choose(
                listOf(
                    com.code7.kidsstories.content
                        .ChooseOption("bo", "Bo", "gift"),
                    com.code7.kidsstories.content
                        .ChooseOption("luna", "Luna", "end"),
                ),
                "Pick",
            )
        val s =
            story(
                page("start", choose),
                page("gift", drag("gift", "bo"), props = mapOf("gift" to 1)).copy(next = "end"),
                page("end", tap("bo")).copy(end = true),
            )
        assertEquals(listOf("start", "gift"), GivenRules.trailForPath(s, "0").map { it.pageId })
        assertEquals(listOf("start"), GivenRules.trailForPath(s, "1").map { it.pageId })
        assertTrue(GivenRules.trailForPath(s, "").size <= 1)
    }

    /** The end screen rebuilds the state from the path and the engine's colours: the scarf stays on, in its colour. */
    @Test
    fun theEndScreenKeepsAScarfGivenByAColourPick() {
        val a =
            page(
                "a",
                color("scarf", "What color should Bo's scarf be?"),
                props = mapOf("scarf" to 1),
            ).copy(next = "b")
        val b = page("b", tap("bo"), props = mapOf("scarf" to 1)).copy(end = true)
        val story = story(a, b)
        val engine = StoryEngine(story, null)
        engine.helpDone(HelpResult.ColorPicked("blue"))
        engine.next()
        assertEquals(mapOf("a" to "blue"), engine.pickedColors())
        val end = GivenRules.stateFor(story, GivenRules.trailForPath(story, "", engine.pickedColors()), b)
        assertEquals(listOf(thing("scarf", "bo", GivenLook.WORN, "blue")), end.things)
        assertEquals(engine.state.value.given, end)
    }

    /** Task 2328: the scarf moment, once finished, puts the scarf on the named friend on that same page. */
    @Test
    fun finishedScarfMomentDressesTheFriendOnThatPageAndClearsTheGround() {
        val s =
            story(
                page("a", color("scarf", "What color should Luna's scarf be?"), props = mapOf("scarf" to 1)),
                page("b", tap("bo")),
            )
        val now = s.pages.first()
        val done = GivenRules.stateFor(s, emptyList(), now, "blue")
        assertEquals(listOf(thing("scarf", "luna", GivenLook.WORN, "blue")), done.things)
        assertEquals(mapOf("scarf" to 0), done.limits)
        // While the child still has to pick, nothing changes: the scarf stays on the ground.
        assertEquals(GivenState.None, GivenRules.stateFor(s, emptyList(), now, null))
        // A colour that is not one of the options is not a pick.
        assertEquals(GivenState.None, GivenRules.stateFor(s, emptyList(), now, "pink"))
    }

    @Test
    fun finishedScarfMomentWithNoFriendNamedLeavesTheScarfWhereItIs() {
        val s = story(page("a", color("scarf", "Which color should the scarf be?"), props = mapOf("scarf" to 1)))
        assertEquals(GivenState.None, GivenRules.stateFor(s, emptyList(), s.pages.first(), "red"))
    }

    @Test
    fun finishedColourMomentOnAnotherThingStillKeepsItOnTheGround() {
        val s = story(page("a", color("blanket", "What color should Bo's blanket be?"), props = mapOf("blanket" to 1)))
        assertEquals(GivenState.None, GivenRules.stateFor(s, emptyList(), s.pages.first(), "red"))
    }

    @Test
    fun engineDressesTheFriendOnTheScarfPageWhenTheColourIsPicked() {
        val a =
            page(
                "a",
                color("scarf", "What color should Bo's scarf be?"),
                props = mapOf("scarf" to 1),
            ).copy(next = "b")
        val b = page("b", tap("bo"), props = mapOf("scarf" to 1))
        val engine = StoryEngine(story(a, b), "Zoe")
        assertEquals(GivenState.None, engine.state.value.given)
        engine.helpDone(HelpResult.ColorPicked("green"))
        assertEquals(listOf(thing("scarf", "bo", GivenLook.WORN, "green")), engine.state.value.given.things)
        engine.next()
        assertEquals(listOf(thing("scarf", "bo", GivenLook.WORN, "green")), engine.state.value.given.things)
    }
}
