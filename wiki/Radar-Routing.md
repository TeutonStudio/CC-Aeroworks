# Erweiterte Displays und Create: Radars

[[Deutsch|Radar-Routing]] · [[English|English#radar]]

![Ponder-Aufbau für die Radarquelle des Pultcomputers.](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/screenshots/wiki-radar_controller.png)

![Ponder-Aufbau für die direkte Radar-Anzeige mit nativem Data Link.](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/screenshots/wiki-radar_direct.png)


Radar ist kein separates Display-Item. Ein kleines oder großes erweitertes Display kann im Dropdown `Display-Steuerung` statt eines Lua-Skripts eine Radarquelle als Pseudo-Skript auswählen. Diese Quelle kann über einen nativen Create:-Radars-Monitorendpoint oder über den eingebetteten Computer des Pultnetzes versorgt werden. Displays innerhalb desselben CC-Aeroworks-Pultmultiblocks können außerdem den bereits synchronisierten Radar-Snapshot eines anderen Display-Pults auswählen.

## Voraussetzungen

Installiere die optionale Create:-Radars-Kombination aus [[Installation]]. Verwende ein Pult der gemeinsamen Reihe mit einem kleinen oder großen **erweiterten** Display. Für Display-Touch muss außerdem ein erweitertes Slot-Gerät eingesetzt sein. Alte Computerpult-Bezeichnungen meinen heute normale Pulte mit eingesetztem Computer.

Ein Pult ohne kleines oder großes **erweitertes** Display wird vom Data Link nicht als Monitor akzeptiert. Normale Displays bleiben reine Ausgaben und können keine Radar-Pseudo-Skriptquelle wählen.

Für **CC-Aeroworks 1.6.0** sind **5.1.1-1.21.1** und der Legacy-Pfad **0.4.9.4-1.21.1** geprüft. Für **5.0.3-1.21.1** bleibt der optionale CC-Radaradapter deaktiviert. Pultanzeigen und CraftOS starten weiterhin. [Technischer Versionsvertrag](https://github.com/TeutonStudio/CC-Aeroworks/blob/master/docs/create-radars-integration.md) · [Issue #50](https://github.com/TeutonStudio/CC-Aeroworks/issues/50)

## Verbindung einrichten

1. Mit dem Data-Link-Gegenstand den Network Filterer auswählen und danach den Radar verbinden. Bloßes Angrenzen des Controllers am Radar genügt nicht.
2. Den Create:-Radars-Data-Link-Gegenstand auf dem Network Filterer verwenden.
3. Dasselbe Item auf einer freien Seite eines Pults mit erweitertem Display verwenden.
4. Create: Radars prüft die Reichweite und platziert den physischen Data-Link-Block am Pult.
5. Dieses Pult ist nun ein Radar-Ingress und synchronisiert die gefilterten Tracks seiner Netzwerkgruppe.

Der Network Filterer muss für diesen nativen Pfad nicht direkt neben dem Pult stehen. Mehrere Pulte können als unterschiedliche Radar-Ingresses in demselben CC-Aeroworks-Multiblock stehen.

## Alternativ über den Pultcomputer

Bei einem aktiven Pultnetz mit genau einem eingebetteten Computer ist kein zweiter Data Link zum Display-Pult nötig. Dafür den Network Filterer direkt an ein Pultmitglied oder eine integrierte Create-Zug- oder Vorrichtungs-Steuerung setzen oder eine bereits vorhandene Endpoint-Zuordnung eines solchen Segments verwenden. Der Filterer muss weiterhin separat per Data Link mit dem Radar verbunden sein. Ein nativer Monitor-Data-Link darf ebenfalls direkt auf eine integrierte Create-Steuerung zielen.

Der Computer routet Radarposition, Detection-Filter, Zielauswahl und native Tracks aus der Filterer-Gruppe an erweiterte Displays mit gewählter Radarquelle. Ein echter Monitorendpoint am jeweiligen Pult hat Vorrang. Sind ohne lokalen Monitorendpoint mehrere Network Filterer sichtbar, meldet das Display `Mehrere Network Controller`; es wählt nicht automatisch einen davon.

## Display-Steuerung auswählen

Im Modulfenster eines erweiterten Displays gibt es genau eine Quellenzeile. Sie enthält kompatible Lua-Skripte und – wenn Create: Radars geladen ist – Radar-Ingresses als Pseudo-Skripte. Die Auswahl bestimmt exklusiv die Bildausgabe: Eine Radarquelle ersetzt die Lua-Bindung und unterdrückt die normale Pixelausgabe. Touch bleibt auf erweiterten Displays aktiv; ein Kontakt-Tap wird an die native Zielauswahl des Network Filterers weitergereicht und steuert damit auch Auto Yaw und Auto Pitch.

Die Liste zeigt Position und aktuellen Verbindungsstatus jeder Quelle. Die angezeigte Auswahl folgt der Serverbestätigung; dies funktioniert auch bei Pulten auf Sable-Schiffen. Ein anderes Display desselben Pultmultiblocks braucht keinen eigenen Data Link, wenn es einen bereits verbundenen Ingress auswählt.

Die Auswahl wird pro Display-Socket gespeichert. Zwei erweiterte Displays am selben Pult können daher unterschiedliche Ingresses anzeigen. Ohne Binding bleibt das Display im normalen Text-/Pixelmodus; `local` ist eine echte Radar-Pseudo-Skriptwahl und kein impliziter Fallback.

Die Auswahl ist absichtlich kein Aeroworks-`ControlChannel`. Sie ist Display-Konfiguration und erscheint deshalb weder als Fahrzeugsteuerung noch als normaler Eingabekanal.

## Warum ein Radar-Ingress statt einer Kopie pro Display?

Jedes direkt verbundene Pult mit erweitertem Display synchronisiert seinen nativen Create:-Radars-Snapshot weiterhin genau einmal. Andere Displays referenzieren diesen bereits vorhandenen Snapshot. Dadurch werden bis zu 256 Radartracks nicht erneut pro Anzeige serialisiert und übertragen.

Der Datenfluss lautet damit:

```text
Create: Radars Gruppe A -> Data Link -> Desk A -> Snapshot A
Create: Radars Gruppe B -> Data Link -> Desk B -> Snapshot B
                                      |
                         CC-Aeroworks Multiblock
                                      |
                     Display 1 -> Desk A / Snapshot A
                     Display 2 -> Desk B / Snapshot B
                     Display 3 -> Desk A / Snapshot A
```

## Was Create: Radars weiterhin selbst erledigt

CC-Aeroworks ergänzt die Monitor-Zielklassifizierung, den computergerouteten Controllerpfad und die interne Display-Routing-Schicht. Der originale Data-Link-Ablauf bleibt verantwortlich für:

- `SelectedFiltererPos` im Item,
- maximale Linkreichweite,
- Konflikte mit anderen Gruppen,
- Blockplatzierung und Ausrichtung,
- Erfolg- und Fehlermeldungen,
- Itemzustand,
- Registrierung in `NetworkData`,
- Cleanup beim Abbau des Data-Link-Blocks.

CC-Aeroworks registriert ein Display nicht künstlich bei mehreren Create:-Radars-Gruppen. Ein Pult bleibt genau der native Endpoint, den Create: Radars kennt; die Mehrfachauswahl findet erst innerhalb des Pultmultiblocks statt.

## Angezeigte Daten

Jeder Radar-Ingress liest alle fünf Ticks seine Endpoint- oder computergeroutete Filterer-Zuordnung aus `NetworkData`. Er übernimmt:

- Radarposition und Radarzentrum,
- Reichweite und Betriebszustand,
- Detection-Filter,
- ausgewähltes Ziel,
- höchstens 256 gefilterte Radartracks.

Die Filterung verwendet dieselbe native `DetectionConfig` wie ein Create:-Radars-Monitor. Spieler, Mobs, Tiere, Items, Projektile, Contraptions und Sable/VS2-Schiffe erscheinen daher nur, wenn der Filter der Netzwerkgruppe sie zulässt.

## ComputerCraft-API

Ein `ControlDesk` stellt zusätzlich bereit:

```lua
local desk = peripheral.find("ControlDesk")
assert(desk, "Kein lokales Pult verbunden")
local sources = desk.getRadarSources()
local binding = desk.getDisplayBinding("big")

if sources[1] then desk.setRadarSource("big", sources[1].id) end
desk.setRadarSource("big", "local")
desk.clearDisplayBinding("big")
```

`getRadarSources()` liefert pro Ingress eine stabile ID für die aktuelle Multiblockstruktur, Pultindex, Pult-ID, Position, Status und, falls bekannt, die Radarposition.

Große erweiterte Pultanzeigen verwenden dieselbe Binding-Schicht für Touch-/Draw-Handler. Der gewünschte Skriptpfad wird über die serverseitig ermittelte Skriptauswahl gebunden; programmatisch bleibt außerdem `setDisplayTouchScript` verfügbar:

```lua
desk.setDisplayTouchScript("big", "/ui/main.lua")
```

Eingebettete Computer benötigen keinen separaten Router-Prozess. Die mitgelieferte CraftOS-Autorun-Runtime verarbeitet `cc_aeroworks_console_display_input`, löst das gebundene Skript automatisch auf und ruft dessen `onTap`, `onDraw`, Legacy-`onDoubleTap` oder `onPointer`-Handler auf. Handler werden in einer Shell-kompatiblen Umgebung mit normalem `require`/`package` geladen; Draw-Handler werden pro Geste wiederverwendet und nach deren Ende verworfen, sodass Skriptänderungen nicht dauerhaft von einem alten Chunk verdeckt werden. Externe Computer erhalten weiterhin die normalen Desk-/`monitor_touch`-Kompatibilitätsereignisse, führen aber keine owner-lokalen Skriptpfade automatisch aus.

Für Touch-/Draw-Beispiele siehe das [Touch-Beispiel](https://github.com/TeutonStudio/CC-Aeroworks/blob/master/examples/cc/touch-test.lua) und die [Touch-Dokumentation](https://github.com/TeutonStudio/CC-Aeroworks/blob/master/docs/display-touch.md).

## Trennen

Beim nativen Monitorpfad ist der physische Data-Link-Block Teil der Verbindung. Beim Abbau entfernt Create: Radars den Monitorendpoint aus `NetworkData`. Beim computergerouteten Pfad endet die Versorgung, sobald der Filterer nicht mehr am Pultnetz sichtbar ist, der eingebettete Computer fehlt oder die native Filterer-Radar-Verbindung getrennt wird.

Bei fehlender Verbindung, fehlender Radarzuordnung, ungeladenem oder gestopptem Radar, ungültiger Reichweite, veralteten Daten oder einem erkannten API-Fehler erscheint ein Statushinweis. Bei einer aktiven Verbindung zeigt die Oberfläche Hintergrund, Kreis, Sweep, Kontaktpunkte und gegebenenfalls die Zielmarkierung.

## Diagnose

Nur mit `debug.radar = true` in der Serverconfig enthält das Log bei Zustandswechseln eine Zeile mit Pultposition, Filtererposition, Radarposition, Linkstatus und Anzahl gefilterter Tracks. Ein aktiver Test mit Zielen sollte `status=ACTIVE` und `filteredTracks` größer als null zeigen.

Bei Routing-Problemen zuerst `desk.getRadarSources()` und `desk.getDisplayBinding(socket)` prüfen. Eine gespeicherte Quelle wird nur akzeptiert, solange ihr Ingress weiterhin Teil desselben geladenen Pultmultiblocks ist.

## Optionale Abhängigkeit

Ohne Create: Radars startet CC-Aeroworks weiterhin. Die Radar-Pseudo-Skripte und optionalen Ponder-Inhalte werden nicht geladen; normale und erweiterte Displays, Computerpulte und Steuereinheiten bleiben verfügbar.

`Kein Radar zugeordnet` bedeutet: Der Pultendpoint ist mit dem Controller verbunden, aber die native Netzwerkgruppe hat keinen Radar. Controller → Radar separat mit dem Data-Link-Gegenstand verbinden. Die Quellenwahl allein erzeugt diese Zuordnung nicht. Beide Diagnoseschalter sind standardmäßig aus; siehe [[Konfiguration]].

![Native Radaransicht eines laufenden Radars mit realen Testwelt-Kontakten. Ein Kuh-Kontakt ist im nativen Netzwerk als Ziel ausgewählt.](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/screenshots/wiki-radar-selected-contact.png)
