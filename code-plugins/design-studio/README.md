# Design-Studio

Designs wie in Figma direkt in CodeForgeMobile.

- **Frames** in festen Größen (Smartphone 360×800, Tablet, Desktop, Web, App-Icon, Social-Post, Story, A4, Präsentation) oder frei; anlegen, umbenennen, drehen, Größe ändern, löschen.
- **Zeichnen**: Auswahl, Frame, Rechteck, Ellipse, Linie, Stift, Text; Füllung, Kontur, Dicke, Deckkraft, Eckenradius, Verläufe, Reihenfolge, Gruppen; Lage und Größe (X, Y, B, H) per Zahl.
- **Vorschau** je Frame mit Zoom und Vollbild.
- **Code**: Design-SVG (bearbeitbar mit Live-Vorschau), Frame als SVG, Vector Drawable, Compose-ImageVector und HTML.
- **Import**: SVG als neuer Frame, PNG/JPG/WebP/GIF in den gewählten Frame, `.cfdesign` öffnen.
- **Export**: Frame als SVG/HTML, Design als SVG, PDF mit einer Seite je Frame, dazu Vector Drawable, Compose, PNG (frei und je Dichte) und Data-URI.
- **KI-Entwurf**: Beschreibung eingeben, das Ergebnis wird ein neuer Frame (KI-Anbieter in den Einstellungen nötig).

Dateiformat `.cfdesign`: ein SVG mit `data-cfdesign="1"`; jeder Frame ist ein `<svg data-frame="Name" x y width height>`.
Die Datei lässt sich in jedem Browser oder Vektorprogramm öffnen.

Befehle: „Neues Design“, „Im Design-Studio öffnen“. Mindestversion der App: 3.15.34 (Plugin-API 11).
