# Pagewell's icon: Leaf book

Two leaf-shaped pages open like a book, with a bookmark between them. `make_icon.py` holds the drawing and writes the
launcher layers, the notification glyph and `pagewell-icon.svg` (standard library only):

    python -I docs/brand/pagewell-icon/make_icon.py .

`pagewell-icon-512.png` is that SVG rendered at 512 px in Chromium on a transparent page. The app's splash, rail and
narrator artwork use a copy: `android/core/designsystem/src/main/res/drawable-nodpi/flowfolio_icon.png`.

`docs/brand/icon-concepts/` holds FlowFolio's earlier icon and is kept for history.
