//! Opcode-Tabelle: Name → Instruktionsformat, Registerbreiten, Beschreibung.

use std::collections::HashMap;
use std::sync::LazyLock;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Format {
    F10x,
    F12x,
    F11n,
    F11x,
    F10t,
    F20t,
    F22x,
    F21t,
    F21s,
    F21h,
    F21c,
    F23x,
    F22b,
    F22t,
    F22s,
    F22c,
    F30t,
    F32x,
    F31i,
    F31t,
    F31c,
    F35c,
    F3rc,
    F45cc,
    F4rcc,
    F51l,
}

/// Wie die Registeroperanden eines Formats geschrieben werden.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RegShape {
    /// einzelne Register `vA, vB …` mit festen Breiten
    Plain,
    /// `{vC, vD, vE, vF, vG}` – höchstens 5, je 4 Bit
    List,
    /// `{vCCCC .. vNNNN}` – Start 16 Bit, Anzahl ≤ 255
    Range,
}

impl Format {
    pub fn id(self) -> &'static str {
        use Format::*;
        match self {
            F10x => "10x",
            F12x => "12x",
            F11n => "11n",
            F11x => "11x",
            F10t => "10t",
            F20t => "20t",
            F22x => "22x",
            F21t => "21t",
            F21s => "21s",
            F21h => "21h",
            F21c => "21c",
            F23x => "23x",
            F22b => "22b",
            F22t => "22t",
            F22s => "22s",
            F22c => "22c",
            F30t => "30t",
            F32x => "32x",
            F31i => "31i",
            F31t => "31t",
            F31c => "31c",
            F35c => "35c",
            F3rc => "3rc",
            F45cc => "45cc",
            F4rcc => "4rcc",
            F51l => "51l",
        }
    }

    /// Bitbreiten der einzelnen Registeroperanden (nur `RegShape::Plain`).
    pub fn reg_widths(self) -> &'static [u8] {
        use Format::*;
        match self {
            F10x | F10t | F20t | F30t | F35c | F3rc | F45cc | F4rcc => &[],
            F12x | F22c | F22t | F22s => &[4, 4],
            F11n => &[4],
            F11x | F21t | F21s | F21h | F21c | F31i | F31t | F31c | F51l => &[8],
            F22x => &[8, 16],
            F32x => &[16, 16],
            F23x => &[8, 8, 8],
            F22b => &[8, 8],
        }
    }

    pub fn shape(self) -> RegShape {
        match self {
            Format::F35c | Format::F45cc => RegShape::List,
            Format::F3rc | Format::F4rcc => RegShape::Range,
            _ => RegShape::Plain,
        }
    }

    /// Operandenschreibweise für Hover.
    pub fn syntax(self) -> &'static str {
        use Format::*;
        match self {
            F10x => "(keine Operanden)",
            F12x => "vA, vB",
            F11n => "vA, #+B",
            F11x => "vAA",
            F10t => ":label (+AA)",
            F20t => ":label (+AAAA)",
            F22x => "vAA, vBBBB",
            F21t => "vAA, :label",
            F21s => "vAA, #+BBBB",
            F21h => "vAA, #+BBBB0000…",
            F21c => "vAA, Typ | Feld | String",
            F23x => "vAA, vBB, vCC",
            F22b => "vAA, vBB, #+CC",
            F22t => "vA, vB, :label",
            F22s => "vA, vB, #+CCCC",
            F22c => "vA, vB, Typ | Feld",
            F30t => ":label (+AAAAAAAA)",
            F32x => "vAAAA, vBBBB",
            F31i => "vAA, #+BBBBBBBB",
            F31t => "vAA, :payload",
            F31c => "vAA, String",
            F35c => "{vC, vD, vE, vF, vG}, Methode | Typ",
            F3rc => "{vCCCC .. vNNNN}, Methode | Typ",
            F45cc => "{vC, vD, vE, vF, vG}, Methode, Prototyp",
            F4rcc => "{vCCCC .. vNNNN}, Methode, Prototyp",
            F51l => "vAA, #+BBBBBBBBBBBBBBBB",
        }
    }
}

#[derive(Debug, Clone)]
pub struct OpInfo {
    pub name: String,
    pub format: Format,
    pub description: String,
}

impl OpInfo {
    /// Betrifft die Instruktion Wide-Werte (Registerpaar vN/vN+1)?
    pub fn is_wide(&self) -> bool {
        let n = &self.name;
        n.contains("-wide") || n.contains("long") || n.contains("double")
    }

    /// Ist es ein `invoke-*` (für die Aritätsprüfung)?
    pub fn is_invoke(&self) -> bool {
        self.name.starts_with("invoke-")
    }

