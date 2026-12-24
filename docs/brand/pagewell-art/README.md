# Pagewell's page pictures

`make_art.py` draws the small pictures at the head of the app's pages: the book cart (Explore), the gramophone (Listen),
the binder's desk (PDF tools), the shelf (Library), chai and spectacles (Settings, Notebook) and the parcel of books
(free books). They are our own work, in the hand of the app's other watercolours: broken ink lines over uneven washes,
the kingfisher, gold stars and a warm glow.

To change one, edit the script and run it from the repository's root:

```
python -I docs/brand/pagewell-art/make_art.py <folder>
```

It writes an SVG for a light page and one for a dark page. Render each at its own size with a browser, which draws the
washes (they are SVG filters most converters leave out):

```
chrome --headless=new --default-background-color=00000000 --window-size=<w>,<h> --screenshot=<out>.png file:///<svg>
```

Then save them 520 px wide as WebP in `android/core/designsystem/src/main/res/drawable-nodpi/art_page_<name>.webp`, the
dark one with `_dark`. `Picture` in `:core:designsystem` names them.
