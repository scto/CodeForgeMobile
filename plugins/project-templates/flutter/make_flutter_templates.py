#!/usr/bin/env python3
"""Erzeugt die Flutter-Projektvorlagen unter plugins/project-templates/src/ (Sprache `dart`, Ebenen common/ + dart/).

Quellen: eigene Zähler-App und die MIT-lizenzierten Apps/Screens aus upstream/fluttertemplates
(bimsina/fluttertemplates.dev). `package:core/` wird zu `package:{{dartName}}/`. Den Ordner android/ legt der erste
Build in CodeForgeMobile per `flutter create --platforms=android .` an.

Aufruf: python3 plugins/project-templates/flutter/make_flutter_templates.py   (danach generate.py wie üblich)
Vorschaubilder: Pillow (wie make_icons.py).
"""
import json
import shutil
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
UP = HERE / "upstream" / "fluttertemplates"
SRC = HERE.parent / "src"
MIN_HOST = "3.6.3"
W, H, SS = 320, 200, 3

APPS = [
    ("auth_flow", "AuthFlowApp", "Flutter · Login-Ablauf", "Flutter: Auth flow",
     "Anmelden, Registrieren, E-Mail-Bestätigung, Passwort zurücksetzen, Einstellungen",
     "Sign in, sign up, email verification, password reset, settings", (103, 80, 164)),
    ("banking_wallet", "BankingWalletApp", "Flutter · Banking-Wallet", "Flutter: Banking wallet",
     "Konten, Karten, Überweisungen, Verlauf", "Accounts, cards, transfers, history", (0, 105, 92)),
    ("food_delivery", "FoodDeliveryApp", "Flutter · Essenslieferung", "Flutter: Food delivery",
     "Restaurants, Menü, Warenkorb, Bestellung verfolgen", "Restaurants, menu, cart, order tracking", (230, 81, 0)),
    ("retail_pos", "RetailPosApp", "Flutter · Kassensystem", "Flutter: Retail POS",
     "Produkte, Warenkorb, Kasse, Belege", "Products, cart, checkout, receipts", (21, 101, 192)),
    ("team_chat", "TeamChatApp", "Flutter · Team-Chat", "Flutter: Team chat",
     "Kanäle, Direktnachrichten, Threads", "Channels, direct messages, threads", (0, 121, 107)),
]

PUBSPEC = """name: {{dartName}}
description: "{desc}"
publish_to: "none"
version: 1.0.0+1

environment:
  sdk: ^3.8.0

dependencies:
  flutter:
    sdk: flutter
  cupertino_icons: ^1.0.8
{extra}
dev_dependencies:
  flutter_test:
    sdk: flutter
  flutter_lints: ^6.0.0

flutter:
  uses-material-design: true
"""

GITIGNORE = """.dart_tool/
.packages
build/
.flutter-plugins
.flutter-plugins-dependencies
android/.gradle/
android/local.properties
android/app/debug/
android/app/profile/
android/app/release/
*.iml
.idea/
"""

ANALYSIS = "include: package:flutter_lints/flutter.yaml\n"

COUNTER_MAIN = """import 'package:flutter/material.dart';

void main() => runApp(const MyApp());

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: '{{projectName}}',
      theme: ThemeData(colorScheme: ColorScheme.fromSeed(seedColor: Colors.indigo)),
      home: const CounterPage(title: '{{projectName}}'),
    );
  }
}

class CounterPage extends StatefulWidget {
  const CounterPage({super.key, required this.title});

  final String title;

  @override
  State<CounterPage> createState() => _CounterPageState();
}

class _CounterPageState extends State<CounterPage> {
  int _counter = 0;

  void _increment() => setState(() => _counter++);

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        backgroundColor: Theme.of(context).colorScheme.inversePrimary,
        title: Text(widget.title),
      ),
      body: Center(
        child: Column(
          mainAxisAlignment: MainAxisAlignment.center,
          children: [
            const Text('Du hast den Knopf so oft gedrückt:'),
            Text('$_counter', style: Theme.of(context).textTheme.headlineMedium),
          ],
        ),
      ),
      floatingActionButton: FloatingActionButton(
        onPressed: _increment,
        tooltip: 'Erhöhen',
        child: const Icon(Icons.add),
      ),
    );
  }
}
"""

COUNTER_TEST = """import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

import 'package:{{dartName}}/main.dart';

void main() {
  testWidgets('Zähler erhöht sich', (tester) async {
    await tester.pumpWidget(const MyApp());
    expect(find.text('0'), findsOneWidget);
    await tester.tap(find.byIcon(Icons.add));
    await tester.pump();
    expect(find.text('1'), findsOneWidget);
  });
}
"""

APP_MAIN = """import 'package:flutter/material.dart';

import 'templates/{folder}/app.dart';

void main() => runApp(
      const MaterialApp(debugShowCheckedModeBanner: false, home: {cls}()),
    );
"""

README = """# {{projectName}}

{text}

Flutter-Projekt aus CodeForgeMobile. Der erste Build (grüner Start-Knopf) legt den Ordner `android/` mit
`flutter create --platforms=android .` an und lädt die Pakete (`flutter pub get`). Flutter selbst kommt aus dem
SDK-Manager (Reiter „Flutter & Rust“).
{credit}"""

CREDIT = """
Quellcode in `lib/` stammt aus [fluttertemplates.dev](https://github.com/bimsina/fluttertemplates.dev)
(MIT, siehe `LICENSE-fluttertemplates`).
"""


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")


