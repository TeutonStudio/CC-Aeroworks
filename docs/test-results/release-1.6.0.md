# CC-Aeroworks 1.6.0 · Releaseprüfung

Prüfstand `a20d7e2b3437f1af666c2ee04e5dd4a21eff27dd` vom 11. Dezember 2026.
Getestet mit Java 21, Minecraft 1.21.1, NeoForge 21.1.251, Create 6.0.10,
Create: Aeroworks 1.5.0, CC:Tweaked 1.120.2, Sable 2.0.6,
TeutonLib 1.6.4 und Kotlin for Forge 5.11.0.

## Pultreihen, Build und JAR

- 179 Unit-Tests, 36 erforderliche Minecraft-GameTests und der Start eines separaten Dedicated Servers waren erfolgreich.
- Die GameTests decken getrennte benachbarte Reihen, die seitliche Platzierung, beide Enden einer 64er-Reihe, ein tatsächlich verbundenes 65. Segment und die Erkennung des gemeinsamen Bedienterminals durch den CC:Tweaked-Worker ab.
- Die Repository-Prüfungen, der Lua-API-Katalog und alle drei Lua-Testsuiten waren erfolgreich. CI prüft die tatsächliche Bereinigung der Override-Demo bei regulärem Ende, Programmfehler, Abbruch, belegten Kanälen und Fehlern bei der Freigabe. [GitHub Verify](https://github.com/TeutonStudio/CC-Aeroworks/actions/runs/48785592576)
- Das gebaute JAR enthält genau die vier neuen RGBA-Overlays in 64 × 64 bzw. 128 × 128, den Lua-Katalog und die Version 1.6.0 für alle drei Mod-IDs. Keine der vier Texturen stimmt mit dem früheren Overlay oder einem vollständigen Original-PNG aus Create: Aeroworks 1.5.0 überein. Das JAR enthält weder die Extraktionsskripte noch eingebettete Mod-JARs.

Artefakt `build/libs/cc-aeroworks-1.6.0.jar`

SHA-256 `693d9ef765ccb267196f8d479786053cb072313296ca881c967a24b56c3cc69f`

## Spielprüfungen

- Resourcepacks: Der Client zeigte die Standardakzente, gab der eigenen Aeroworks-Pulttextur und den eigenen CC-Block- und Itemmodellen für den Ständer Vorrang und stellte die Standardakzente beim Entfernen der Packs wieder her. Der Wechsel lief in einer geöffneten Testwelt.
- Issue #51: `setDisplayNumber` zeigte `42` auf kleinen und großen Normal- und Advanced-Anzeigen aufrecht. Bestätigt bei `flywheel:indirect` und `flywheel:off`. [Issue #51](https://github.com/TeutonStudio/CC-Aeroworks/issues/51)
- Issue #50: Die offizielle Create:-Radars-JAR 5.0.3 lässt den Adapter deaktiviert und gewöhnliche Anzeigen funktionieren weiter. Bei 5.1.1 funktionieren der native Monitorpfad, Filterung und Kontaktwahl. [Issue #50](https://github.com/TeutonStudio/CC-Aeroworks/issues/50)
- GraphStudio und CCVisual: Je ein direkter Lua- und ein Graphpack-Lauf am verkabelten und eingebetteten Pult lieferten `42` mit genau einem Schreibaufruf. Der gebundene Touch-Handler deckte Tippen, Zeichnen und die Rasterrückgaben ab. Die 13 Original-Demos und sechs typisierten Beispiele kompilierten als Graphpack in Cobalt. [Pult-Demos und Screenshots](https://github.com/TeutonStudio/CC-Aeroworks/wiki/GraphStudio-und-CCVisual)
- Beim ersten erneuten GraphStudio-Clientstart meldete Create im ModDev-Client unbenutzte Registrate-Callbacks. Der Lauf blieb vor der Weltinitialisierung stehen. Derselbe Build und dieselben Abhängigkeiten bestanden in einer zweiten isolierten Testwelt alle vier Exportläufe und beide Touch-Callbacks. Die Ursache des einmalig beobachteten Startfehlers bleibt offen.

Der vollständige lokale GraphStudio-Build bestand 23 Projekt- und 418 Adaptertests sowie 39 JVM-Browser-Austauschfälle. Der CCVisual-Build meldete 167 erfolgreiche und zwei übersprungene optionale Tests. [GraphStudio-Prüflauf auf GitHub](https://github.com/TeutonStudio/.github/actions/runs/48785407227)

Lokale Vollprotokolle und Screenshots liegen in `build/test-results/release-1.6.0/` und den `release-160-*`-Profilen unter `build/cockpit-audit/`.

## Offene Voraussetzungen für die Veröffentlichung

- Das JAR erfordert TeutonLib ab **1.6.4** und unter **1.7.0**. Die verwendete 1.6.4-JAR ist lokal vorhanden. Auf GitHub ist **1.6.3** der neueste veröffentlichte TeutonLib-Release. [TeutonLib-Releases](https://github.com/TeutonStudio/TeutonLib/releases)
- Der geschützte GitHub-Vollbuild benötigt das zugängliche Abhängigkeitspaket und dessen SHA-256. Die Konfiguration für das Paket ist im Repository und als freigegebenes Organisations-Secret nicht vorhanden. Lokale Builds und Spieltests verwendeten die vorhandenen, geprüften JARs.
- Die Pult-Demos sind im GraphStudio-Entwicklungszweig. Die öffentliche GitHub-Pages-Version folgt `main`. [GraphStudio-Entwicklungszweig](https://github.com/TeutonStudio/.github/tree/graphstudio/declarative-lua-rebuild/graphstudio)
