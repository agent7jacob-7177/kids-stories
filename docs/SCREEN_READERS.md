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
- **A hold needs an action too (task 3049).** A control that only listens for a finger (the grown-ups lock) also declares `onClick` and `onLongClick`, so Switch Access, keyboards and a screen reader's menus can work it. TalkBack 15's double-tap and hold does not call the long-click action: it passes the real finger through to what is under it, so there it is the 3-second hold itself, with the finger on the lock.
- **Checking Android.** On an emulator, per screen:
  - Prove the screen before saving a dump (`adb shell uiautomator dump`): look for a text only that screen has and fail without it. Compare checksums at the end.
  - An activation must be the accessibility action, not `adb shell input tap` (a tap is no rub): call `performAction(ACTION_CLICK)` from a `UiAutomation` connected with `FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES`, or use TalkBack.
  - `adb shell input` skips TalkBack's touch exploration. Write the events to the emulator's touchscreen device (`/dev/input/event*`, needs `adb root`), one write per touch; one `sendevent` process per value is too slow for a double-tap. A busy host still loses some gestures, so confirm each in TalkBack's verbose log (`gesture id:...`).
  - `uiautomator dump` suspends TalkBack while it runs. Use screenshots while TalkBack is on.
  - Large text: `adb shell settings put system font_scale 2.0`, then back to `1.0`.
