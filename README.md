# Twinpic

Android-App, die dein Kameraalbum von Dubletten befreit: Ähnliche Fotos werden zu Kollektionen gruppiert und nebeneinander mit synchronem Zoom verglichen. Du behältst die besten, der Rest wandert in den Papierkorb. Kostenlos, Open Source und komplett offline: Die App hat keine Internet-Berechtigung, alle Fotos bleiben auf dem Gerät.

## Screenshots

<p>
  <img src="docs/screenshots/days.png" width="240" alt="Tagesliste">
  <img src="docs/screenshots/set_face.png" width="240" alt="Kollektion mit Gesichtszoom">
  <img src="docs/screenshots/set_area.png" width="240" alt="Kollektion mit Bereichszoom im Behalten-Modus">
</p>
<p>
  <img src="docs/screenshots/albums.png" width="240" alt="Albenauswahl">
  <img src="docs/screenshots/summary.png" width="240" alt="Zusammenfassung mit Papierkorb">
  <img src="docs/screenshots/settings.png" width="240" alt="Einstellungen">
</p>

Die Bilder sind gezeichnete Beispielfotos ohne echte Personen.

## Funktionen

- **Albenauswahl:** Beim ersten Start wählst du, welche Alben aufgeräumt werden (vorausgewählt ist nur `DCIM/Camera`). Änderbar über „Alben“ in der Tagesübersicht oder in den Einstellungen.
- **Tage und Kollektionen:** Fotos werden nach Aufnahmetag sortiert (neueste oder älteste zuerst, optional nur ein gewählter Zeitraum). Aufnahmen, die kurz nacheinander entstanden sind und sich ähneln, landen in derselben Kollektion. Einzelfotos ohne ähnliche Aufnahme werden übersprungen und bleiben erhalten. Jeder Tag zeigt Fortschritt und offene Kollektionen; Tage ohne Dubletten erscheinen gar nicht erst.
- **Synchroner Vergleichszoom:** Alle Fotos einer Kollektion zeigen immer denselben Zoom. Die Modi wählst du über Symbole:
  - *Gesicht:* jedes Foto zentriert auf die Gesichter, in der Minikarte lässt sich eine Person antippen
  - *Ganz:* komplettes Bild
  - *Bereich:* dieselbe Bildstelle in allen Fotos
  - Zoomstufen 2×, 3×, 5× (aus „Ganzes Bild“ heraus wechselt ein Tipp auf eine Stufe automatisch zu „Bereich“); den Ausschnitt wählst du in der Minikarte unten links (in den Einstellungen auf rechts umstellbar)
  - Mit zwei Fingern in der Minikarte zoomst du stufenlos zwischen 1× und 8× (Finger auseinander zoomt hinein, der Rahmen wird kleiner) (dann ist keine der festen Stufen markiert; Antippen einer Stufe springt zurück)
  - Doppeltippen auf ein Foto zoomt alle auf diese Stelle, zwei Finger verschieben und zoomen alle gemeinsam
- **Vollbild:** Lange auf ein Foto drücken öffnet es im Vollbild. Dort wischst du durch die Kollektion, zoomst mit zwei Fingern oder Doppeltippen und markierst das Foto mit dem großen Button unten. Antippen der Vorschau markiert überall auf dem Bild, nicht nur auf dem Kreis.
- **Tipp:** Schärfe, offene Augen und Lächeln werden auf dem Gerät bewertet (ML Kit), das beste Foto bekommt einen goldenen Rahmen.
- **Warnhinweise:** Symbole am Vorschaubild zeigen, wenn ein Foto unscharf oder verwackelt ist oder jemand die Augen zu hat.
- **Scharfer Zoom:** Bei starker Vergrößerung wird der sichtbare Ausschnitt direkt aus dem Originalfoto geladen, damit sich Schärfe wirklich vergleichen lässt.
- **Aussortieren:** Standardmäßig tippst du schlechte Fotos an, sie bekommen ein rotes X; alles ohne X bleibt. In den Einstellungen lässt sich auf „Behalten“ umstellen (die besten antippen, Haken). Der Hauptbutton („2 aussortieren“, „Alle behalten“) speichert die Kollektion; würde dabei kein Foto übrig bleiben, fragt die App nach. „Überspringen“ lässt sie offen. Der Rückgängig-Pfeil oben rechts stellt die zuletzt gespeicherte Kollektion wieder her.
- **Hell und Dunkel:** folgt automatisch der Systemeinstellung.
- **Sprachen:** Englisch (Standard), Deutsch, Spanisch, Französisch, Italienisch, Portugiesisch, Niederländisch, Polnisch und Japanisch, je nach Systemsprache. Die Texte liegen in `app/src/main/res/values*/strings.xml`; außer Deutsch und Englisch sind sie maschinell übersetzt, Korrekturen sind willkommen.
- **Aufräumen:** Behaltene Fotos bleiben unverändert an ihrem Ort. Aussortierte verschiebt Twinpic nach Bestätigung durch Android in den System-Papierkorb, wo sie sich 30 Tage lang wiederherstellen lassen. Die Zusammenfassung zeigt vorher, wie viel Speicher frei wird, danach gibt es ein kleines Feuerwerk.
- **Statistik:** In den Einstellungen stehen freigegebener Speicher, verschobene Fotos und durchgesehene Kollektionen.
- **Schneller Start:** Die Bild-Fingerabdrücke werden gespeichert, die Tagesliste muss nach dem ersten Mal nur neue oder bearbeitete Fotos analysieren. Entscheidungen zu Fotos, die außerhalb der App gelöscht wurden, werden automatisch vergessen.
- **Tablet und Querformat:** Fotos links, Zoom-Panel und Buttons rechts; die Tagesliste nutzt mehrere Spalten.

