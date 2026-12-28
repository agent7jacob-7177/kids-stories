# Screen readers (task 2810)

Part of the app contract, next to `docs/APP_ARCHITECTURE.md` section 9 (help moments).

TalkBack and VoiceOver must be able to finish every story with double-taps alone.
- **A moment says what can be activated.** `HelpMoment.accessibleTargets(refs)` lists its scene targets, `targetState(ref)` gives a state such as "counted 1", and `onAccessibleActivate(ref, scope)` does it (default: `onTap`; a rub is done at once). What only the overlay draws (drag item, swatches, cards) carries its own label, `Role.Button` and `onClick`. A new moment needs all of this, plus a page in `AccessibilitySemanticsTest`.
- **Activation goes through `StorySession.onAccessibleActivate`,** never straight to the moment, so a finished moment stays finished and the friend answers as to a touch.
- **The scene exposes friends and the moment's targets only.** Other props are scenery and have no node. A friend that is still hiding has none either, or the find moment is given away.
- Decorative glyphs ("?", the arrow in a button) and text that repeats its button's label use `hiddenFromReaders()` (`text/HiddenFromReaders.kt`), which on Android keeps the text for tests, or `clearAndSetSemantics {}`. Screen titles are headings.
- Order in a story: banner (a polite live region, one node), scene, overlay, card.
- **iOS (task 3032).** VoiceOver's tree still has a node that is only marked `hideFromAccessibility()`, so on iOS `hiddenFromReaders()` clears the node's semantics. A button with a name and a `Text` child needs it on the `Text`, or iOS says the name twice ("Cancel, Cancel"). The banner is named on its pill and its text is hidden. The end screen's path dots are hidden: the line above them says the count. On iOS the clearing reaches only the semantics declared after it, so put `hiddenFromReaders()` first in a chain that has others.
- **Checking iOS.** Robolectric does not show these. Read the tree on a simulator with XCUITest (`app.debugDescription`); `HiddenFromReadersIosTest` checks the iOS half of the helper.
