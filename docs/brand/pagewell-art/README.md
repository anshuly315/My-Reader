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

## The bookcase's materials

`make_shelves.py` draws what the Library's bookcase is made of: wood (a back of four boards, and one board on its side),
brushed metal, marble and slate. They too are drawn from scratch, with SVG noise filters.

```
python -I docs/brand/pagewell-art/make_shelves.py <folder>
```

Each picture is drawn 160 px larger than its tile, across and (but for the board) down. Render it with Chrome as above, then
blend the overlap at the far edge into the near one with a straight ramp and cut it to 768 px, so that it repeats without a
seam. The wooden back is drawn to its exact width, because its last groove lies on the tile's edge, and is blended only
downwards. Save as WebP in `drawable-nodpi/shelf_<name>.webp`.

The pictures are pale on purpose. `ShelfLook` in `:core:designsystem` stains them, so one wood is oak, walnut and painted
wood, and one metal is aluminium, brass and iron.

## The cabinet

`make_cabinet.py` grows the honey wood of the Cabinet and the cloth of the books that stand in it on their side. It uses
numpy and Pillow instead of a browser: the grain is noise filtered on a torus, so each picture repeats without a seam.

```
python docs/brand/pagewell-art/make_cabinet.py android/core/designsystem/src/main/res/drawable-nodpi
```

The frame, the lamps, the drawer and its brass are drawn by the app (`Cabinet.kt` in `:core:designsystem`).
