# Design (agreed 2026-12-13)

## Decisions
- One list only. No list switcher, no drawer, no rail.
- Dense rows: 32 px, one line per item, ellipsis if too long. 14 px text.
- Light theme only.
- New items go at the top.
- Optional small tag per item (free text, e.g. `car`, `home`, `post`), shown as a small pill on the right. No due dates, no reminders.
- Ticking an item moves it to a foldable **Done** section below the list (most recent first), with a 4 s Undo bar. Unticking returns it to the top.
- No home-screen widget.
- Local storage only. No account, no sync, no INTERNET permission.
- Optional (1.7.0): a one-way copy of the list to a file picked once, such as in Google Drive. Written about 2 seconds after a change and when leaving the app; never read back.

## Screens
1. **List**: header (title "To do", open/done counts, search, menu). Add bar directly under the header: type and press Enter. `#word` at the end of the text sets the tag. Rows: checkbox (36 px tap area), text, tag, drag handle.
2. **Edit sheet** (tap an item): text, tag (chips of tags already used, or new), Delete / Cancel / Save.
3. **Settings**: clear done items (7 days default / 1 day / never / now), text size, export to .txt, import .txt or Google Keep Takeout.

## Interactions
- Tap checkbox: tick (to Done) / untick (to top).
- Tap item: edit sheet.
- Delete: long-press menu or the edit sheet, with Undo (no swipe: too easy to trigger, Hardy).
- Drag the handle to reorder (Reorderable library: edge auto-scroll, long drags, first row).
- Empty Add inserts a blank line, a divider for chunking the list (stored as an empty line in todo.txt; hidden while searching/filtering; long-press to move or delete).
- Search filters the list as you type.

## Build
- App name: **todo.txt** (Hardy, 2026-12-13). Package com.hardyfinn.todotxt.
- Kotlin + Jetpack Compose, one Activity, no permissions. The list is a plain todo.txt-style file in app storage
  (`x 2026-12-13 ` prefix marks done items, ` #tag` at the end is the tag). Export/Import use the system file picker.
- Search filters by text or tag. Text size setting (Small/Normal/Large) scales rows 30/32/36 dp.