    pub fn is_static_invoke(&self) -> bool {
        self.name.starts_with("invoke-static") || self.name.starts_with("invoke-custom")
    }

    /// Markdown-Beschreibung für Hover.
    pub fn hover_markdown(&self) -> String {
        let f = self.format;
        let widths = match f.shape() {
            RegShape::Plain if f.reg_widths().is_empty() => "keine Registeroperanden".to_string(),
            RegShape::Plain => {
                let names = ["A", "B", "C"];
                f.reg_widths()
                    .iter()
                    .enumerate()
                    .map(|(i, w)| {
                        let max = (1u32 << w) - 1;
                        format!("{}: {w} Bit (max. `v{max}`)", names[i])
                    })
                    .collect::<Vec<_>>()
                    .join(" · ")
            }
            RegShape::List => "bis zu 5 Register, je 4 Bit (max. `v15`) – sonst `/range`".to_string(),
            RegShape::Range => "zusammenhängender Bereich, Start 16 Bit, höchstens 255 Register".to_string(),
        };
        let mut s = format!(
            "**`{}`** — Format `{}`\n\n```smali\n{} {}\n```\n\n{}\n\n**Registerbreiten:** {}",
            self.name,
            f.id(),
            self.name,
            f.syntax(),
            self.description,
            widths
        );
        if self.is_wide() {
            s.push_str("\n\n**Wide:** Werte `J`/`D` belegen das Registerpaar `vN`, `vN+1`.");
        }
        s
    }
}

static TABLE: LazyLock<HashMap<String, OpInfo>> = LazyLock::new(build);

pub fn lookup(name: &str) -> Option<&'static OpInfo> {
    TABLE.get(name)
}

pub fn all() -> impl Iterator<Item = &'static OpInfo> {
    TABLE.values()
}

/// Tippfehler-Vorschlag (Levenshtein ≤ 2).
pub fn suggest(name: &str) -> Option<&'static str> {
    TABLE
        .keys()
        .map(|k| (levenshtein(name, k), k))
        .filter(|(d, _)| *d <= 2)
        .min()
        .map(|(_, k)| k.as_str())
}

fn levenshtein(a: &str, b: &str) -> usize {
    let b: Vec<char> = b.chars().collect();
    let mut prev: Vec<usize> = (0..=b.len()).collect();
    for (i, ca) in a.chars().enumerate() {
        let mut cur = vec![i + 1];
        for (j, cb) in b.iter().enumerate() {
            let cost = usize::from(ca != *cb);
            cur.push((prev[j] + cost).min(prev[j + 1] + 1).min(cur[j] + 1));
        }
        prev = cur;
    }
    prev[b.len()]
}

