# Cockpit-Kompatibilität – 22. November 2026

## Ergebnis und nutzbare Kombination

Der vertikal gespiegelte Zahlentext aus [Issue #51](https://github.com/TeutonStudio/CC-Aeroworks/issues/51) ist korrigiert. Der Absturz aus [Issue #50](https://github.com/TeutonStudio/CC-Aeroworks/issues/50) ist mit dem bisherigen Code und der offiziellen Create:-Radars-5.0.3-JAR reproduziert. Ein neuer Bytecode-Guard schaltet die alte CC-Radar-Integration bei inkompatibler API vollständig ab. Das ist ein Absturzschutz; das CC-Cockpitradar ist nicht auf die neue Radar-API portiert.

Für die CC-Radarquelle bleibt **Create: Radars 0.4.9.4-1.21.1** die geprüfte Variante. **TeutonLib 1.6.3 + Sable 2.0.6 + Simulated 1.3.2** bestehen die unten beschriebenen Einzel- und Integrationstests. Keine produktive Instanz, Welt oder Modpack-Pin wurde aktualisiert.

Quellbasis: `d8a61e9` mit lokalen Änderungen. Der vollständige SHA-256-Dateibestand einschließlich der neuen, noch nicht eingecheckten Quellen steht lokal unter `build/compat-audit-20261122/source-state.json`.

## Nachgewiesene Fehler und Lösungen

### Radar-Absturz

Originalartefakt: [Create: Radars 5.0.3-1.21.1](https://modrinth.com/mod/create-radars/version/5.0.3-1.21.1), Version-ID `q723aMHO`. Download gegen den vom Publisher gelieferten SHA-512 geprüft.

Der isolierte Server mit dem ursprünglichen CC-Aeroworks 1.5.5 scheitert beim Mixin auf `DataLinkBlockItem.getFilterTarget(...)` mit `InvalidInjectionException`. In der tatsächlichen 5.0.3-JAR liegt die Klassifizierung unter `DataLinkBlockItem$FilterTarget.from(...)`. Zusätzlich hat `MonitorRenderer.renderRadarDisplay(...)` eine andere Signatur. Ein Austausch allein des Methodennamens wäre daher keine vollständige Reparatur.

`RadarRuntimeContract` prüft Ressourcen und Klassenbytes ohne `Class.forName`, einschließlich Deskriptor, statischer Methode und erstem `instanceof MonitorBlockEntity`. Das Mixin-Plugin und der Radar-Einstiegspunkt verwenden dieselbe Prüfung. Abweichende APIs aktivieren weder alte Radar-Mixins noch Radarquellen, Netzwerkregistrierung oder Radar-Renderer. Die Warnung nennt den Grund und die unterstützte Variante.

Der vorherige Fehlstart liegt unter `build/compat-audit-20261122/baseline-radars503.log`. Die sechs neuen Guard-Tests prüfen Abwesenheit, den gültigen Vertrag, umbenannte Methoden, verschobene `instanceof`-Ordinale, eine fehlende Radar-API und beschädigte Klassenbytes.

### Vertikal gespiegelte Zahlen

Die sieben Segmentpositionen verwendeten die falsche Z-Richtung für die Oberkante des Pultdisplays. `DeskDisplayModels` ordnet obere Segmente jetzt Socket-lokal negativem Z und untere Segmente positivem Z zu. Beide Displaygrößen und beide Tiers verwenden diese Geometrie. Pixel- und Touch-Koordinaten wurden nicht geändert.

Der neue Test mit den asymmetrischen Ziffern `42` schlägt vor der Korrektur fehl; XML und Log sind unter `build/compat-audit-20261122/display-before.*` erhalten. Nach der Korrektur besteht er. Der echte Client wurde separat mit aktivem Flywheel (`flywheel:indirect`) und mit bestätigtem Fallback (`flywheel:off`) gestartet. Beide Aufnahmen wurden visuell geprüft; die Zahlen sind aufrecht.

### Zusätzlicher Befund im Flywheel-Farbpfad

Der Vergleich beider echter Clientaufnahmen zeigte: Flywheel verwendete auch für erweiterte Anzeigen die normalen orangefarbenen Segmentmodelle und ignorierte die Displayfarbe. Der Cache-Schlüssel berücksichtigte weder den Modul-Tier noch die Farbe. `ConsoleVisualMixin` verwendet jetzt dieselben tintbaren Modelle wie der Fallback, setzt die Instanzfarbe und erneuert Elemente auch bei reinen Farb- oder Moduländerungen. Die Clientprobe setzt nach der Nahaufnahme bei unverändertem Text `42` die Farbe auf Magenta und zeichnet das Ergebnis separat auf. **PASS in beiden Renderpfaden:** In derselben Bildregion sind vor dem Wechsel jeweils 636 cyanfarbene und keine magentafarbenen Segmentpixel sichtbar, danach keine cyanfarbenen und 636 magentafarbene Pixel. Visuelle Sichtprüfung und maschinenlesbarer Nachweis: `compat-audit-20261122/display-color-pixels.json`; Aufnahmen unter `cockpit-audit/client-final-{flywheel,fallback}/game/screenshots/`.

## Ausgeführte Prüfungen

Basis: Java 21.0.7, Minecraft 1.21.1, NeoForge 21.1.251, Create 6.0.10, Aeroworks 1.5.0, Aeronautics/Simulated 1.3.2, Sable 2.0.6, CC:Tweaked 1.120.2.

| Prüfung | Ergebnis | Nachweis unter `build/` |
|---|---|---|
| CC-Aeroworks: 175 JUnit-Tests | PASS, keine Fehler/übersprungenen Tests | `test-results/test/`, `compat-audit-20261122/color-fix-build.log` |
| CC-Aeroworks: 35 erforderliche GameTests | PASS | `compat-audit-20261122/final-build-gametests.log` |
| TeutonLib: 191 JUnit-Tests, frisch ohne Testcache ausgeführt | PASS, keine Fehler/übersprungenen Tests | `../TeutonLib/build/test-results/test/`, `compat-audit-20261122/teutonlib-fresh-tests.log` |
| 32 vorhandene `verify-*.py` | PASS | `compat-audit-20261122/static-checks/` |
| Beide Lua-Suites | PASS | `compat-audit-20261122/lua-tests.log` |
| TeutonLib Docking: 115 Anordnungen, Transfer, Geometrie, Persistenz, Signale, Originalmodus | PASS | `compat-audit-20261122/teutonlib-server-all.json` |
| TeutonLib Motorenergie: 36 Anordnungen, 252 Seitenabfragen, FE-Quelle, Flux Point | PASS | gleicher Bericht |
| Live-Konfiguration, Serverneustart, Chunk-Entladen und erneutes Laden | PASS | gleicher Bericht, insgesamt 46 Prüfprotokolle |
| Server: Radars 0.4.9.4 + TeutonLib 1.6.3 | PASS, Radarvertrag aktiv | `cockpit-audit/legacy-163-pass/result.json` |
| Server: Radars 5.0.3 + TeutonLib 1.6.3 | PASS, alte CC-Radar-Integration deaktiviert | `cockpit-audit/radars-503/result.json` |
| Server: Radars 5.1.1 + TeutonLib 1.6.3 | PASS, alte CC-Radar-Integration deaktiviert | `cockpit-audit/radars-511/result.json` |
| Server ohne Radar | PASS, Radar-Mixins nicht angewandt | `cockpit-audit/no-radar/result.json` |
| Client mit Radars 0.4.9.4, Flywheel aktiv | PASS | `cockpit-audit/client-final-flywheel/result.json` und Screenshot |
| Client mit Radars 0.4.9.4, Flywheel aus | PASS | `cockpit-audit/client-final-fallback/result.json` und Screenshot |
| Client mit Radars 5.0.3 | PASS für Start und numerische Anzeigen, keine CC-Radarquelle | `cockpit-audit/client-radars-503/result.json` |

Die Cockpit-Funktionsprobe montiert vier Displayvarianten, setzt `42` über dieselbe Service-Methode wie die Lua-API und prüft das erneute Laden der Blockentity-NBT. Mit dem alten Radar wird der echte native Klassifizierer aufgerufen: normale Displays werden abgelehnt, erweiterte als `MONITOR` angenommen. Bei neuen oder fehlenden Radar-APIs wird geprüft, dass die alte Radar-State-Schnittstelle nicht in das Pult injiziert wurde. Alle erfolgreichen Serverläufe wurden regulär mit `stop` beendet, Exitcode 0.

## Vollpack-Testkopie

Der erste Development-Versuch nur mit den Fremdmod-JARs war als Vollpackumgebung unvollständig: TerrA selbst fehlte. Dadurch trat die bereits im Projekt dokumentierte doppelte Registrierung von `ae2:citizen_terminal` wieder auf. Das ist kein Nachweis einer TeutonLib-Regression. Beleg: `cockpit-audit/full-pack-163/`.

Die native Testkopie verwendet die vorhandene offizielle NeoForge-21.1.251-Serverinstallation, die 405 JARs des Serverprofils, die hier geprüften CC-/TeutonLib-Artefakte, TerrA 0.1.0, KotlinForForge 5.11.0 sowie einen separat gepackten Testmod: **407 reguläre Mod-JARs und ein Testfixture**. Die Originalartefakte bleiben unverändert. Jede kopierte JAR wird im JSON-Bericht mit SHA-256 erfasst.

Der TerrA-Patch für das Citizen-Terminal greift in dieser vollständigen Umgebung nachweislich. Der erste native Lauf erreicht `Done`, überschreitet anschließend jedoch die zehnsekündige Antwortfrist des Test-RCON-Clients. Er ist deshalb ausdrücklich kein bestandener Funktionstest. Auch die verlängerte RCON-Prüfung erhält leere Antworten und wird nicht als PASS gewertet. Die abschließende Prüfung läuft deshalb direkt im Server-Testmod und schreibt eine Ergebnisdatei; sie hängt nicht von der RCON-Ausgabe ab.

**Abschließendes Vollpack-Ergebnis: PASS.** `cockpit-audit/native-full-pack-163-auto/result.json` bestätigt den Weltstart, Montage und Zahlenwert aller vier Displayvarianten, NBT-Wiederherstellung sowie die native Radar-Klassifizierung. Der Server wurde regulär aus dem Testmod beendet, Exit 0. Die geprüfte Mischung verwendet die ursprüngliche Packversion KotlinForForge 5.11.0. Die vollständigen Artefakthashes und das Protokoll bleiben im selben Verzeichnis.

## Artefakte und Grenzen

Lokale, unveröffentlichte Test-JAR: `build/cockpit-audit/cc-aeroworks-1.5.5-cockpit-fixes.jar`. Ihre Modmetadaten bleiben bei 1.5.5; sie ersetzt in einer Testinstanz die vorhandene CC-Aeroworks-JAR. Die zusätzlichen Testmod-Klassen und fremde Mod-JARs sind nicht enthalten.

| Artefakt | SHA-256 |
|---|---|
| CC-Aeroworks mit den lokalen Korrekturen | `a0c4ed2fe3d56225521b6b1337c705bbfb29b504c3829fde1b12f80537b80106` |
| TeutonLib 1.6.3, identisch mit dem [veröffentlichten Release](https://github.com/TeutonStudio/TeutonLib/releases/tag/v1.6.3) | `8cfb3660c6d9ebdf9f57efb17eea39a1efd8ef0e84a3dad7255b7a7bd55424d5` |
| Radars 5.0.3 | `fb493b9a6f4306f27c991d9e521a5f9832d98f9bf8666da03ab201da57514028` |
| Radars 5.1.1 | `3086810bda3a25c60362c0c74ce4f342b8583e70660f1a0af2ee63f9429defcc` |

Radars 5.1.1 erklärt außerdem CBC: Firepower Components bis einschließlich 0.4.4 in seinen eigenen Metadaten für inkompatibel. Genau 0.4.4 steht im vorhandenen Pack. Ein Pack-Upgrade auf 5.1.1 wäre daher auch unabhängig von CC-Aeroworks keine freigegebene Kombination.

Der Farbfix wurde nach der nativen Serverprobe ergänzt. Der binäre Vergleich `compat-audit-20261122/native-vs-final-artifact.json` bestätigt, dass ausschließlich zwei Klassen unter `mixin/client/ConsoleVisualMixin` geändert wurden; der Common-/Servercode der abschließenden JAR ist bytegleich mit dem erfolgreich geprüften nativen Artefakt.

Das ist keine vollständige Release-Abnahme der gesamten manuellen Matrix. Flugtests mit bewegtem Sable-Cockpit, Mehrspielerbetrieb, Dauerbetrieb und Performance wurden hier nicht vollständig geprüft. Vorhandene Fremdmod-Rezept-, Ressourcen- und optionale Mixin-Diagnosen sind in den Logs erhalten; ein bestandener Test bedeutet kein vollständig fehlerfreies Fremdmod-Log.
