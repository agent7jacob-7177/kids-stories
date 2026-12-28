# Screen readers (task 2810)

Part of the app contract, next to `docs/APP_ARCHITECTURE.md` section 9 (help moments).

TalkBack and VoiceOver must be able to finish every story with double-taps alone.
- **A moment says what can be activated.** `HelpMoment.accessibleTargets(refs)` lists its scene targets, `targetState(ref)` gives a state such as "counted 1", and `onAccessibleActivate(ref, scope)` does it (default: `onTap`; a rub is done at once). What only the overlay draws (drag item, swatches, cards) carries its own label, `Role.Button` and `onClick`. A new moment needs all of this, plus a page in `AccessibilitySemanticsTest`.
- **Activation goes through `StorySession.onAccessibleActivate`,** never straight to the moment, so a finished moment stays finished and the friend answers as to a touch.
- **The scene exposes friends and the moment's targets only.** Other props are scenery and have no node. A friend that is still hiding has none either, or the find moment is given away.
- Decorative glyphs ("?", the arrow in a button) and text that repeats its button's label use `hiddenFromReaders()` (`text/HiddenFromReaders.kt`) on Home and the end screen, which keeps the text for tests, or `clearAndSetSemantics {}`. Screen titles are headings.
- Order in a story: banner (a polite live region, one node), scene, overlay, card.

