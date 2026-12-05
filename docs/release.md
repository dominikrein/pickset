# Veröffentlichen bei Google Play

## 1. Upload-Schlüssel anlegen (einmalig)

Auf dem eigenen Rechner mit installiertem JDK:

```bash
keytool -genkeypair -v -keystore pickset-upload.jks -alias upload \
  -keyalg RSA -keysize 4096 -validity 10000
```

Die Datei `pickset-upload.jks` und die Passwörter sicher aufbewahren (Passwortmanager) und **niemals ins Repository legen**. Geht der Upload-Schlüssel verloren, lässt er sich bei Google zurücksetzen, weil Google die App selbst signiert (Play App Signing).

## 2. Schlüssel als GitHub-Secrets hinterlegen

Unter *Settings → Secrets and variables → Actions* oder mit der GitHub CLI:

```bash
base64 -w0 pickset-upload.jks | gh secret set PICKSET_KEYSTORE_BASE64 -R dominikrein/pickset
gh secret set PICKSET_KEYSTORE_PASSWORD -R dominikrein/pickset
gh secret set PICKSET_KEY_ALIAS -R dominikrein/pickset      # upload
gh secret set PICKSET_KEY_PASSWORD -R dominikrein/pickset
```

(Unter macOS `base64 -i pickset-upload.jks` statt `base64 -w0`.)

## 3. Release bauen

Einen Tag pushen oder den Workflow **Release** manuell starten:

```bash
git tag v0.1.0 && git push origin v0.1.0
```

Der Workflow baut das signierte App Bundle (`.aab`, für Google Play) und die APK. Beides liegt als Artefakt am Workflow-Lauf; bei einem Tag wird die APK zusätzlich als GitHub-Release veröffentlicht. Die Versionsnummer für Google Play (`versionCode`) ist die fortlaufende Nummer des Workflow-Laufs.

Lokal geht es auch, mit denselben Umgebungsvariablen:

```bash
export PICKSET_KEYSTORE=/pfad/zu/pickset-upload.jks PICKSET_KEY_ALIAS=upload
export PICKSET_KEYSTORE_PASSWORD=… PICKSET_KEY_PASSWORD=…
export PICKSET_VERSION_CODE=2 PICKSET_VERSION_NAME=0.1.1
./gradlew bundleRelease
```

Ohne diese Variablen wird mit dem Debug-Schlüssel signiert (nur zum direkten Installieren).

## 4. Play Console

1. Entwicklerkonto anlegen (einmalig 25 US-Dollar, Identitätsprüfung).
2. App erstellen: Name, Sprache Deutsch, App, kostenlos.
3. Texte, Grafiken und Angaben aus [store/listing.md](store/listing.md) übernehmen, Datenschutzerklärung verlinken.
4. Formulare ausfüllen: Datensicherheit, Altersfreigabe, Zielgruppe, Werbung, Fotoberechtigung.
5. Play App Signing aktivieren und das `.aab` in einen Test-Track hochladen.
6. Private Konten: mindestens 12 Tester müssen die App 14 Tage lang im geschlossenen Test installiert haben, bevor die Veröffentlichung in Produktion beantragt werden kann.
7. Produktionszugriff beantragen und veröffentlichen.

Für jedes Update: neuen Tag pushen, `.aab` aus dem Workflow-Lauf hochladen.
