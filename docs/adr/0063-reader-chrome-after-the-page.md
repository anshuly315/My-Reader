# ADR-0063: The reader's bars take the page's colour

- **Status:** Accepted (owner, 2026-12-25). Supersedes ADR-0056.
- **Date:** 2026-12-25
- **Deciders:** product owner
- **Phase:** maintenance

## Context

ADR-0056 made the reader's bars and panels dark glass on every paper, because light glass over a light page left the
names of the tools at 2.4:1 to 2.8:1. On a white or cream page that put grey slabs, a glowing orange grip and bright
orange labels over the book. The owner found it "painted on, cartoonish, not real looking", and the bar too tall: the
drawn book with its two arrows, over six tools, took a fifth of a phone's screen, and a panel opened as a second card
above it.

## Decision

- **Colour.** The bars and panels are coloured after the page (`chromePalette`): the app theme's light or dark side,
  whichever the paper is, with its surface leaning towards the paper and its fills and hairlines mixed from that
  surface. E-Ink pages get greys only.
- **Contrast** comes from a thicker tint rather than a dark one: at least 93% on light papers and 84% on dark ones while
  "Stay readable" is on. `ChromePaletteTest` holds every theme on every paper to 4.5:1, over the page's own ink too.
- **One card at the foot.** The page slider over five tools: Contents, Light, Text (Page for a PDF), Listen and
  Notebook. A panel is the same card grown upwards; the slider gives way to it and the tools stay.
- **The page slider is a slim line** (`SlimDock`): how much is read, the line with its chapters and bookmarks, and the
  page, which opens Go to page. It is the riffle scrubber's state, drag, preview and return point (ADR-0022) without
  the drawn pages. The drawn pages stay as a choice, Text → Behaviour → Page slider.
- **Where things went.** Search is in the top bar beside the bookmark. The paper's colour is under Light with
  brightness and warmth. Words is the Notebook's third tab. A tap on the bookmark marks the page; a second tap, or
  holding it, opens the colours.
- **Shadows** under the bars are a few widening, fading outlines, not a blur, so the card can change size every frame.

## Consequences

- The bar takes about 92 dp instead of 150.
- The tour's reader pictures and the riffle's screenshot baselines show the earlier bars and need retaking.
- Settings → Appearance → Glass still applies: "Stay readable" off lets the tint go below the measured values.
