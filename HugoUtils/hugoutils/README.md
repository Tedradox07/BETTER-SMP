# HugoUtils (Fabric, Minecraft 26.2, Client)

18 HUD- und Komfort-Module mit eigenem GUI. Keine Chat-Befehle, kein ESP, kein Auto-Swap.

## Bauen über GitHub Actions
1. Neues Repository anlegen und den **Inhalt** dieses Ordners hochladen, sodass `build.gradle` ganz oben liegt.
2. Wichtig: Der versteckte Ordner `.github` muss mit hochgeladen werden. Fehlt er nach dem Upload,
   auf GitHub "Add file > Create new file", als Namen `.github/workflows/build.yml` eingeben und den Inhalt einfügen.
3. Tab "Actions" > Lauf "build" > Artefakt `hugoutils-jar` herunterladen.
4. Schlägt der Build fehl: die Zeilen mit `error:` aus dem Log kopieren und zurückschicken.

Installation: Fabric Loader 0.19.5+, Fabric API, optional Mod Menu. Jar in den `mods`-Ordner.

## Tasten (änderbar in den Minecraft-Optionen und im Modul)
| Taste | Funktion |
|---|---|
| Rechts-Shift | Hauptmenü |
| M / K / G / J / V | Börse / Quittungen / Einkaufsliste / Kisten-Index / Quick Actions |
| H | Slot sperren (Maus über dem Slot im Inventar) |
| (frei) | Farm Start/Pause, Farm Reset |

Alle Module sind anfangs **aus**. Hotkeys wirken erst, wenn das Modul aktiviert ist.
Im Menü: Linksklick = an/aus, Rechtsklick oder `...` = Einstellungen.

## Was du wissen solltest
- **Serverregeln:** Die Regelkonformität für HugoSMP wurde nicht geprüft. Frag vor dem Einsatz das Team,
  besonders zu Kisten-Index, Preis-Auslesen und Slot-Lock.
- **AH/Orders:** Erkannt wird über Wörter im Fenstertitel und Preiszeilen in der Item-Beschreibung.
  Wenn nichts erfasst wird, unter STOCK MARKET die Titel-Wörter anpassen.
  Daten entstehen nur, während du `/ah` oder `/orders` selbst offen hast.
- **Quittungen:** Nur Server-Chatmeldungen. Die Muster (Regex) sind Annahmen über das Meldungsformat
  und unter QUITTUNG anpassbar. Reine GUI-Käufe ohne Chatmeldung werden nicht erfasst.
- **Slime-Chunks** lassen sich nur mit bekanntem Welt-Seed berechnen (Eingabe unter COORDS & CHUNK).
- **Goldene Äpfel** haben in Vanilla keinen Cooldown. Falls der Server einen ohne Anzeige nutzt, GAPPLE TIMER S setzen.
- **Cooldown-Sekunden** werden aus dem Fortschritt der Vanilla-Anzeige geschätzt.
- **Einkaufsliste** nutzt Vanilla-Werkbankrezepte; Barren, Diamanten usw. gelten als Grundrohstoffe.
- **Smart Chat** nutzt den Sichtbarkeits-Filter des Chats; Nachrichten werden nur ausgeblendet.

Daten liegen in `config/hugoutils/`. Lizenz in `fabric.mod.json` vor dem Modrinth-Upload wählen.
