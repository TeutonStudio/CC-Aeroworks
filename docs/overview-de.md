# CC-Aeroworks

Technische Übersicht zum Quellstand CC-Aeroworks 1.6.0. Für veröffentlichte Builds gelten die Versionsbereiche der jeweiligen Release-Metadaten.

CC-Aeroworks verbindet **Create: Aeroworks Control Desks** mit **CC:Tweaked** und macht aus einer Reihe von Steuerungspulten ein programmierbares Cockpit-Netzwerk. Die Mod ergänzt gemeinsame Geräteslots für Computer oder geschützte Bedienterminals, adressierbare Desk-Peripherals, eine netzwerkweite Lua-API, programmierbare Displays, Touch-/Draw-Eingabe, Create-Telemetrie, steuerbare Kanäle sowie optionale Create:-Radars- und Create:-Train-Functionality-Integration.

## Kernfunktionen

- lineare Netzwerke aus normalen Aeroworks-Pulten mit einem gemeinsamen Geräteslot;
- normaler/erweiterter CC:Tweaked-Computer oder optionales CC: Terminals-Bedienterminal direkt im Pult;
- jedes Pult bleibt ein eigenes `ControlDesk`-Peripheral mit eigener Position, Modulen und Displays;
- globale APIs für eingebettete Computer: `peripherals`, `channels`, `controls`, `wires` und `telemetry`;
- kleine und große programmierbare Displaymodule mit Text-, Zahlen- und Pixelmodus;
- Touch-/Draw-Eingabe auf erweiterten kleinen und großen Displays mit erweitertem Computer über einen frei beweglichen 3D-Zeiger;
- Create Display Links als strukturierte Informationsquellen für Tank-, Lager- und weitere Telemetriedaten;
- optionale Create:-Radars-Kompatibilität mit nativen Data-Link-Endpunkten;
- optionale Create:-Train-Functionality-Kompatibilität mit expliziten Zugkanälen und einem CC:Tweaked-Dashboard-Controller-Peripheral;
- integriertes Manual/API-Nachschlagewerk und lokalisierte Create-Ponder-Erklärungen.

## Pultnetzwerke

Steuerungspulte bilden explizite lineare Reihen mit einer persistenten `assemblyId`. Zum Erweitern einen kompatiblen Block in der Hand halten und den Create-Pfeil am linken oder rechten Reihenende anklicken; direktes seitliches Platzieren übernimmt dieselbe Reihe ebenfalls. Schleichen beim Platzieren beginnt immer eine neue Reihe. Dadurch dürfen gleich ausgerichtete Pulte unmittelbar nebeneinanderstehen, ohne Computer, Displays oder Peripheral-Graphen zu verbinden. Desk und Copycat Desk gehören zur Desk-Familie, Control Stand und Copycat Stand zur Stand-Familie.

Create-Zugsteuerungen und Create-Vorrichtungs-Steuerungen, die an die linke oder rechte Seite eines Bodenpults beziehungsweise Steuerstands gesetzt werden, übernehmen dessen Ausrichtung, Chassis und Skin. Beide dürfen gemischt Pultabschnitte derselben Geometriefamilie verbinden. Ohne verbleibendes passendes Pult kehrt die komplette zusammenhängende Steuerungsgruppe zur nativen Create-Darstellung zurück. Deckenpulte integrieren keine Create-Steuerung.

Copycat-Frame und -Panel sind Reihenstile. Eine Änderung wird nur bei vollständig geladener Reihe ausgeführt und kostet pro sichtbarem Segment und aktiver Zone einen passenden Materialblock. Abbau und Entfernen geben die je Segment gespeicherten Materialien exakt zurück; Creative erzeugt keine Rückgaben.

