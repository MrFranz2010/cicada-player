# Cicada

Un player musicale Android con il look di Cicada, il tema è ispirato da il player Cicada, l’app è basata su Revera (fork di Orpheon / Myspoti,
GPL-3.0). Funziona con Spotify o con YouTube Music.

## Download

Pagina con i tre APK e il codice QR: **<https://mrfranz2010.github.io/cicada-player/download.html>**

Oppure prendi l'APK dalla [release più recente](https://github.com/MrFranz2010/cicada-player/releases/latest):

| File | Quando |
| --- | --- |
| `cicada-arm64-v8a.apk` | Quasi tutti i telefoni (consigliato, più leggero) |
| `cicada-armeabi-v7a.apk` | Telefoni vecchi a 32 bit |
| `cicada.apk` | Universale, se non sai quale scegliere |

L'APK è la build ottimizzata (R8): pesa meno e si apre più in fretta di quella di debug.

## Account

1. Al primo avvio scegli **Spotify** in "Your music account" e premi Continue.
2. Accedi nella pagina ufficiale di Spotify che si apre dentro l'app. Va bene anche un account gratuito.
3. Se preferisci YouTube Music, scegli quell'opzione: l'accesso avviene sulla pagina di Google.
4. Per cambiare account: **Impostazioni → Account**.

## Il tema

- Fondo nero `#090A0A`, un solo arancio `#FF4C25`, carta crema `#E8E5DB`.
- Tasti squadrati, bordi di 1 px, ombre dure. Space Grotesk e DM Mono.
- **Il player è un giradischi**: la copertina è l'etichetta al centro del disco, e il disco gira
  mentre la canzone suona. In pausa si ferma.
- **Le copertine sono oggetti**: le canzoni sono vinili, gli album musicassette, le playlist
  floppy, gli artisti schede con il ritratto. Ogni oggetto ha il suo colore della tavolozza.

## Screenshot

| Player | Home |
| --- | --- |
| ![Player](docs/screenshots/cicada-player.png) | ![Home](docs/screenshots/cicada-home.png) |

| Libreria | Ricerca |
| --- | --- |
| ![Libreria](docs/screenshots/cicada-library.png) | ![Ricerca](docs/screenshots/cicada-search.png) |

## Player web (statico)

Nella cartella `web/` c'è un player musicale statico (HTML/CSS/JS), gratis, in italiano,
senza server né account. Aprilo con un server statico, ad esempio:

```sh
cd web && python3 -m http.server 8000
```

Funzioni: libreria e playlist, mescola (coda persistente per giorno), ripeti (brano/playlist),
ricerca, mini-player compatto, scorciatoie da tastiera (Spazio, frecce, S, R, /).

## Licenza

GPL-3.0, come il progetto da cui viene. Crediti a Orpheon / Myspoti e al fork Revera.