## Installation

Voraussetzung: Android 11 oder neuer, 64-Bit-ARM-Gerät (praktisch alle aktuellen Smartphones).

1. APK bauen (siehe unten) oder aus einem Release laden.
2. Auf dem Handy öffnen und die Installation aus unbekannten Quellen erlauben.
3. Beim ersten Start führt eine kurze Einführung durch die App:
   - **Fotozugriff** mit Begründung: zum Finden ähnlicher Bilder. Unter Android 14+ geht auch eine Auswahl, die sich später über „Mehr freigeben“ erweitern lässt.
   - **Alben:** welche Alben aufgeräumt werden sollen.

## Bauen

Benötigt JDK 17+ und das Android SDK (Platform 36).

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties   # Pfad zu deinem SDK
./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Ohne eigenen Schlüssel wird das Release-Build mit dem Debug-Schlüssel signiert, damit es sich direkt installieren lässt. Mit den Umgebungsvariablen `TWINPIC_KEYSTORE`, `TWINPIC_KEYSTORE_PASSWORD`, `TWINPIC_KEY_ALIAS` und `TWINPIC_KEY_PASSWORD` wird mit dem eigenen Upload-Schlüssel signiert (`./gradlew bundleRelease` für Google Play).

## Testen und Fehlersuche

- **Tests:** `./gradlew testDebugUnitTest` prüft Gruppierung, Warnhinweise, Zoom-Berechnung und das Speichern der Entscheidungen in beiden Modi. Der Workflow **Tests** führt sie bei jedem Push aus (JDK 21 wegen Robolectric).
- **Debug-Version:** `./gradlew assembleDebug` baut „Twinpic Debug“ mit grauem Icon und eigener App-ID, installierbar neben der normalen App. Sie meldet langsame Zugriffe auf dem Hauptthread im Log (`adb logcat`).
- **Verschleierung (R8):** Release-Builds sind mit R8 verkleinert und verschleiert. Die Zuordnungsdatei steckt im App Bundle, die Play Console zeigt Abstürze damit lesbar an. Für geteilte Fehlerberichte liegt sie beim Release-Workflow als `twinpic-<version>-mapping.txt`; lesbar machen mit `retrace mapping.txt bericht.txt` aus den Android-SDK-Kommandozeilentools.
- **Fehlerberichte:** Stürzt die App ab, speichert sie den Fehler lokal und bietet beim nächsten Start an, ihn über das Teilen-Menü zu senden (Mail, Messenger). Ohne Zustimmung verlässt nichts das Gerät, die App braucht dafür keine Internet-Berechtigung. Bei Installationen aus dem Play Store kommen Abstürze außerdem über Android Vitals in die Play Console.

## Veröffentlichen

Der Workflow **Release** baut bei jedem Tag `v*` das signierte App Bundle und die APK. Schlüssel, Secrets und die Schritte in der Play Console: [docs/release.md](docs/release.md). Store-Texte und -Grafiken: [docs/store/](docs/store/listing.md). Datenschutzerklärung: [docs/privacy.md](docs/privacy.md).

## Projektstruktur

- `app/src/main/java/app/twinpic/`
  - `AppViewModel.kt`: Zustand, Navigation, Entscheidungen, Zoom
  - `analysis/`: Gesichtserkennung, Schärfe, Bild-Hash, Gruppierung in Kollektionen
  - `data/`: MediaStore-Zugriff (Fotos, Alben, Papierkorb), gespeicherte Entscheidungen
  - `image/`: Laden und Cachen der Bilder
  - `ui/`: Compose-Oberfläche (Einführung, Alben, Einstellungen, Tage, Kollektion mit Zoom-Panel, Zusammenfassung, eigene Icons)
- `app/src/test/`: Screenshot-Tests (Roborazzi) mit synthetischen Beispielbildern, auch für die Store-Grafiken
- `.github/workflows/`: Tests, Screenshots rendern, Release bauen
- `tools/make_demo_images.py`: erzeugt die Beispielbilder (gezeichnet, keine echten Personen)

## Screenshots neu erzeugen

Auf GitHub: unter „Actions“ den Workflow **Screenshots** manuell starten. Er rendert die Bilder und committet sie nach `docs/screenshots/` (Deutsch), die Store-Grafiken (Icon, Titelbilder, Screenshots im Format 9:16 auf Deutsch und Englisch) nach `docs/store/`.

Lokal (JDK 21):

```bash
python3 tools/make_demo_images.py      # nur nötig, wenn sich die Beispielbilder ändern sollen
./gradlew recordRoborazziDebug         # schreibt nach docs/screenshots/ und docs/store/
```

## Lizenz

[Mozilla Public License 2.0](LICENSE). Twinpic darf kostenlos genutzt, verändert und weitergegeben werden; Änderungen an den Dateien des Projekts müssen dabei wieder unter der MPL veröffentlicht werden.

Die Gesichtserkennung nutzt [Google ML Kit](https://developers.google.com/ml-kit), das unter den Bedingungen von Google steht.