Jedes echte Pult bleibt ein eigenes Peripheral vom Typ `ControlDesk`. Integrierte Create-Steuerungen sind physische Brückensegmente ohne Desk-ID oder Modul-Sockets. Die Vorrichtungs-Steuerung erscheint zusätzlich als `ContraptionControl`; stationär auch an externen Computern und Modems. Die Netzwerkauflösung lädt keine Chunks nach und ist auf 64 vollständig geladene physische Segmente einschließlich beider Create-Steuerungen begrenzt.

Auf gewöhnlichen bewegten Create-Contraptions startet die standardmäßig aktive mobile Laufzeit den eingebetteten Computer mit derselben Computer-ID, Dateien, Familie, Terminalgröße und Stromlage neu. `peripherals.getNetwork().space` ist dort `contraption`; Handles melden Entity-UUID, lokale und projizierte Weltposition. `telemetry` liefert Position, Rotation, Geschwindigkeit und Mounted-Storage-Belegung der Contraption; stationäre Weltziele werden mobil ausdrücklich als nicht verfügbar behandelt. Die Serveroption `mobileContraptions.enabled=false` schließt Computer, Adapter und Ausgänge fail-safe. Sable verwendet weiterhin echte Sublevel-BlockEntities.

Auf bewegten Sable-Sublevels misst TeutonLib CC:Tweaked-Funkentfernungen und normale
Modemreichweiten in sichtbaren Weltkoordinaten. `gps.locate()` und die GPS-Informationsquelle
liefern dadurch nach einem erfolgreichen Fix die globale Weltposition; die Quelle benötigt
weiterhin ein direkt erkennbares Funkmodem und ignoriert Hosts in echten anderen Dimensionen.

Ein externer CC:Tweaked-Computer oder ein Wired Modem arbeitet mit dem direkt angeschlossenen lokalen Pult. Zusätzliche Typnamen für die lokale Erkennung sind `control_desk`, `cc_aeroworks:control_desk` und `cc_aeroworks_control_desk`.

Beispiel: [`examples/cc/local-desk.lua`](../examples/cc/local-desk.lua)

## Computer und Bedienterminals in Steuereinheiten

Schleichen + Rechtsklick öffnet die Modulübersicht jeder normalen Steuereinheit, auch ohne Module. Sie enthält das Spielerinventar und einen gemeinsamen Geräteslot für die gesamte Reihe. Dieser nimmt einen normalen/erweiterten CC:Tweaked-Computer oder bei installierter Mod CC: Terminals 0.1.1 ein normales/erweitertes Terminal auf. Der Computer-/Terminalknopf öffnet die jeweilige Oberfläche. Einsetzen und Entnehmen unterstützen Shift-Klick. Ein normaler Rechtsklick bedient weiterhin montierte Steuerobjekte.

Ein Terminal führt kein CraftOS aus und besitzt keine lokal änderbaren Programme. Ein über Peripheral Link oder direkt verbundener, geschützter Computer findet das Pult zusätzlich als `terminal`, zeichnet über die CC-Terminal-API und erhält `terminal_*`-Ereignisse. Normal bedeutet monochrom mit Tastatur; erweitert ergänzt Farbe und Maus. Die Stufe erweitert also die Ein-/Ausgabe, nicht die Benutzerrechte.

Pro Reihe gibt es höchstens ein Slot-Gerät. Beim Abbau seines Trägers wandert es in das größere verbleibende Reststück, bei Gleichstand nach links. Die letzte Steuereinheit droppt das Gerät zusätzlich zum Pult. Beim Computer bleiben ID, Dateien, Label, Terminalgröße, Kapazität sowie Wire-Kanäle und Kanalgruppen erhalten. Pultmodule, Materialien und Desk-IDs bleiben an ihren jeweiligen Steuereinheiten.

Das bisherige Kombinationsrezept entfällt. Alte Computerpulte werden beim Laden, alte Computerpultitems beim Platzieren automatisch übernommen. Beim Verbinden belegter Reihen bleibt ein Computer vor einem Terminal, innerhalb derselben Geräteart die erweiterte Stufe und danach das erste Gerät in Reihenfolge; zusätzliche Geräte werden ausgeworfen.

