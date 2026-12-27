//! Typdeskriptoren und Prototypen (`I`, `[J`, `Lpkg/A$B;`, `(IJ)V`).

use std::ops::Range;

/// Liest genau einen Typ ab `pos`; liefert das Ende (exklusiv).
pub fn parse_type_at(s: &str, pos: usize, allow_void: bool) -> Result<usize, String> {
    let bytes = s.as_bytes();
    let mut i = pos;
    let mut dims = 0usize;
    while i < bytes.len() && bytes[i] == b'[' {
        dims += 1;
        i += 1;
    }
    if dims > 255 {
        return Err("mehr als 255 Array-Dimensionen".into());
    }
    let Some(&c) = bytes.get(i) else {
        return Err(if dims > 0 { "Elementtyp nach `[` fehlt".into() } else { "Typ fehlt".into() });
    };
    match c {
        b'Z' | b'B' | b'S' | b'C' | b'I' | b'J' | b'F' | b'D' => Ok(i + 1),
        b'V' if dims > 0 => Err("`[V` ist ungültig (Array von void)".into()),
        b'V' if allow_void => Ok(i + 1),
        b'V' => Err("`V` (void) ist nur als Rückgabetyp erlaubt".into()),
        b'L' => {
            let rest = &s[i + 1..];
            match rest.find(';') {
                Some(0) => Err("leerer Klassenname `L;`".into()),
                Some(n) => {
                    let name = &rest[..n];
                    if let Some(bad) = name.chars().find(|ch| matches!(ch, '(' | ')' | '[' | '.' | ' ' | ':')) {
                        return Err(format!("ungültiges Zeichen `{bad}` im Klassennamen"));
                    }
                    Ok(i + 1 + n + 1)
                }
                None => Err(format!("`;` fehlt am Ende von `{}`", &s[pos..])),
            }
        }
        _ => {
            let ch = s[i..].chars().next().unwrap_or('?');
            Err(format!("unbekannter Typbuchstabe `{ch}`"))
        }
    }
}

/// Validiert einen vollständigen Einzeltyp.
pub fn validate_type(s: &str, allow_void: bool) -> Result<(), String> {
    let end = parse_type_at(s, 0, allow_void)?;
    if end != s.len() {
        return Err(format!("unerwarteter Rest `{}` nach Typ", &s[end..]));
    }
    Ok(())
}

/// Zerlegt eine Typfolge (Inhalt einer Parameterliste) in Einzeltypen mit Byte-Bereichen.
pub fn split_types(s: &str) -> Result<Vec<Range<usize>>, (usize, String)> {
    let mut out = Vec::new();
    let mut i = 0;
    while i < s.len() {
        let end = parse_type_at(s, i, false).map_err(|e| (i, e))?;
        out.push(i..end);
        i = end;
    }
    Ok(out)
}

/// Prototyp `(params)ret` → (Parameter, Rückgabe).
pub fn parse_proto(proto: &str) -> Result<(Vec<String>, String), String> {
    let Some(rest) = proto.strip_prefix('(') else {
        return Err("Prototyp muss mit `(` beginnen".into());
    };
    let Some(close) = rest.find(')') else {
        return Err("`)` fehlt im Prototyp".into());
    };
    let params_s = &rest[..close];
    let ret = &rest[close + 1..];
    let params = split_types(params_s)
        .map_err(|(_, e)| e)?
        .into_iter()
        .map(|r| params_s[r].to_string())
        .collect();
    if ret.is_empty() {
        return Err("Rückgabetyp fehlt".into());
    }
    validate_type(ret, true)?;
    Ok((params, ret.to_string()))
}

/// Registerbreite eines Parameters: `J`/`D` = 2, sonst 1 (auch `[J`).
pub fn width(desc: &str) -> u32 {
    if desc == "J" || desc == "D" { 2 } else { 1 }
}

pub fn is_wide(desc: &str) -> bool {
    width(desc) == 2
}