fn build() -> HashMap<String, OpInfo> {
    use Format::*;
    let mut m = HashMap::new();
    let mut add = |name: &str, format: Format, desc: &str| {
        m.insert(name.to_string(), OpInfo { name: name.to_string(), format, description: desc.to_string() });
    };

    add("nop", F10x, "Keine Operation (auch Platzhalter vor Payloads).");
    for (suffix, what) in [("", "Wert (32 Bit)"), ("-wide", "Wide-Wert (64 Bit, Registerpaar)"), ("-object", "Objektreferenz")] {
        add(&format!("move{suffix}"), F12x, &format!("Kopiert einen {what} von `vB` nach `vA`."));
        add(&format!("move{suffix}/from16"), F22x, &format!("Kopiert einen {what} von `vBBBB` (16 Bit) nach `vAA` (8 Bit)."));
        add(&format!("move{suffix}/16"), F32x, &format!("Kopiert einen {what} zwischen 16-Bit-Registern."));
        add(&format!("move-result{suffix}"), F11x, &format!("Speichert das Ergebnis ({what}) des vorangehenden `invoke-*`/`filled-new-array` in `vAA`."));
        let ret = if suffix.is_empty() { "return".to_string() } else { format!("return{suffix}") };
        add(&ret, F11x, &format!("Gibt einen {what} aus `vAA` zurück."));
    }
    add("move-exception", F11x, "Speichert die gefangene Exception in `vAA` (erste Instruktion eines Handlers).");
    add("return-void", F10x, "Rückkehr aus einer `void`-Methode.");
    add("const/4", F11n, "Lädt ein 4-Bit-Literal (−8…7, vorzeichenerweitert) in `vA`.");
    add("const/16", F21s, "Lädt ein 16-Bit-Literal (vorzeichenerweitert) in `vAA`.");
    add("const", F31i, "Lädt ein 32-Bit-Literal in `vAA`.");
    add("const/high16", F21h, "Lädt ein Literal in die oberen 16 Bit von `vAA` (z. B. float-Konstanten).");
    add("const-wide/16", F21s, "Lädt ein 16-Bit-Literal, erweitert auf 64 Bit, in `vAA`/`vAA+1`.");
    add("const-wide/32", F31i, "Lädt ein 32-Bit-Literal, erweitert auf 64 Bit, in `vAA`/`vAA+1`.");
    add("const-wide", F51l, "Lädt ein 64-Bit-Literal in `vAA`/`vAA+1`.");
    add("const-wide/high16", F21h, "Lädt ein Literal in die oberen 16 Bit eines Wide-Werts (z. B. double-Konstanten).");
    add("const-string", F21c, "Lädt eine String-Referenz in `vAA`.");
    add("const-string/jumbo", F31c, "Lädt eine String-Referenz (32-Bit-Index) in `vAA`.");
    add("const-class", F21c, "Lädt die `Class`-Referenz eines Typs in `vAA`.");
    add("const-method-handle", F21c, "Lädt ein MethodHandle in `vAA`.");
    add("const-method-type", F21c, "Lädt einen MethodType in `vAA`.");
    add("monitor-enter", F11x, "Betritt den Monitor des Objekts in `vAA` (`synchronized`).");
    add("monitor-exit", F11x, "Verlässt den Monitor des Objekts in `vAA`.");
    add("check-cast", F21c, "Wirft `ClassCastException`, wenn `vAA` nicht in den Typ umwandelbar ist.");
    add("instance-of", F22c, "`vA` = 1, wenn `vB` eine Instanz des Typs ist, sonst 0.");
    add("array-length", F12x, "`vA` = Länge des Arrays in `vB`.");
    add("new-instance", F21c, "Erzeugt eine (nicht initialisierte) Instanz des Typs in `vAA`; danach `invoke-direct …-><init>`.");
    add("new-array", F22c, "`vA` = neues Array des Typs mit Länge `vB`.");
    add("filled-new-array", F35c, "Erzeugt ein Array aus den Registern; Ergebnis per `move-result-object`.");
    add("filled-new-array/range", F3rc, "Wie `filled-new-array`, Register als Bereich.");
    add("fill-array-data", F31t, "Füllt das Array in `vAA` aus einem `.array-data`-Payload.");
    add("throw", F11x, "Wirft die Exception in `vAA`.");
    add("goto", F10t, "Unbedingter Sprung (8-Bit-Offset).");
    add("goto/16", F20t, "Unbedingter Sprung (16-Bit-Offset).");
    add("goto/32", F30t, "Unbedingter Sprung (32-Bit-Offset).");
    add("packed-switch", F31t, "Sprungtabelle über aufeinanderfolgende Schlüssel (`.packed-switch`-Payload).");
    add("sparse-switch", F31t, "Sprungtabelle über sortierte Schlüssel (`.sparse-switch`-Payload).");
    for (n, d) in [
        ("cmpl-float", "Vergleicht zwei floats (NaN → −1)."),
        ("cmpg-float", "Vergleicht zwei floats (NaN → 1)."),
        ("cmpl-double", "Vergleicht zwei doubles (NaN → −1); `vBB`/`vCC` sind Registerpaare."),
        ("cmpg-double", "Vergleicht zwei doubles (NaN → 1); `vBB`/`vCC` sind Registerpaare."),
        ("cmp-long", "Vergleicht zwei longs; `vBB`/`vCC` sind Registerpaare."),
    ] {
        add(n, F23x, &format!("{d} Ergebnis −1/0/1 in `vAA`."));
    }
    for (c, op) in [("eq", "=="), ("ne", "!="), ("lt", "<"), ("ge", ">="), ("gt", ">"), ("le", "<=")] {
        add(&format!("if-{c}"), F22t, &format!("Springt zum Label, wenn `vA {op} vB`."));
        add(&format!("if-{c}z"), F21t, &format!("Springt zum Label, wenn `vAA {op} 0`."));
    }
    for (suffix, what) in [
        ("", "int/float"),
        ("-wide", "long/double (Registerpaar)"),
        ("-object", "Objektreferenz"),
        ("-boolean", "boolean"),
        ("-byte", "byte"),
        ("-char", "char"),
        ("-short", "short"),
    ] {
        add(&format!("aget{suffix}"), F23x, &format!("`vAA` = `vBB[vCC]` ({what})."));
        add(&format!("aput{suffix}"), F23x, &format!("`vBB[vCC]` = `vAA` ({what})."));
        add(&format!("iget{suffix}"), F22c, &format!("Liest das Instanzfeld ({what}) des Objekts `vB` nach `vA`."));
        add(&format!("iput{suffix}"), F22c, &format!("Schreibt `vA` ({what}) in das Instanzfeld des Objekts `vB`."));
        add(&format!("sget{suffix}"), F21c, &format!("Liest das statische Feld ({what}) nach `vAA`."));
        add(&format!("sput{suffix}"), F21c, &format!("Schreibt `vAA` ({what}) in das statische Feld."));
    }
    for (kind, d) in [
        ("virtual", "Ruft eine virtuelle Methode auf (Receiver im ersten Register)."),
        ("super", "Ruft die Methode der Oberklasse auf."),
        ("direct", "Ruft eine private Methode oder einen Konstruktor (`<init>`) auf."),
        ("static", "Ruft eine statische Methode auf (kein Receiver)."),
        ("interface", "Ruft eine Interface-Methode auf."),
    ] {
        add(&format!("invoke-{kind}"), F35c, d);
        add(&format!("invoke-{kind}/range"), F3rc, &format!("{d} Register als zusammenhängender Bereich."));
    }
    add("invoke-polymorphic", F45cc, "Signatur-polymorpher Aufruf (MethodHandle.invoke*).");
    add("invoke-polymorphic/range", F4rcc, "Signatur-polymorpher Aufruf, Register als Bereich.");
    add("invoke-custom", F35c, "Aufruf über eine Call-Site (invokedynamic).");
    add("invoke-custom/range", F3rc, "Aufruf über eine Call-Site, Register als Bereich.");

    for (n, d) in [
        ("neg-int", "`vA` = −`vB` (int)."),
        ("not-int", "`vA` = ~`vB` (int)."),
        ("neg-long", "`vA` = −`vB` (long, Registerpaare)."),
        ("not-long", "`vA` = ~`vB` (long, Registerpaare)."),
        ("neg-float", "`vA` = −`vB` (float)."),
        ("neg-double", "`vA` = −`vB` (double, Registerpaare)."),
    ] {
        add(n, F12x, d);
    }
    let prims = ["int", "long", "float", "double"];
    for from in prims {
        for to in prims {
            if from != to {
                add(&format!("{from}-to-{to}"), F12x, &format!("Konvertiert `vB` ({from}) nach `vA` ({to})."));
            }
        }
    }
    for to in ["byte", "char", "short"] {
        add(&format!("int-to-{to}"), F12x, &format!("Konvertiert `vB` (int) nach `vA` ({to})."));
    }
    let ops = [
        ("add", "+"),
        ("sub", "−"),
        ("mul", "×"),
        ("div", "÷"),
        ("rem", "Rest"),
        ("and", "&"),
        ("or", "|"),
        ("xor", "^"),
        ("shl", "<<"),
        ("shr", ">>"),
        ("ushr", ">>>"),
    ];
    for ty in prims {
        for (op, sym) in ops {
            let is_int_op = matches!(op, "and" | "or" | "xor" | "shl" | "shr" | "ushr");
            if is_int_op && (ty == "float" || ty == "double") {
                continue;
            }
            add(&format!("{op}-{ty}"), F23x, &format!("`vAA` = `vBB` {sym} `vCC` ({ty})."));
            add(&format!("{op}-{ty}/2addr"), F12x, &format!("`vA` = `vA` {sym} `vB` ({ty})."));
        }
    }
    for (op, sym) in ops {
        if !matches!(op, "sub" | "shl" | "shr" | "ushr") {
            add(&format!("{op}-int/lit16"), F22s, &format!("`vA` = `vB` {sym} Literal (16 Bit)."));
        }
        let lit8 = if op == "sub" { "rsub-int/lit8".to_string() } else { format!("{op}-int/lit8") };
        let d = if op == "sub" { "`vAA` = Literal − `vBB` (8 Bit).".to_string() } else { format!("`vAA` = `vBB` {sym} Literal (8 Bit).") };
        add(&lit8, F22b, &d);
    }
    add("rsub-int", F22s, "`vA` = Literal − `vB` (16 Bit).");
    m
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn formats() {
        assert_eq!(lookup("move-object").unwrap().format, Format::F12x);
        assert_eq!(lookup("move-object/from16").unwrap().format, Format::F22x);
        assert_eq!(lookup("iget-object").unwrap().format, Format::F22c);
        assert_eq!(lookup("if-eqz").unwrap().format, Format::F21t);
        assert_eq!(lookup("invoke-virtual/range").unwrap().format, Format::F3rc);
        assert_eq!(lookup("add-int/lit8").unwrap().format, Format::F22b);
        assert_eq!(lookup("rsub-int").unwrap().format, Format::F22s);
        assert_eq!(lookup("shl-long/2addr").unwrap().format, Format::F12x);
        assert!(lookup("and-float").is_none());
        assert!(all().count() > 200);
    }

    #[test]
    fn suggestion() {
        assert_eq!(suggest("invoke-virtul"), Some("invoke-virtual"));
    }
}
