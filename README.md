# Radiola

Odtwarzacz multimediów na Androida (8.0+) z silnikiem VLC, 17 skórkami, radiem internetowym
w stylu polskiego odbiornika z lat 70. i pełnoekranowymi wizualizacjami GPU reagującymi na muzykę.

## Funkcje

- **Formaty** (libVLC): MP3, AAC/M4A, FLAC, ALAC, OGG/Vorbis, Opus, WMA, APE, WavPack, WAV, AIFF, DSD,
  MKV, MP4, AVI, MOV, WMV, FLV, WebM, MPEG-TS, 3GP, VOB; strumienie HTTP/Icecast/Shoutcast, HLS, RTSP.
  Biblioteka z MediaStore, otwieranie plików (SAF), adresy URL, „Otwórz za pomocą” z innych aplikacji.
- **Skórki** (zakładka *Skórki*): domyślna **AI Orange** (+ wersja nocna), Klasyk '98, Klasyk Bursztyn,
  Błękit 2001, Szkło 2007, Pustkowia (terminal CRT, zielony i bursztynowy), Neon City, Vice Sunset,
  8-bit Arcade, Pocket 4 kolory, Smocze Księgi, Orbita HUD, Strefa Skażenia, Taktyczny, **Radio PRL**.
  Skórki są inspirowane estetyką klasycznych odtwarzaczy i gier — bez oryginalnych grafik, logo i nazw.
- **Radio** (zakładka *Radio*) — **zawsze w poziomie**: koncept frontu polskiego radia sieciowego z lat 70.
  w odświeżonej formie — szeroka orzechowa skrzynka, aluminiowa ramka, listwowa maskownica
  podświetlana bursztynem w rytm muzyki, czteropasmowa skala U/D/Ś/K z czerwoną wskazówką,
  pasek informacyjny OLED, suwaki GŁOŚNOŚĆ i BARWA (korektor VLC), klawisze zakresów, ARCz,
  duża aluminiowa gałka z pierścieniem LED sygnału. Podgląd: `docs/radio-front.png`.
  - strojenie: obrót gałki lub przeciąganie palcem po skali; dotknięcie skali = skok do stacji,
  - klawisze U / D / Ś / K otwierają wysuwaną kartotekę: ulubione / ostatnie / Polska / świat
    (wyszukiwarka ~50 000 stacji z radio-browser.info), ulubione dostają miejsce na skali,
  - **akcelerometr**: dla każdej stacji losowane jest idealne położenie telefonu. Im dalej od niego,
    tym więcej szumu, trzasków i zanikania; potrząśnięcie = trzask; klawisz ANT poprawia odbiór.
- **Wizualizacje** (✦): 10 presetów shaderów OpenGL ES z efektem feedback (w duchu Milkdrop):
  Tunel widma, Kalejdoskop, Plazma basowa, Hipernapęd, Ciekły metal, Zorza polarna,
  Pierścień oscyloskopu, Fraktal Julii, Synthwave, Analizator Pro. Reagują na widmo (64 pasma),
  bas/środek/górę i wykryty beat; automatyczna zmiana presetu w rytm muzyki; tryb immersyjny.
  Gesty: dotknięcie — sterowanie, przesunięcie w bok — preset, podwójne dotknięcie — pauza.
  Analiza dźwięku wymaga zgody „Mikrofon” (tak Android traktuje `Visualizer`); bez niej działa tryb demo.
- Odtwarzanie w tle, powiadomienie z kontrolkami, przyciski słuchawek, pauza po odłączeniu słuchawek.
- **Zamykanie aplikacji** (całkowite: zatrzymanie VLC, szumu, czujnika, usunięcie powiadomienia i procesu):
  przycisk ⏻ **Zakończ** w pasku nawigacji / na drewnianej szynie radia, **Wstecz dwa razy**,
  akcja **Zakończ** w powiadomieniu, przesunięcie Radioli z listy ostatnich aplikacji albo **„Zamknij wszystkie”**
  (także na nakładkach producentów — zapasowy strażnik sprawdza, czy zadanie aplikacji zniknęło z listy).
  Opcję można wyłączyć w *Skórki → Aplikacja*.

## Budowanie w GitHub Actions

1. Wypchnij projekt do repozytorium na GitHubie (gałąź `main` lub `master`).
2. Workflow `.github/workflows/build.yml` zbuduje APK automatycznie; pobierzesz je z zakładki
   **Actions → (przebieg) → Artifacts**. Powstają: `Radiola-arm64-v8a.apk` (większość telefonów),
   `Radiola-armeabi-v7a.apk`, `Radiola-x86_64.apk` i `Radiola-universal.apk`.
3. Tag `v1.0.0` → dodatkowo GitHub Release z plikami APK.

### Podpisywanie (zalecane)

Bez sekretów APK jest podpisane tymczasowym kluczem debug — każda kolejna wersja wymaga wtedy
odinstalowania poprzedniej. Aby aktualizacje instalowały się „na wierzch”:

```bash
./scripts/make-keystore.sh
```

i dodaj sekrety repozytorium: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Lokalnie

```bash
gradle :app:assembleRelease     # Gradle 8.14+, JDK 17, Android SDK 36
```

## Licencje

libVLC — LGPL 2.1. Katalog stacji — radio-browser.info (dane publiczne).
