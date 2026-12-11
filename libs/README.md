# Lokale Mod-Abhängigkeiten

Die Fremdmods in diesem Verzeichnis werden **nicht** durch CC-Aeroworks verteilt. Beschaffe sie ausschließlich über die offiziellen Projektseiten und beachte deren Lizenzen. Lege keine fremden JARs in Git ab.

## Standardverzeichnis

Der Build liest standardmäßig `libs/`. Ein anderer absoluter oder projektrelativer Pfad kann gesetzt werden:

```bash
./gradlew -Pmod_dependency_dir=/pfad/zu/cc-aeroworks-mods verifyModDependencies
```

Unter Windows:

```bat
gradlew.bat -Pmod_dependency_dir=C:\mods\cc-aeroworks verifyModDependencies
```

## Abhängigkeiten

| Mod | Mod-ID | Version | Status |
|---|---|---:|---|
| TeutonLib | `teutonlib` | 1.6.4 | erforderlich, Client und Server |
| Create | `create` | 6.0.10 | erforderlich |
| Create: Aeronautics | `aeronautics` | 1.3.2 | erforderlich |
| Create: Aeroworks | `aeroworks` | 1.5.0 | erforderlich |
| CC: Tweaked | `computercraft` | 1.120.2 | erforderlich |
| Sable | `sable` | 2.0.6 | erforderlich |
| Drive By Wire | `drivebywire` | 0.3.0 | optional; 0.2.9 bleibt unterstützt |
| CC: Terminals | `ccterminals` | 0.1.1 | optional; nicht programmierbare Bedienstation im Pult-/Stand-Slot |
| Create: Radars | `create_radar` | 0.4.9.4-1.21.1 | automatisch für Entwicklungsruns |
| Create: Train Functionality | `create_train_functionality` | 0.1.47 | optional, automatisch für Entwicklungsruns |
| Create Big Cannons | `createbigcannons` | 5.11.7 | optional, automatisch für Entwicklungsruns |
| Ritchie's Projectile Library | `ritchiesprojectilelib` | 2.1.2 | CBC-Laufzeitbibliothek, automatisch für Entwicklungsruns |
| Just Enough Items | `jei` | 19.39.0.372 | Entwicklungswerkzeug, automatisch nur für `runClient` |
| Neat | `neat` | 1.21-47-NEOFORGE | Lebensleisten-Overlay, automatisch nur für `runClient` |

Das offizielle Create-Aeronautics-Artefakt für diese Baseline heißt:

```text
create-aeronautics-bundled-1.21.1-1.3.2.jar
```

Create Aeronautics benötigt neben Create auch Sable zur Laufzeit. Sable ist daher für den Baseline-Client und -Server ein Pflichtartefakt.

Create: Radars benötigt in der verwendeten 1.21.1-Laufzeit Create Big Cannons. CBC benötigt wiederum Ritchie's Projectile Library. `runClient` und die übrigen lokalen Gradle-Runtime-Classpaths lösen deshalb alle drei Artefakte automatisch über CurseMaven als `localRuntime` auf. Versionen und CurseForge-Datei-IDs sind in `gradle.properties` festgelegt.

Die optionale Kompatibilität mit Create: Train Functionality ist wegen des internen Dashboard-Controller-Lesepfads exakt auf Version 0.1.47 festgelegt. Gradle löst das offizielle Artefakt für lokale Laufzeiten über CurseMaven auf; ein zusätzliches lokales CTF-JAR wird aus dem allgemeinen `fileTree` ausgeschlossen, damit es nicht doppelt geladen wird.

JEI wird zusätzlich über das offizielle BlameJared-Maven und Neat über CurseMaven ausschließlich in den zusätzlichen Runtime-Classpath von `runClient` geladen. Die geprüfte JEI-Version `19.39.0.372` bleibt auch mit der Projektbasis NeoForge `21.1.251` kompatibel. JEI ermöglicht die manuelle Kontrolle der Crafting- und Create-Verarbeitungsrezepte; Neat ergänzt Lebensleisten über Kreaturen. Beide sind reine Entwicklungswerkzeuge und keine veröffentlichten CC-Aeroworks-Abhängigkeiten.

