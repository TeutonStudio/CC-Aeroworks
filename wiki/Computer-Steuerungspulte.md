# Computer-Steuerungspulte

[[Deutsch|Computer-Steuerungspulte]] · [[English|English#desk-assemblies]]

![Ponder-Szene zum gemeinsamen Computer und der verbundenen Pultreihe.](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/screenshots/wiki-desk_network.png)

![Eingesetzter Computer im Geräteslot der Modulübersicht.](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/screenshots/wiki-device-slot.png)


Eine verbundene Reihe von Aeroworks-Steuereinheiten besitzt einen gemeinsamen Geräteslot. Er nimmt einen CC:Tweaked-Computer oder mit optionalem CC: Terminals ein [[Bedienterminal|Bedienterminals]] auf. Der eingebettete Computer indexiert jedes Pult der Reihe unter seiner eigenen Adresse und erfasst dessen Nachbargeräte im gemeinsamen [[Peripheral-Netzwerk]].

## Varianten

| Eingesetzter Computer | Ergebnis |
|---|---|
| Normaler CC:Tweaked-Computer | normaler Computer im gemeinsamen Slot |
| Erweiterter CC:Tweaked-Computer | erweiterter Computer im gemeinsamen Slot |
| Normales/erweitertes CC:-Terminals-Terminal | Bedienstation für einen externen Computer, optional |

Die Computerfamilie bestimmt die Fähigkeiten des eingesetzten Computers. Erweiterte Slot-Geräte ermöglichen zusammen mit erweiterten Displays Touch. Beide Varianten verwenden dieselbe Netzwerk- und Ponder-Logik.

## Texturen und Ressourcenpakete

CC-Aeroworks 1.6.0 verwendet die Basismodelle der installierten Aeroworks-Mod. Silberne und goldene Alpha-Overlays kennzeichnen die Standard- und Advanced-Varianten. Ein aktives Ressourcenpaket mit eigener Basistextur oder eigenem Modell der jeweiligen Variante erhält Vorrang vor den Akzenten. Das gilt in der Welt, im Inventar und in der Multiblock-Vorschau. Beim Entfernen des Pakets stellt der Ressourcen-Neuladevorgang die Standardakzente wieder her.

## Einsetzen und Datenerhalt

Öffne mit Schleichen + Rechtsklick die Modulübersicht einer beliebigen Steuereinheit. Setze einen normalen oder erweiterten CC:Tweaked-Computer in den gemeinsamen Slot ein. Spielerinventar und Shift-Klick stehen direkt in der Übersicht zur Verfügung. Das frühere Kombinationsrezept entfällt; alte Blöcke werden beim Laden und alte Items beim Platzieren verlustfrei übernommen.

Erhalten bleiben:

- Aeroworks-Module und Pulteinstellungen,
- Computer-ID und Dateisystem,
- Computerlabel,
- Terminalgröße,
- Speicherkapazität.

## Bedienung

| Aktion | Eingabe |
|---|---|
| Übersicht und Slot öffnen | Schleichen + Rechtsklick auf eine Steuereinheit |
| Terminal öffnen | Computerknopf in der Übersicht |
| Montierte Steuerung bedienen | normaler Rechtsklick auf das Modul |
| Steuerungseinstellungen öffnen | Create-Schraubenschlüssel + Rechtsklick auf eine horizontale Pultseite |
| Pult drehen | Schraubenschlüssel auf Ober- oder Unterseite |
| Ponder öffnen | W über einem normalen Pult oder Computer halten |

Weitere Details stehen unter [[Bedienung]].

## Pultnetz

Eine Reihe wird durch ihre persistente `assemblyId` festgelegt. Halte einen kompatiblen Block in der Hand und benutze den Create-Platzierungspfeil an einem freien Reihenende oder platziere den Block direkt an dieser Stirnseite. Das neue Segment übernimmt Ausrichtung, Skin und Reihen-ID. Die Geometriefamilie (Pult oder Ständer) und der Boden- oder Deckenstatus müssen zusammenpassen. Schleichen beginnt eine eigene Reihe. Zwei gleich ausgerichtete Reihen dürfen direkt aneinandergrenzen. Eine Platzierung zwischen zwei Reihen übernimmt ausschließlich die angeklickte Seite.

Native Create-Zugsteuerungen und Vorrichtungs-Steuerungen übernehmen bei seitlicher Platzierung an einem Bodenpult oder Steuerstand dessen Ausrichtung und Chassis. Das funktioniert in beiden Platzierungsreihenfolgen. Sie dürfen gemischt passende Pultabschnitte verbinden. Ohne verbleibendes passendes Ankerpult fällt ihre zusammenhängende Gruppe auf die normale Create-Darstellung zurück; Deckenpulte integrieren sie nicht.

Frame- und Panel-Material einer Copycat-Reihe werden atomar auf alle geladenen sichtbaren Segmente übertragen. Pro Segment und aktiver Zone wird ein Materialblock benötigt. Bei unvollständig geladener Reihe oder Materialmangel bleibt der Stil unverändert. Jedes Segment speichert seine Zahlung, damit Abbau, Montage, Demontage und Neuladen weder Material verlieren noch vervielfältigen.

Jedes echte Pult behält:

- eine stabile Desk-ID,
- seine aktuelle Weltposition,
- seine Module und Displays,
- Peripherals an seinen sechs Seiten.

Integrierte Zugsteuerungen und Vorrichtungs-Steuerungen zählen als physische Brückensegmente. Desk-ID, Desk-Adresse und Module gehören zu den echten Pulten. Modems, andere CC:Tweaked-Peripherals, Create:-Radars-Network-Filterer und Radar-Data-Links an Brückensegmenten werden als Quellen des gemeinsamen Netzes gefunden.

Der Computer darf links, mittig oder rechts stehen. Seine Position verändert die erreichbaren Geräte nicht. Das Netzwerk lädt keine Chunks nach und ist auf 64 vollständig geladene physische Segmente einschließlich Zug- und Vorrichtungs-Steuerungen begrenzt.

## Globale `peripherals`-API

Im eingebetteten Computer steht `peripherals` global zur Verfügung:

```lua
local network = peripherals.getNetwork()
print(network.state, network.deskCount, network.peripheralCount)
```

Alternativ:

```lua
local peripherals = require("cc_aeroworks.peripherals")
```

### Pulte adressieren

```lua
local desks = peripherals.find("ControlDesk")
local desk = desks["12,64,-7"]

print(desk.getInfo().id)
desk.setDisplayNumber("big", 42, true)
```

`ControlDesk` liefert immer eine Tabelle nach `x,y,z`. Die Position ist die aktuelle Adresse; die Desk-ID bleibt die stabile Identität.

### Eindeutige Geräte finden

Kommt ein Typ im gesamten Pultnetz genau einmal vor, wird direkt sein Methoden-Handle zurückgegeben:

```lua
local modem = peripherals.find("endermodem")
assert(modem, "Kein EnderModem vorhanden")
modem.open(42)
```

Bei mehreren Treffern liefert `find` eine nach Pultposition und Seite adressierte Tabelle. `findAll(type)` liefert immer eine Tabelle.

```lua
for address, modem in pairs(peripherals.findAll("endermodem")) do
  print(address, modem.getPeripheralInfo().side)
end
```

Typnamen werden ohne Beachtung der Großschreibung und zusätzlich in kompakter Form indexiert. Ein Typ wie `advanced_peripherals:ender_modem` ist daher auch über `ender_modem` und `endermodem` auffindbar.

### Zugriff über Koordinaten

```lua
local desk = peripherals.wrap(12, 64, -7)
local device = peripherals.wrap(12, 64, -8)
```

Mehrdeutige Gerätepositionen können durch einen Typ ergänzt werden.

## Lokaler Adapter für externe Computer

Ein externer CC:Tweaked-Computer oder ein Wired Modem sieht das direkt angeschlossene Pult als lokales `ControlDesk`-Peripheral:

```lua
local desk = peripheral.find("ControlDesk")
assert(desk, "Kein lokales Pult verbunden")

print(desk.getInput("left"))
desk.setDisplayText("big", "123")
```

Der lokale Adapter greift nur auf dieses Pult zu. Netzwerkweite `getDesk...`-Methoden werden nicht angeboten.

## Genau ein eingebetteter Computer

Ein Pultnetz darf höchstens einen eingesetzten Computer enthalten. Mehrere externe Computer an einem Wired-Modem-Netz bleiben davon unberührt.

Ein zweiter Computer kann nicht per Shift-Klick eingesetzt werden. Finden sich mehrere Altgeräte in derselben gültigen Reihe, hat ein Computer Vorrang vor einem Terminal. Innerhalb derselben Geräteart bleiben bevorzugt die erweiterte Stufe und danach das erste Gerät in Reihenfolge erhalten. Weitere Geräte werden mitsamt ihren gespeicherten Daten ausgeworfen.

Beim Abbau des Trägers wandert der Computer ins größere verbleibende Reststück, bei Gleichstand nach links in der bisherigen Reihenordnung. Die letzte Steuereinheit droppt den Computer zusätzlich. Der Transfer verändert keine Module, Desk-IDs oder lokalen Einstellungen der verbleibenden Steuereinheiten. Chunkentladen verschiebt und droppt keinen Computer.

## Peripheral-Ereignisse

Nach der ersten Graphauflösung meldet `peripherals.refresh()` neue oder entfernte Geräte:

```lua
local event, address, primaryType = os.pullEvent()

if event == "cc_aeroworks_peripheral_attached" then
  print("Verbunden", address, primaryType)
elseif event == "cc_aeroworks_peripheral_detached" then
  print("Getrennt", address, primaryType)
end
```

Lokale Pulteingaben an einem normalen `ControlDesk` verwenden weiterhin `cc_aeroworks_desk_input`.

## Ponder-Erklärungen

Normale Steuereinheiten und CC:Tweaked-Computer besitzen drei getrennte Storyboards:

1. Pultadapter-Netzwerk und beliebige Computerposition,
2. netzwerkweite Peripheral-Suche mit eindeutiger Rückgabe,
3. Diagnose von Mehrcomputer-, Lade- und Größenfehlern.

Alle Texte liegen auf Deutsch und Englisch vor.

## Fehlerfälle

- mehr als 64 verbundene physische Pult-, Zugsteuerungs- und Vorrichtungs-Steuerungssegmente: globaler Zugriff wird abgelehnt,
- nicht vollständig geladenes Netzwerk: globaler Zugriff wird abgelehnt,
- mehrere eingebettete Computer: globaler Zugriff wird abgelehnt,
- unbekannte Koordinate oder fehlender Typ: `nil`,
- mehrere Geräte an derselben Position ohne Typ: Lua-Fehler,
- ungültiger Socket: Lua-Fehler.

Die vollständige Methodenübersicht steht in [[API-Schnellreferenz]].

![Copycat-Pultreihe mit Kupferrahmen und Holzpanelen.](https://raw.githubusercontent.com/wiki/TeutonStudio/CC-Aeroworks/assets/screenshots/wiki-copycat-style.png)