def copy_dart(src_dir, dst_dir):
    for f in src_dir.rglob("*"):
        if f.is_file():
            t = dst_dir / f.relative_to(src_dir)
            t.parent.mkdir(parents=True, exist_ok=True)
            if f.suffix == ".dart":
                t.write_text(f.read_text(encoding="utf-8").replace("package:core/", "package:{{dartName}}/"), encoding="utf-8")
            else:
                shutil.copy2(f, t)


def icon(folder, color, label):
    img = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    r, g, b = color
    d.rounded_rectangle([20 * SS, 16 * SS, 300 * SS, 184 * SS], radius=22 * SS, fill=(r, g, b, 40))
    d.rounded_rectangle([110 * SS, 22 * SS, 210 * SS, 178 * SS], radius=14 * SS, fill=(250, 250, 252, 255),
                        outline=(r, g, b, 255), width=3 * SS)
    d.rounded_rectangle([118 * SS, 34 * SS, 202 * SS, 52 * SS], radius=5 * SS, fill=(r, g, b, 255))
    for i in range(label):
        d.rounded_rectangle([118 * SS, (62 + i * 22) * SS, 202 * SS, (78 + i * 22) * SS], radius=5 * SS,
                            fill=(r, g, b, 90 + 30 * (i % 3)))
    # Flutter-Logo (vereinfacht)
    blue, dark = (66, 165, 245, 255), (13, 71, 161, 255)
    d.polygon([(40 * SS, 100 * SS), (74 * SS, 66 * SS), (90 * SS, 66 * SS), (48 * SS, 108 * SS)], fill=blue)
    d.polygon([(56 * SS, 116 * SS), (74 * SS, 98 * SS), (90 * SS, 98 * SS), (64 * SS, 124 * SS)], fill=blue)
    d.polygon([(64 * SS, 124 * SS), (72 * SS, 132 * SS), (90 * SS, 132 * SS), (72 * SS, 114 * SS)], fill=dark)
    img.resize((W, H), Image.LANCZOS).save(folder / "icon.png", optimize=True)


def plugin(name, label_de, label_en, desc_de, desc_en, color, rows, build):
    pid = f"com.codeforge.plugin.{name}.template"
    folder = SRC / pid
    if folder.exists():
        shutil.rmtree(folder)
    tpl = folder / "template"
    build(tpl / "common", tpl / "dart")
    manifest = {
        "id": pid,
        "name": f"{label_de} (Projektvorlage)",
        "version": "1.0.0",
        "apiVersion": 2,
        "publisher": "codeforge",
        "description": f"Flutter-Projektvorlage: {desc_de}.",
        "permissions": [],
        "minHostVersion": MIN_HOST,
        "contributes": {
            "projectTemplates": [{
                "id": name,
                "label": label_de,
                "description": desc_de,
                "l10n": {"en": {"label": label_en, "description": desc_en}},
                "path": "template",
                "languages": ["dart"],
                "android": False,
                "icon": "icon.png",
            }]
        },
    }
    write(folder / "plugin.json", json.dumps(manifest, ensure_ascii=False, indent=2) + "\n")
    icon(folder, color, rows)


def common_files(common, desc, text, extra="", credit=False):
    write(common / "pubspec.yaml", PUBSPEC.replace("{desc}", desc).replace("{extra}", extra))
    write(common / ".gitignore", GITIGNORE)
    write(common / "analysis_options.yaml", ANALYSIS)
    write(common / "README.md", README.replace("{text}", text).replace("{credit}", CREDIT if credit else ""))
    if credit:
        shutil.copy2(UP / "LICENSE", common / "LICENSE-fluttertemplates")


def main():
    def counter(common, dart):
        common_files(common, "Flutter-Zähler-App", "Einfache Zähler-App (Material 3) mit Widget-Test.")
        write(dart / "lib" / "main.dart", COUNTER_MAIN)
        write(dart / "test" / "widget_test.dart", COUNTER_TEST)
    plugin("flutter-counter", "Flutter · Zähler-App", "Flutter: Counter app",
           "Einfache Flutter-App (Material 3) mit Widget-Test", "Simple Flutter app (Material 3) with a widget test",
           (63, 81, 181), 3, counter)

    for folder, cls, label_de, label_en, desc_de, desc_en, color in APPS:
        def build(common, dart, folder=folder, cls=cls, desc_de=desc_de):
            common_files(common, desc_de, f"Komplette Beispiel-App: {desc_de}.", credit=True)
            copy_dart(UP / "lib" / "templates" / folder, dart / "lib" / "templates" / folder)
            write(dart / "lib" / "main.dart", APP_MAIN.replace("{folder}", folder).replace("{cls}", cls))
        plugin("flutter-" + folder.replace("_", "-"), label_de, label_en, desc_de, desc_en, color, 5, build)

    def catalog(common, dart):
        extra = "  salomon_bottom_bar: 3.3.2\n  concentric_transition: 1.0.3\n"
        common_files(common, "Flutter-Widget-Katalog", "Katalog mit rund 250 Screens und Widgets in 38 Kategorien "
                     "zum Ausprobieren auf dem Gerät – Code direkt in `lib/<kategorie>/` übernehmen.", extra, credit=True)
        copy_dart(UP / "lib", dart / "lib")
    plugin("flutter-widget-catalog", "Flutter · Widget-Katalog", "Flutter: Widget catalog",
           "Rund 250 Screens und Widgets in 38 Kategorien zum Ausprobieren und Übernehmen",
           "About 250 screens and widgets in 38 categories to try and reuse", (2, 119, 189), 6, catalog)


if __name__ == "__main__":
    main()
