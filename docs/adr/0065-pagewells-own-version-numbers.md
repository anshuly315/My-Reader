# ADR-0065: Pagewell's own version numbers

- **Status:** Accepted (owner, 2026-12-25). Supersedes ADR-0042 and ADR-0050 for Pagewell's builds.
- **Date:** 2026-12-25
- **Deciders:** product owner
- **Phase:** maintenance

## Context

The app has been called Pagewell since 2026-12-22 (ADR-0062), but its version went on from FlowFolio's: the phone showed
"0.7.0-beta.15-dev", where 7 is a phase of FlowFolio's plan. What's new listed everything since November under one
heading, and FlowFolio's versions after it. The owner asked for both to be Pagewell's own.

## Options considered

1. **Keep the numbers.** Nothing to do, and nothing a reader can make sense of.
2. **The date as the version** ("2026.12"). Says how old a build is, not that two builds differ on one day.
3. **Start at 1.0 and go up one step for each published update.** Short, and easy to say aloud.

## Decision

Option 3.

- `flowfolio.versionName` is `1.0`, then `1.1`, `1.2`... for each published update. The published build has no suffix;
  only the debug build keeps "-dev".
- The build number (`versionCode`) is what Android and the updater compare. It goes on counting up from 7000xx, so every
  installed Pagewell is offered 1.0.
- Each published version has its own heading in `CHANGELOG.md`, written before the build is made.
- What's new leaves out versions dated before 2026-12-22 (`Changelog.ours`). They were FlowFolio's, and stay in the file
  for its history. Pagewell's own builds before this one are shown as "Before 1.0".

## Consequences

- Positive: the reader sees one short number, and only what changed in the update they installed.
- Negative / accepted risks: 1.0 says less about how finished a build is than "beta" did. The versions of FlowFolio's
  own releases, should their work be merged again, no longer line up with ours.
