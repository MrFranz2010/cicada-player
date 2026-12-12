# Cicada

Cicada is a phone music player with the "audio object" look: near-black paper, cream stock,
one signal orange, mono type on labels, squared keys and a record at the centre of the player.

It plays Spotify and YouTube Music, and it keeps the whole player of its base: queue, smart
shuffle, automix, lyrics, offline downloads through extensions, Live Radio, Wear OS.

## Base

Cicada is a fork of **Revera** (`caruno-git/Revera`), which is itself a fork of
**Orpheon** (`kota-zo/Orpheon`). Revera is the one that carries the Spotify account: its
`api/` holds the account providers, the Web Player bridge (`spotifyweb`) and the native
playback engine. The theme, the components and the branding are Cicada's.

Both parents are licensed GPL-3.0; Cicada keeps that licence, and the notices of the base
stay in the tree.

## Build

```sh
cd base
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleDebug
```

The APK lands in `base/app/build/outputs/apk/debug/`. Java 21 and the Android SDK (platform 37)
are needed; the native engine is plain Kotlin, no Rust toolchain is required.

## Accounts

First launch offers **Spotify** (default), **YouTube Music**, or no account. Spotify signs in
on Spotify's own page inside the app; a free account is enough to read the library and drive
the Web Player. YouTube Music signs in on Google's page.
