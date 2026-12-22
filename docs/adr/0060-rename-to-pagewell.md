# ADR-0060: Rename the app to Pagewell and keep its application id

- **Status:** Accepted (product owner chose the name, 2026-12-22)
- **Date:** 2026-12-22
- **Deciders:** product owner, lead engineer
- **Phase:** maintenance

## Context

This app is based on FlowFolio (MIT). The product owner wants it to be their own: a new name, new icons and plainer
labels. FlowFolio's name was still in the interface, and the update check still read FlowFolio's releases page, so the
app could offer to install FlowFolio.

Android identifies an app by its application id. The owner's phone has `com.flowfolio.dev`. A build with another id
installs beside it, with an empty library.

## Options considered

1. **Rename everything, application id included.** Nothing of the old name is left, but the library on the phone stays
   behind in the old app, and every open branch conflicts.
2. **Rename what a reader sees and keep the identifiers.** The library, backups and synced folders keep working. The old
   name stays in the code.

## Decision

Option 2. The display name, texts, notifications, exports and links say Pagewell. The application id, the
`com.flowfolio` packages, the database, and the backup and sync file names and headers stay. FlowFolio's copyright and
licence are kept in `LICENSE` and shown in full in the in-app licences screen.

`Updates` reads `anshuly315/My-Reader`. The cloud build publishes `pagewell-<version>-<versionCode>.apk` to the rolling
`latest` release, with `versionCode` raised by the workflow's run number, because the updater compares build numbers.

## Consequences

- Positive: the renamed app updates the installed one in place, and updates come from this project.
- Negative / accepted risks: the old name remains in code. The WordNet download still comes from FlowFolio's releases
  (pinned by SHA-256), so it stops working if that file is removed.
- Follow-ups: host the WordNet file in this repository's releases; retake the tour pictures, which show the old icons.
