# ADR-0064: The sideloaded builds get a private signing key

- **Status:** Accepted (owner, 2026-12-25). Supersedes ADR-0036.
- **Date:** 2026-12-25
- **Deciders:** product owner
- **Phase:** maintenance

## Context

Since 2026-11-21 every sideloaded Pagewell was signed with `android/app/reader-dev.jks`, committed with its password so
that cloud builds could update the installed app. The repository is public. Android accepts an update when its signature
matches, and nothing else, so anyone could have made an "update" that opens the reader's library, notes and the files
the app may read. They would still have had to get it installed: the releases page needs the owner's own login.

## Options considered

1. **Leave it.** The app is on few phones. The risk stays for as long as the app does.
2. **A new key and a clean install.** Safe afterwards, but uninstalling deletes the library, notes and history.
3. **A new key that the old one hands over to.** Android 9 and later accept an update signed with a new key when it
   carries a record, signed by the old key, that names it. Our oldest Android is 10.

## Decision

Option 3.

- The key (RSA 4096, `CN=Pagewell, O=Pagewell`, SHA-256 `368cd061...`) lives in the owner's `pagewell-signing` folder
  with its password, the hand-over record and the old key. It is never in the repository. The owner keeps a copy.
- Gradle signs the `debug` and `sideload` builds with it when that folder is there (`-Ppagewell.signing` names another
  place), and with the SDK's debug key otherwise.
- `tools/release/sign_rotated.py` signs an APK with both keys and the record. `build-update.sh` sends every published
  build through it, so it installs over old installs and new ones.
- The record takes from the old key the right to roll back: once a phone has a build with the new key, it refuses
  anything signed with the old one alone.
- The committed key and its password are gone. The GitHub build can no longer sign or publish; it makes an APK to try.

## Consequences

- Positive: only the owner can make an update that a phone with this build accepts.
- Negative / accepted risks: it cannot be undone. Losing the folder and its copy means no further update without an
  uninstall. The old key stays in the repository's history, so phones that have not updated yet stay open to it.
- Follow-ups: publish the next build soon, so that installed apps move to the new key.
