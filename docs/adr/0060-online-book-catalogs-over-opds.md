# ADR-0060: Read online book catalogs over OPDS, and let readers add their own

- **Status:** Accepted (product owner, 2026-12-22: Project Gutenberg, Internet Archive and your own catalog first)
- **Date:** 2026-12-22
- **Deciders:** product owner, lead engineer
- **Phase:** maintenance

## Context

"Free books" searched Project Gutenberg through gutendex.com and the Internet Archive through its search API.
Gutendex is one person's service that asks apps to host their own copy, and the project runs no server. Readers also
had no way to use any other catalog, and a download was held in memory whole and lost when the connection dropped.

## Options considered

1. **Project Gutenberg's own OPDS feed.** Meant for reading apps, no key, no server. The Atom version is to be
   retired in 2027 in favour of OPDS 2.0 (JSON), which is still in testing.
2. **Host a copy of Gutendex.** Needs a server.
3. **Ship or download Gutenberg's catalog file and search it on the phone.** No dependency on a search service, but
   tens of megabytes to fetch, keep and refresh.

## Decision

- Option 1. `Opds` reads OPDS 1.x and 2.0, told apart by content, with the XML parser and kotlinx.serialization the
  app already has. No new dependency.
- **The reader's own catalogs** (`OpdsSource`, `SavedCatalog`): an address is opened once to check it is a catalog, is
  named by its own title and is kept on the phone only. Folders, next pages and search work where the catalog has them.
- **https only**, as before; `http://` links in old feeds are asked for over https. A feed with a DOCTYPE is refused.
- **The Internet Archive** keeps its search API, limited to items dated more than 95 years ago. Uploads there are
  unchecked: recent bestsellers appear among those marked public domain or Creative Commons, so the marks are not used.
- **Downloads** (`Downloader`) go straight to disk and continue after a dropped connection, or on the next try, when
  the server can confirm the file is unchanged (`If-Range`). Parts older than a week are deleted.

## Consequences

- Positive: no third-party service between the app and Project Gutenberg; any open OPDS catalog works.
- Negative / accepted risks: catalogs that need signing in, and servers at home without https, do not work yet. The
  Internet Archive's dates are typed by uploaders, so the limit is a filter and not a guarantee.
- Follow-ups: move `GutenbergSource` to Project Gutenberg's OPDS 2.0 address before the Atom feed goes in 2027.