## Lua- und Peripheral-API

Die öffentliche API ist in [`docs/cc-peripheral-api.md`](cc-peripheral-api.md) dokumentiert. Das Ingame-Manual enthält zusätzlich einen aus dem Quellcode gepflegten API-Katalog. `tools/verify-api-reference.py` vergleicht diesen Katalog mit den tatsächlichen öffentlichen Lua-Oberflächen, damit Dokumentation und Code nicht still auseinanderlaufen.

| Oberfläche | Verfügbarkeit | Zweck |
|---|---|---|
| `ControlDesk` | lokales Peripheral | Module, Inputs, Displays und Display-Bindings eines einzelnen Pults |
| `DashboardController` | lokales Peripheral, CTF 0.1.47 | Schub, Gleisrichtung, Bremse und Bahnhofshalt |
| `peripherals` | eingebetteter Computer | gesamtes Pultnetz und angrenzende CC:Tweaked-Peripherals |
| `channels` | eingebetteter Computer | bevorzugte High-Level-Steuerung über stabile Pfade |
| `controls` | eingebetteter Computer | native Aeroworks-Control-Overrides im Bereich `-15..15` |
| `wires` | eingebetteter Computer | benutzerdefinierte Redstone-/Drive-By-Wire-Kanäle im Bereich `0..15` |
| `telemetry` | eingebetteter Computer | Create-Informationsquellen und Docking-Telemetrie |
| `display` | Display-Skript | Displayzugriff aus einem gebundenen Skript |
| `touchdisplay` | Display-Skript | Displayzugriff plus Tap-/Draw-Helfer |

Die frühere globale API `aeroworks` und alte netzwerkweite `getDesk...`-Fassaden gehören nicht mehr zum öffentlichen Vertrag.

### `peripherals`

Der eingebettete Computer stellt den vollständigen Pultgraphen bereit. `peripherals.find("ControlDesk")` liefert immer alle Pulte als nach `x,y,z` adressierte Tabelle. Bei normalen Peripheral-Typen liefert `find` bei genau einem Treffer direkt das Handle und bei mehreren Treffern eine Tabelle. Wer immer eine Sammlung benötigt, verwendet `findAll(type)`.

Für Diagnose und Navigation stehen unter anderem `getTree()`, `getTypes()`, `getNetwork()`, `wrap(...)` und `refresh()` zur Verfügung. Geräte-Handles delegieren echte CC:Tweaked-Methoden einschließlich Attach-/Detach-Lifecycle, Events, Mounts und Main-Thread-Aufrufen.

Beispiel: [`examples/cc/network-basics.lua`](../examples/cc/network-basics.lua)

### `channels`, `controls` und `wires`

Neue Cockpit- und Automatisierungsskripte sollten bevorzugt `channels` verwenden. `controls` bietet die niedrigere native Aeroworks-Sicht mit signierten Werten `-15..15`. `wires` verwaltet benutzerdefinierte Redstone-/Drive-By-Wire-Ausgänge mit `0..15`. Overrides sind Laufzeitzustand und werden bei ungültigem Netzwerk oder Computer-Aus fail-safe freigegeben.

Beispiele:

- [`examples/cc/channels-demo.lua`](../examples/cc/channels-demo.lua)
- [`examples/cc/control-override-demo.lua`](../examples/cc/control-override-demo.lua)
- [`examples/cc/wires-demo.lua`](../examples/cc/wires-demo.lua)

Details:

- [`docs/wire-channels.md`](wire-channels.md)
- [`docs/control-overrides.md`](control-overrides.md)

## Programmierbare Displays

CC-Aeroworks registriert beide Displaygrößen in zwei Stufen:

- **klein** (`cc_aeroworks:small_display`): passt in kleine und große Sockets;
- **groß** (`cc_aeroworks:large_display`): passt ausschließlich in den großen Socket;
- **normal:** reine Text-, Zahlen- und Pixelanzeige mit fester Signalfarbe;
- **erweitert** (`cc_aeroworks:advanced_small_display` / `cc_aeroworks:advanced_large_display`): einstellbare Farbe und Touch-/Draw-Eingabe.

Eine mechanische Presse formt einen normalen beziehungsweise erweiterten CC:Tweaked-Monitor zum kleinen Display derselben Stufe. Ein Deployer erweitert das kleine Display mit einem `create:iron_sheet` zur großen Variante; die Stufe bleibt erhalten.

Die Displays unterstützen Text, Zahlen und frei beschreibbare Pixelraster. Die Rasterdichte wird über `display.ppb` in **Parts per Block** festgelegt. `16 PPB` entspricht der üblichen Minecraft-Texturdichte; Standard sind `256 PPB`.

Die nutzbare Oberfläche misst:

- klein: `7/16 × 7/16` Block, bei 256 PPB also `112 × 112` Pixel;
- groß: `10/16 × 7/16` Block, bei 256 PPB also `160 × 112` Pixel.

Dadurch bleiben Pixel unabhängig vom Seitenverhältnis physisch quadratisch. Programme sollten die aktuelle Größe immer dynamisch über die Display-API abfragen. Pixelzustände werden bitgepackt zusammen mit ihrer Rastergröße gespeichert. Ändert sich `display.ppb`, wird ein inkompatibler alter Rasterzustand als leeres Pixelraster behandelt und nicht versehentlich als Text interpretiert.

Beispiel: [`examples/cc/pixel-test.lua`](../examples/cc/pixel-test.lua)

### Individuelle Auflösung

Mit `display.useGlobalResolution = true` (Standard) verwenden alle Displays `display.ppb`. Bei `false` dürfen Lua-Programme die Dichte pro Display-Slot ändern:

```lua
local size = desk.setDisplayResolution("left", 32)
print(size.width, size.height, size.ppb) -- kleines Display: 14, 14, 32
```

`display.maxIndividualPpb` begrenzt individuelle Werte (Standard 256, einstellbar 16–1024). Ohne eigenen Wert gilt das Minimum aus `display.ppb` und dieser Grenze. `setDisplayResolution` akzeptiert ausschließlich ganze Zahlen zwischen 16 und der Grenze; bei globalem Modus wird ein Lua-Fehler ausgelöst. Eine Änderung leert das Pixelbild; derselbe Wert erhält es. Individuelle Werte bleiben beim Neustart und während des globalen Modus gespeichert, werden aber beim Ausbau des Displaymoduls entfernt. `getDisplaySize` liefert immer die wirksame Auflösung.

### Display-Skripte und Touch

Nur erweiterte kleine und große Displays können ein Skript als Eingabe-/Touch-Handler binden. Zusätzlich muss im aktiven Pultverbund ein erweiterter CC:Tweaked-Computer oder ein erweitertes CC: Terminals-Terminal eingesetzt sein. Normale Displays sowie normale oder fehlende Slot-Geräte erzeugen keine Touch-Ereignisse. `setDisplayColor(socket, 0xRRGGBB)` setzt die gespeicherte Text-/Pixelfarbe eines erweiterten Displays; `getDisplayColor` liest sie. In Display-Skripten stehen dieselben Aufrufe als `display.setColor(event, color)` und `display.getColor(event)` bereit. Der kombinierte Display-Eingabemodus friert die Kamera ein und bewegt einen halbtransparenten 3D-Zeiger orthogonal über die Displayfläche.

Aktuell erzeugt die Mausbedienung:

- Linksklick: `tap`;
- gehaltene rechte Maustaste: geordnete `draw`-Geste mit Start, Samples und Ende.

`touchdisplay.normalizedPosition(event)` liefert auflösungsunabhängige Koordinaten im Bereich `0..1`. Für Draw stehen zusätzlich unter anderem `drawStart`, `drawDelta`, `drawIdentity` und `drawEnded` bereit.

