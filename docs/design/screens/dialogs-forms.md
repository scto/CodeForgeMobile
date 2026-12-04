# Dialoge und Formulare – UI3-Spezifikation (Stufe 1–3)

Vorschau: `screenshots/ui3_dialog_form_light.png`.

- Dialog: `CfDialog` – Radius 16, panel, Titel 15 sp SemiBold, Text 13 sp, Buttons Text (labelLarge) rechts:
  Abbrechen (textSecondary), Bestätigen (brand) bzw. destruktiv (error). Max. Breite 560 dp.
- Eingabe-Dialoge (Umbenennen, neuer Branch): ein `CfField` im Dialog, Fokus und Tastatur sofort.
- Formular-Screen: Gruppen mit `CfField`, Label darüber, Pflicht „*“, Fehler unter dem Feld; Absenden unten
  fixiert volle Breite; während Senden Button mit 16-dp-Spinner.
- Auswahl: ≤ 3 Optionen `CfSegmentedControl`, ≤ 8 `CfChip`-Reihe, sonst Auswahl-Zeile → Sheet mit Liste.
- Bottom-Sheets: Radius 16 oben, Ziehgriff 32×4, Kopf `CfPanelHeader` ohne Haarlinie oben.
- Menüs (DropdownMenu): Zeilen 40 dp, Text 13 sp, Icons 18 dp, destruktive Einträge error.
