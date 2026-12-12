# Cicada

Un player musicale Android con l'aspetto "audio object": carta quasi nera (#090A0A), crema (#E8E5DB),
un solo arancio di segnale (#FF4C25), etichette in monospazio, tasti squadrati, un disco al centro
del player.

Cicada suona da **Spotify** e da **YouTube Music** e tiene tutto il player della sua base: coda,
smart shuffle, automix, testi, download offline tramite estensioni, Live Radio, Android TV e Wear OS.

## Base e licenza

Cicada è un fork di **Revera** (`caruno-git/Revera`), a sua volta fork di **Orpheon / Myspoti**
(`kota-zo/Orpheon`). Revera è la base che porta l'account Spotify: i provider in `api/`, il bridge
del Web Player (`spotifyweb`) e il motore di riproduzione nativo sono suoi. Il tema, i componenti e
il nome sono di Cicada. Tutte e tre sono GPL-3.0: Cicada resta GPL-3.0 e le note dei genitori
restano nel repository.

## Build

```sh
cd base
echo "sdk.dir=/percorso/android-sdk" > local.properties
./gradlew :app:assembleDebug
```

Serve JDK 21 e l'SDK Android (platform 37). L'APK finisce in `base/app/build/outputs/apk/debug/`.
Il motore è Kotlin: non serve la toolchain Rust.

## Account: come mettere Spotify

1. Al primo avvio, nel passaggio "Your music account", scegli **Spotify** (è già preselezionato) e
   premi Continue.
2. Si apre la pagina di accesso di Spotify dentro l'app: entra con il tuo account. Va bene anche
   l'account gratuito.
3. Torna nell'app: home, libreria e ricerca leggono il tuo catalogo e il player comanda il Web
   Player.
4. Per cambiare account dopo: Impostazioni → Account → scegli **Spotify**, **YouTube Music** o
   nessun account. YouTube Music fa l'accesso sulla pagina di Google.

Le estensioni servono per i download offline, non per l'ascolto.

## Screenshot

| Player | Home |
| --- | --- |
| ![Player](docs/screenshots/cicada-player.png) | ![Home](docs/screenshots/cicada-home.png) |

| Libreria | Ricerca |
| --- | --- |
| ![Libreria](docs/screenshots/cicada-library.png) | ![Ricerca](docs/screenshots/cicada-search.png) |
