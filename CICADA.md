# Cicada — the Cicada theme on the Orpheon engine

This is a fork of [Orpheon / Myspoti](https://github.com/kota-zo/Orpheon) (GPL-3.0) by
kota-zo, restyled with the Cicada "AUDIO OBJECT SYSTEM" theme.

- **Engine and features:** unchanged from Orpheon. Spotify sign-in on Spotify's own
  page, YouTube Music at first start, playlists, queue, likes, downloads through
  extensions, word-by-word lyrics, Spotify Connect, Android Auto, Android TV, Wear OS.
- **Theme:** near-black page (#090A0A), one signal colour (#FF4C25), cream paper
  (#E8E5DB), Space Grotesk display type with DM Mono labels, one-pixel borders and
  hard 3 px shadows, Cicada slabs for the tab bar, the mini player, the chips and the
  player, and a vinyl record behind the playing cover.

## Build

```bash
cd base
./gradlew :app:assembleDebug
```

The APK is in `base/app/build/outputs/apk/debug/`.

## Licence

GPL-3.0, as Orpheon. Original authorship and notices are kept.
