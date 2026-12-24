# Field notes

Two bugs that produced no error, no warning and no log. Filed here so that the next person who hits them doesn't lose an evening.

[🇵🇱 Polski](field-notes.pl.md) · [Back to the README](../README.md)

## The bug that only a launcher could love

Early on, the redesigned widget built fine, pushed valid `RemoteViews` on every tick, and still showed a flat **"Nie można wczytać widżetu"** ("Can't load the widget") on the phone. There was no exception anywhere, in either process.

It turned out that this launcher (HyperOS) silently refuses to inflate a `RemoteViews` layout that references a custom `style="@style/…"` resource. Framework styles and plain inline attributes both work; only styles defined by the *app* do not, and nothing logs why. A minimal test layout, cut in half again and again, pointed at the one line. With every attribute written inline in all widget layouts it has rendered cleanly ever since.

## The widget can't have your font

The app uses JetBrains Mono and Chakra Petch. The widget does **not**, and can't.

Both faces were bundled as proper Android font resources (`res/font/*.ttf`, confirmed present in the built APK) and every `TextView` of the widget carried `android:fontFamily="@font/jetbrains_mono_extrabold"`. It compiled correctly, which `aapt2 dump xmltree` can confirm. On the phone it rendered in Roboto. No warning, no exception, nothing in `logcat`.

Things that changed nothing:

- a full re-inflate: killing the launcher, not just calling `updateAppWidget`. XML attributes apply only when the layout is inflated, and an update merely *reapplies* values to the existing views;
- pointing straight at a `.ttf` file instead of a `<font-family>` XML.

The decisive test was to give one label `android:fontFamily="serif"` and the title `"monospace"`: **both applied instantly.** So the attribute works. The widget host simply won't load font resources of another *app*, because it inflates the layout in the launcher's own process. It is the same family of silent failures as the `style="@style/…"` note above.

The only real workaround is to draw every text into a `Bitmap` and send it with `setImageViewBitmap`. That fights the setup with several sizes, because each size would carry its own copy of all the text. So the widget keeps the *pairing* of the app instead of its exact faces: the system `monospace` for values and `sans-serif-condensed` for labels. The same structure and the same rhythm, in whatever monospace font the maker of the phone ships.