/// Klassenanteil eines (Array-)Typs: `[[Lpkg/A;` → `Lpkg/A;`.
pub fn class_part(desc: &str) -> Option<&str> {
    let d = desc.trim_start_matches('[');
    (d.starts_with('L') && d.ends_with(';') && d.len() > 2).then_some(d)
}

fn primitive(c: char) -> Option<&'static str> {
    Some(match c {
        'V' => "void",
        'Z' => "boolean",
        'B' => "byte",
        'S' => "short",
        'C' => "char",
        'I' => "int",
        'J' => "long",
        'F' => "float",
        'D' => "double",
        _ => return None,
    })
}

/// Java-Name mit Paket: `[Lpkg/Outer$Inner;` → `pkg.Outer.Inner[]`.
pub fn java_name(desc: &str) -> String {
    render(desc, false)
}

/// Kurzform für Signaturen: `java.lang.` wird weggelassen (`String[]`).
pub fn short_name(desc: &str) -> String {
    render(desc, true)
}

fn render(desc: &str, short: bool) -> String {
    let dims = desc.len() - desc.trim_start_matches('[').len();
    let base = &desc[dims..];
    let mut name = if base.len() == 1 {
        primitive(base.chars().next().unwrap_or('?')).unwrap_or(base).to_string()
    } else if let Some(inner) = base.strip_prefix('L').and_then(|b| b.strip_suffix(';')) {
        let n = inner.replace(['/', '$'], ".");
        match n.strip_prefix("java.lang.") {
            Some(simple) if short && !simple.contains('.') => simple.to_string(),
            _ => n,
        }
    } else {
        base.to_string()
    };
    for _ in 0..dims {
        name.push_str("[]");
    }
    name
}

/// `Lpkg/Foo;->bar(IJ)[Ljava/lang/String;` → `String[] pkg.Foo.bar(int, long)`.
pub fn method_signature(owner: Option<&str>, name: &str, proto: &str) -> String {
    let (params, ret) = match parse_proto(proto) {
        Ok(v) => v,
        Err(_) => return format!("{name}{proto}"),
    };
    let params: Vec<String> = params.iter().map(|p| short_name(p)).collect();
    let owner = owner.map(|o| format!("{}.", java_name(o))).unwrap_or_default();
    format!("{} {owner}{name}({})", short_name(&ret), params.join(", "))
}

/// `Lpkg/Foo;->count:I` → `int pkg.Foo.count`.
pub fn field_signature(owner: Option<&str>, name: &str, ty: &str) -> String {
    let owner = owner.map(|o| format!("{}.", java_name(o))).unwrap_or_default();
    format!("{} {owner}{name}", short_name(ty))
}

/// Anzahl der Parameter-Wörter eines Prototyps (ohne Receiver).
pub fn param_words(params: &[String]) -> u32 {
    params.iter().map(|p| width(p)).sum()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn names() {
        assert_eq!(java_name("Lpkg/A$B;"), "pkg.A.B");
        assert_eq!(java_name("[[I"), "int[][]");
        assert_eq!(short_name("[Ljava/lang/String;"), "String[]");
        assert_eq!(short_name("Ljava/lang/reflect/Method;"), "java.lang.reflect.Method");
    }

    #[test]
    fn signatures() {
        assert_eq!(
            method_signature(Some("Lpkg/Foo;"), "bar", "(IJ)[Ljava/lang/String;"),
            "String[] pkg.Foo.bar(int, long)"
        );
        assert_eq!(field_signature(Some("Lpkg/Foo;"), "count", "I"), "int pkg.Foo.count");
    }

    #[test]
    fn errors() {
        assert!(validate_type("Lfoo/Bar", false).is_err());
        assert!(validate_type("[V", true).is_err());
        assert!(validate_type("L;", false).is_err());
        assert!(validate_type("X", false).is_err());
        assert!(parse_proto("(V)V").is_err());
        assert_eq!(parse_proto("(I[JLa/B;)V").unwrap().0, vec!["I", "[J", "La/B;"]);
    }
}
