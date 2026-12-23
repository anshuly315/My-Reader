# ADR-0061: A Home tab, with Shelves inside the Library

- **Status:** Accepted (product owner approved the list it is part of, 2026-12-22)
- **Date:** 2026-12-22
- **Deciders:** product owner, lead engineer
- **Phase:** maintenance

## Context

The product owner approved a first-release list that starts with a Home tab: the book being read, the streak, today's
goal and the free books. The bar already had five tabs (Library, Shelves, Notebook, Tools, Settings), and Continue
reading and the goal card sat at the top of the Library.

## Options considered

1. **A sixth tab.** Nothing moves, but six names do not fit under the icons of a folded phone.
2. **Home inside the Library.** No new tab, but the Library stays long and the app still opens on a list of books.
3. **Home takes the Shelves' place in the bar**, and the shelves become a page of the Library tab.

## Decision

Option 3. The tabs are Home, Library, Notebook, Tools and Settings, and the app opens on Home. The Library has a
Books and Shelves switch; the `shelves` route stays and lights the Library tab. Continue reading and the goal card move
to Home, and the Library keeps a goal button.

Home and the Library share one `LibraryViewModel`, so an import or a change made in one shows in the other. A file
shared from another app opens the Library, which takes it in.

The statistics and flashcards are pages of the Notebook (`notebook/stats`, `notebook/flashcards`), with entries there
and on Home.

## Consequences

- Positive: the app opens on what the reader most likely wants, and each tab has one job.
- Negative / accepted risks: the shelves are one tap further away. A tab order chosen earlier gets Home placed before
  the Library (`Options.tabOrder`); "Shelves" chosen as the start tab now opens the Library.
- Follow-ups: retake the tour pictures, which show the old tabs.