Manuell in `libs/` abgelegte offizielle JARs für Create: Radars, Create Big Cannons, Ritchie's Projectile Library, JEI oder Neat werden aus dem allgemeinen Datei-Classpath ausgeschlossen, damit ihre Mod-IDs nicht doppelt geladen werden. Die veröffentlichte CC-Aeroworks-Mod bettet keines dieser Artefakte ein.

Die maschinenlesbaren Dateimuster und bekannte offizielle Beispieldateinamen stehen in [`dependencies.json`](dependencies.json). Dateinamen dürfen den üblichen Plattformzusatz enthalten, müssen aber Modname und Version eindeutig enthalten. Source-, API- oder Development-JARs sind nicht zulässig.

## Prüfsummen

`dependencies.json` unterstützt pro Artefakt eine feste SHA-256-Prüfsumme. TeutonLib 1.6.4 ist auf die SHA-256 der mit NeoForge 21.1.251 geprüften JAR festgelegt. Wo mehrere offizielle Artefakte lokal zulässig sind, kann die lokale Prüfsumme `null` bleiben und der CI-Build sein konkretes Artefakt über `ciSha256` festlegen.

```bash
sha256sum libs/*.jar
```

```powershell
Get-FileHash -Algorithm SHA256 .\libs\*.jar
```

## Geschützter GitHub-Vollbuild

Der Vollbuild läuft bei Pushes auf `release/**`, für Pull Requests aus Release-Zweigen desselben Repositorys und bei einem manuellen Start mit `full_build=true`. Der Runner lädt die Pflichtabhängigkeiten und die für die Spieltests nötigen optionalen Artefakte direkt von ihren offiziellen Quellen. Er prüft jede Datei anhand ihrer SHA-256 und speichert sie im temporären Arbeitsverzeichnis. Die Veröffentlichungsprüfung archiviert die CC-Aeroworks-JARs und Testprotokolle.

```bash
python3 tools/fetch-ci-dependencies.py --check
python3 tools/fetch-ci-dependencies.py --output-dir "$(mktemp -d)/mods"
```

## CC:Tweaked-Kompatibilitätstest

CC:Tweaked 1.119.0 wird als untere unterstützte Version in einem **separaten** Abhängigkeitsverzeichnis getestet. Lege 1.119.0 und 1.120.2 niemals gleichzeitig in denselben Classpath.

```bash
./gradlew -Pmod_dependency_dir=libs-cc-1.119 clean test build
```

## Erwartete Befehle

```bash
./gradlew verifyModDependencies
./gradlew clean test build
./gradlew runClient
```

Fehlt ein Pflichtartefakt oder passen mehrere Dateien auf dasselbe Muster, bricht `verifyModDependencies` mit einer gezielten Meldung ab. Optionale lokale Artefakte werden geprüft, sobald eine passende JAR vorhanden ist. Create: Radars, Create: Train Functionality, Create Big Cannons, Ritchie's Projectile Library, JEI und Neat benötigen für `runClient` keine lokalen Dateien.

## TeutonLib-Computeroberfläche

TeutonLib **1.6.4** stellt die gemeinsamen Standard-/Quellen-/Kanalreiter, Sable-Weltgeometrie und Netzwerk-Sitzungshelfer bereit. Lege die Release-JAR `teutonlib-1.6.4.jar` in das konfigurierte Modverzeichnis. Alternativ baue das benachbarte TeutonLib-Projekt mit `./gradlew build` und kopiere diese JAR aus `build/libs/`; die Sources-JAR gehört nicht auf den Mod-Classpath. Ältere TeutonLib-Versionen genügen den aktuellen Integrations-APIs nicht.

Die gemeinsame Mindestversion ist NeoForge **21.1.251**. Die aktuellen lokalen TeutonLib-JARs 1.6.4 verlangen diese Version. Auf Pultcomputern bleiben Aeroworks-Kanäle, Gruppen, DbW-Ziele und Lua-APIs maßgeblich. Es wird kein zweiter beschreibbarer TeutonLib-Kanalbestand angelegt. Die bestehende Kanalspeicherung benötigt keine Migration. Siehe [Integration und Abnahme](../docs/teutonlib-computer-ui.md).

Die veröffentlichte Laufzeit unterstützt TeutonLib `[1.6.4,1.7.0)`. Das lokale Build-Manifest ist auf die API-Basis 1.6.4 mit fester SHA-256 gepinnt.