Details:

- [`docs/display-touch.md`](display-touch.md)
- [`wiki/Programmierbare-Displays.md`](../wiki/Programmierbare-Displays.md)
- [`examples/cc/touch-test.lua`](../examples/cc/touch-test.lua)

## Create-Display-Link-Telemetrie

Ein Create Display Link kann direkt auf einen `ComputerControlDesk` zeigen und seine Quelle als strukturierten Messwert an `telemetry` übergeben.

```text
Tank / Lager
    |
Create-Informationsquelle
    |
Display Link
    |
ComputerControlDesk
    |
telemetry
```

Strukturiert unterstützt werden unter anderem Füllstände, Item Count/List und Fluid Amount/List. CC-Aeroworks liest Create-Messwerte und Behaviours direkt; formatierte Texte wie `50%` werden nicht wieder in Zahlen zurückgeparst.

Mehrere Display Links dürfen denselben Computer als Ziel verwenden. Jede Quelle besitzt eine stabile ID, Revision und Frischeinformationen. Auf Sable basiert die Identität auf Sublevel-UUID und lokaler Linkposition.

Mit optionalem Create: Simulated kann ein Docking Connector Telemetrie-Endpunkt eines separaten Sable-Moduls sein. Dadurch kann ein Fahrzeugcomputer nach dem Verriegeln Sensoren eines Anhängers oder Tankpods auslesen, ohne dass das Remote-Modul einen eigenen CC:Tweaked-Computer benötigt.

Beispiele:

- [`examples/cc/telemetry-read.lua`](../examples/cc/telemetry-read.lua)
- [`examples/cc/telemetry-dashboard.lua`](../examples/cc/telemetry-dashboard.lua)

Details:

- [`docs/telemetry.md`](telemetry.md)
- [`docs/docking-telemetry.md`](docking-telemetry.md)

## Optionale Create:-Radars-Kompatibilität

Die Radar-Integration ist unter `de.teutonstudio.ccaeroworks.radarcompat` isoliert und wählt den Adapter für die installierte Create:-Radars-Version. 0.4.9.4 und 5.1.1 haben eigene Adapter. Bei 5.0.3 bleibt der Adapter deaktiviert. Gewöhnliche Displays bleiben verfügbar.

Mit der unterstützten Create:-Radars-Laufzeit erscheinen Radar-Ingresses als Pseudo-Skripte im gemeinsamen Dropdown `Display-Steuerung` der kleinen und großen erweiterten Displays. Separate Radar-Display-Items gibt es nicht. Die gewählte Quelle kann einen nativen Create:-Radars-Data-Link-Endpunkt oder den von einem eingebetteten Pultcomputer gerouteten Network Filterer verwenden.

Radarquelle, eingebetteter Computer und Anzeige dürfen an verschiedenen Pulten desselben Pultnetzes liegen. Die konkrete Quellenwahl kann über den Radar-`ControlDesk`-Adapter ausgelesen und gesetzt werden.

Details stehen in [`docs/create-radars-integration.md`](create-radars-integration.md).

## Optionale Create:-Train-Functionality-Kompatibilität

Mit exakt Create: Train Functionality 0.1.47 wird ein Dashboard Controller unter einem beliebigen Segment derselben Pultzeile als zusätzliche, exklusive Modulquelle angeboten. Nach der Auswahl bleiben die Modulkanäle zunächst unzugeordnet; Achsen können Schub oder Gleisrichtung und Achsen beziehungsweise Pedale zusätzlich Bremse liefern, Buttons Bremse oder „Nächster Bahnhof“. Mehrere Controller, eine unvollständig geladene Zeile oder der Frequenzmodus suspendieren vorhandene Zuordnungen, ohne sie zu löschen.

