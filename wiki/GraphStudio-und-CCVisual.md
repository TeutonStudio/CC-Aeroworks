# Pultprogramme mit GraphStudio und CCVisual

[[Deutsch|GraphStudio-und-CCVisual]] · [[English|GraphStudio-und-CCVisual#english]]

Diese Anleitung gilt für den **Quellstand CC-Aeroworks 1.6.0**, **CCVisual 0.2.1** und den GraphStudio-Entwicklungszweig. Der öffentliche Lua-Katalog deckt 280 Aufrufvarianten und 17 Ereignisse ab. **+ Knoten → CC-Aeroworks** öffnet die Pult-, Display-, Kanal- und Telemetrieknoten. Laufzeitanforderungen für optionale Integrationen stehen am jeweiligen Knoten. [GraphStudio-Quellstand](https://github.com/TeutonStudio/.github/tree/graphstudio/declarative-lua-rebuild/graphstudio) · [Lua-Katalog](https://github.com/TeutonStudio/CC-Aeroworks/blob/master/src/main/resources/assets/cc_aeroworks/ccvisual.api.json)

Die hier beschriebenen Pult-Demos stehen im lokalen Build des GraphStudio-Entwicklungszweigs bereit. Die öffentliche GitHub-Pages-Version folgt dem Hauptbranch.

## 42 auf die Anzeige bringen

1. **CC-Aeroworks → Pult-Demos** öffnen. Unter den 13 bearbeitbaren Original-Demos und sechs typisierten Beispielen gibt es je eine Variante von **42 aufs Pult** für beide Betriebsarten.
2. **Verkabelt** verwenden, wenn ein normaler CC:Tweaked-Computer über zwei Wired Modems mit dem Pult verbunden ist. Am Modem auf der Pultseite die Gerätefreigabe einschalten. Das Beispiel findet das Gerät über `peripheral.find("ControlDesk")`.
3. **Eingebettet** verwenden, wenn der Computer im gemeinsamen Geräteslot einer Pultreihe sitzt. Das Beispiel lädt `cc_aeroworks.peripherals`, wählt ein Desk-Handle und liest den Anzeige-Slot vom Pult.
4. Über **Lua exportieren** die Datei für CraftOS herunterladen. Alternativ **Graphpaket für CCVisual** wählen und die Datei am Skriptcomputer importieren. **Prüfen** kompiliert das Paket. **Strg+S** veröffentlicht die gültigen Lua-Dateien. Die Datei oder den CCVisual-Launcher auf dem Zielcomputer ausführen. [CCVisual-Anleitung im Repository](https://github.com/TeutonStudio/CCVisual#graphstudio-pakete-und-lua-transfer)

Ein schreibender Knoten gehört in den Ablauf. Mehrere Verbraucher können denselben Rückgabewert nutzen. Im GraphStudio-Graphen den passenden Rückgabeknoten nach dem Aufruf verwenden. Im nativen CCVisual-Graphen die Datenanschlüsse des Aufrufknotens verwenden.

## Touch und Zeichnen

`touch-test.lua` gehört als **Display-Handler** an ein erweitertes Display. Ein erweitertes Slot-Gerät aktiviert die Touch-Eingabe. Die exportierte Lua-Datei auf den eingebetteten Computer übertragen und als Display-Steuerung wählen. Tippen löst `onTap(event)` aus, eine Zeichengeste `onDraw(event)`. Die Koordinaten und die dynamische Rastergröße kommen aus `touchdisplay.position(event)`. [Displays und Rezepte](https://github.com/TeutonStudio/CC-Aeroworks/wiki/Programmierbare-Displays)

## Spielabnahme

Geprüft mit Minecraft 1.21.1, NeoForge 21.1.251, CC:Tweaked 1.120.2 und TeutonLib 1.6.4 in einer separaten Testwelt. An beiden Pulten lief der direkte Lua-Export und der aus einem in CCVisual veröffentlichten Graphpaket erzeugte Lua-Stand. Alle vier Läufe zeigten **42** mit je einem Display-Schreibaufruf. Die 13 Original-Demos ließen sich in CCVisual veröffentlichen.

| Prüffall | Screenshot |
|---|---|
| Verkabeltes Pult | [Lua](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/graphstudio/wired-lua.png) · [Graphpaket](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/graphstudio/wired-graphpack.png) |
| Eingebettetes Pult | [Lua](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/graphstudio/embedded-lua.png) · [Graphpaket](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/graphstudio/embedded-graphpack.png) |
| Gebundener Display-Handler mit sichtbarem 10×7-Raster | [Tap](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/graphstudio/embedded-touch-tap.png) · [Draw](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/graphstudio/embedded-touch-draw.png) |

[Testprotokoll mit Versionen und Prüfsummen](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/graphstudio/graphstudio-exports.json) · [Testvorrichtung ausführen](https://github.com/TeutonStudio/CC-Aeroworks/blob/master/tools/run-cockpit-compat-audit.py)

## English

The CC-Aeroworks 1.6.0 source tree exposes its Lua catalog in the GraphStudio development branch and in CCVisual 0.2.1. In a local build of that branch, open **CC-Aeroworks · Pult-Demos**. Choose **42 aufs Pult · Verkabelt** for a wired computer or **42 aufs Pult · Eingebettet** for an embedded computer. The wired demo uses a local `ControlDesk` adapter. The embedded demo discovers the individual desk handles in the computer's row and selects an installed display socket. Both demos support Lua and CCVisual graph pack export. The table above links the in-game screenshots and the report with versions and checksums. [[English Lua API|API-en]] · [[Desk assembly|English#desk-assemblies]]