Jeder Controller ist außerdem ein CC:Tweaked-Peripheral vom Primärtyp `DashboardController`. Seine Lua-Werte werden mit den gebundenen Pultkanälen deterministisch zusammengeführt; sie sind absichtlich flüchtig und werden bei Lifecycle- oder Moduswechseln neutralisiert. Die vollständige Schnittstelle steht in [`docs/cc-peripheral-api.md`](cc-peripheral-api.md#create-train-functionality-dashboard-controller).

## Beispielskripte

Die ausführbaren Lua-Beispiele liegen gesammelt unter [`examples/cc/`](../examples/cc/). Der dortige [`README`](../examples/cc/README.md) trennt kurze API-Einstiege, interaktive Beispiele und Diagnoseprogramme und nennt jeweils Laufzeitumgebung und Seiteneffekte.

| Bereich | Beispiel |
|---|---|
| lokales `ControlDesk` | [`local-desk.lua`](../examples/cc/local-desk.lua) |
| Pultnetzwerk / `peripherals` | [`network-basics.lua`](../examples/cc/network-basics.lua) |
| High-Level-Kanäle | [`channels-demo.lua`](../examples/cc/channels-demo.lua) |
| native Control Overrides | [`control-override-demo.lua`](../examples/cc/control-override-demo.lua) |
| Drive By Wire / Redstone | [`wires-demo.lua`](../examples/cc/wires-demo.lua) |
| Input → Display | [`dashboard.lua`](../examples/cc/dashboard.lua) |
| Pixelanzeige | [`pixel-test.lua`](../examples/cc/pixel-test.lua) |
| Touch / Draw | [`touch-test.lua`](../examples/cc/touch-test.lua) |
| Telemetrie | [`telemetry-read.lua`](../examples/cc/telemetry-read.lua) |
| Diagnoseprogramme | [`examples/cc/README.md`](../examples/cc/README.md) |

Der Root-README enthält absichtlich keinen kopierten Lua-Beispielcode. Die ausführbaren Dateien sind die kanonischen Beispiele, damit Dokumentation und tatsächlich getesteter Code nicht in zwei Richtungen altern.

## Ponder-Erklärungen

CC-Aeroworks liefert acht lokalisierte Create-Ponder-Storyboards:

1. Pultnetz aufbauen;
2. Peripherals netzwerkweit finden;
3. Netzwerkfehler diagnostizieren;
4. Displays herstellen;
5. Displays montieren;
6. Displays programmieren;
7. Radar/Data Link verbinden;
8. Radar-Endpunkt verwenden und trennen.

Die Ponder-Szenen verwenden für montierte Pultmodule **keine Itemmodelle als Ersatzdarstellung**. Ein Display-Item wird nur dort eingeblendet, wo tatsächlich ein Item hergestellt oder eingesetzt wird. Nach der Montage befindet sich das Modul im echten `ConsoleBlockEntity` des Pults und wird über die normale Aeroworks-Modul-/Display-Pipeline dargestellt.

Die Display-Szenen zeigen außerdem echte Zustandsänderungen am montierten Modul, beispielsweise Text, Pixelmuster und leeren Zustand. Die Socket-Kompatibilität wird visuell demonstriert, einschließlich einer ungültigen großen Anzeige auf einem kleinen Socket.

Basis- und Radar-Ponder bleiben getrennt: Radar-Storyboards liegen im `radarcompat`-Paket und werden nur bei aktiver Create:-Radars-Kompatibilität registriert. Ponder-Texte liegen auf Deutsch und Englisch vor; die Schlüssel und Storyboard-Verträge werden durch `tools/verify-guide.py` geprüft.

## Ingame-Manual und API-Referenz

Das integrierte Manual verwendet eine gemeinsame `MANUAL / API`-Oberfläche. Neben erklärenden Seiten enthält es einen kanonischen API-Katalog mit Verfügbarkeit, Modulnamen und öffentlichen Methoden. Optionale APIs werden nur angezeigt, wenn die zugehörige Mod geladen ist.

Die ausführliche externe Referenz liegt unter [`docs/cc-peripheral-api.md`](cc-peripheral-api.md).

## Entwicklungsumgebung

- Minecraft 1.21.1
- NeoForge 21.1.251+
- TeutonLib ab 1.6.4 und unter 1.7.0 (erforderlich auf Client und Server)
- Java 21
- Kotlin 2.4.0 / Kotlin for Forge NeoForge 5.11.0
- Create 6.0.10 mit Ponder API 1.0.82
- Aeronautics 1.3.2 / Aeroworks 1.5.0
- CC:Tweaked API-Baseline 1.120.2
- Sable 2.0.6
- Drive By Wire 0.2.9-0.3.x optional
- CC: Terminals 0.1.1 optional
- Create: Simulated 1.3.2 optional
- Create: Radars 0.4.9.4-1.21.1 oder 5.1.1-1.21.1 optional
- Create: Train Functionality 0.1.47 optional; andere Versionen werden bewusst nicht geladen
- Create Big Cannons 5.11.7 optional
- Ritchie's Projectile Library 2.1.2 für die unterstützte Radar-Laufzeit

## Repositoryprüfung

Repositorydateien ohne Fremd-JARs lassen sich mit den eingecheckten Prüfwerkzeugen validieren:

```bash
python3 tools/verify-repository.py
python3 tools/verify-examples.py
python3 tools/verify-guide.py
python3 tools/verify-api-reference.py
python3 tools/verify-display-bindings.py
python3 tools/verify-display-combined-input.py
python3 tools/verify-display-ppb.py
python3 tools/verify-peripheral-network.py
python3 tools/verify-peripheral-tree.py
python3 tools/verify-wire-channels.py
python3 tools/verify-control-overrides.py
python3 tools/verify-telemetry.py
python3 tools/verify-radar-compat-isolation.py
python3 tools/verify-radar.py
python3 tools/verify-radar-link.py
python3 tools/verify-display-recipes.py
./gradlew verifyDependencyManifest
```

Die Fremdmod-JARs werden nicht mitgeliefert und dürfen nicht eingecheckt werden. Versionen und Dateimuster stehen in [`libs/dependencies.json`](../libs/dependencies.json), Beschaffungs- und Prüfanweisungen in [`libs/README.md`](../libs/README.md).

Nach dem rechtmäßigen Bereitstellen der Baseline-JARs:

```bash
./gradlew verifyModDependencies
./gradlew clean test build
./gradlew runClient
```

Ein alternatives Mod-Verzeichnis kann mit `-Pmod_dependency_dir=/pfad/zu/mods` angegeben werden.

## Dokumentation

- [Lua- und Peripheral-API](cc-peripheral-api.md)
- [Geschützte Bedienstationen mit CC: Terminals](operator-terminals.md)
- [Programmierbare Displays](../wiki/Programmierbare-Displays.md)
- [Display-Touch](display-touch.md)
- [Wire-Channels](wire-channels.md)
- [Control Overrides](control-overrides.md)
- [Create-Display-Link-Telemetrie](telemetry.md)
- [Docking-Telemetrie](docking-telemetry.md)
- [Hierarchische Peripheral-Ansicht](peripheral-tree.md)
- [Konfiguration](configuration.md)
- [Create: Radars Integration](create-radars-integration.md)
- [Runtime-Testmatrix](runtime-test-matrix.md)
- [Manueller Testplan](manual-test-plan.md)
- [Computerpult-, Display- und Ponder-Testplan](computer-desk-guide-test-plan.md)
- [Lua-Beispiele](../examples/cc/)

`.github/workflows/verify.yml` prüft bei Push und Pull Request unter anderem Repositoryvertrag, Sprachen, Manual/Ponder, API-Katalog, Displayverträge, Peripheral-Graph, Wire-Channels, Control-Overrides, Telemetrie, Radar-Kompatibilität, Rezepte und Itemmodelle.

Repository: `TeutonStudio/CC-Aeroworks`
