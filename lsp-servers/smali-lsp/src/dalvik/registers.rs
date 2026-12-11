//! Registermodell einer Methode: `ins`, `locals`, `total`, `pK → v(locals + K)`.

use super::descriptor::width;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ParamSlot {
    /// Typdeskriptor des Parameters (bei `this` die Klasse)
    pub desc: String,
    pub is_this: bool,
    /// 0-basierte Parameternummer im Prototyp (ohne `this`)
    pub param_no: Option<usize>,
    /// zweites Wort eines `J`/`D`-Parameters
    pub second_half: bool,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RegisterModel {
    pub ins: u32,
    pub locals: u32,
    pub total: u32,
    /// Index = `p`-Nummer
    pub slots: Vec<ParamSlot>,
    /// `.registers`/`.locals` vorhanden?
    pub declared: bool,
}

impl RegisterModel {
    pub fn new(
        is_static: bool,
        owner: Option<&str>,
        params: &[String],
        registers: Option<u32>,
        locals: Option<u32>,
    ) -> Self {
        let mut slots = Vec::new();
        if !is_static {
            slots.push(ParamSlot {
                desc: owner.unwrap_or("Ljava/lang/Object;").to_string(),
                is_this: true,
                param_no: None,
                second_half: false,
            });
        }
        for (i, p) in params.iter().enumerate() {
            slots.push(ParamSlot { desc: p.clone(), is_this: false, param_no: Some(i), second_half: false });
            if width(p) == 2 {
                slots.push(ParamSlot { desc: p.clone(), is_this: false, param_no: Some(i), second_half: true });
            }
        }
        let ins = slots.len() as u32;
        let (total, locals, declared) = match (registers, locals) {
            (Some(r), _) => (r, r.saturating_sub(ins), true),
            (None, Some(l)) => (l + ins, l, true),
            (None, None) => (ins, 0, false),
        };
        Self { ins, locals, total, slots, declared }
    }

    /// `p`/`v`-Register → absoluter `v`-Index.
    pub fn to_v(&self, is_param: bool, index: u32) -> u32 {
        if is_param { self.locals + index } else { index }
    }

    /// Absoluter `v`-Index → `p`-Nummer, falls im Parameterbereich.
    pub fn to_p(&self, v: u32) -> Option<u32> {
        (v >= self.locals && v < self.total).then(|| v - self.locals)
    }

    pub fn slot(&self, p: u32) -> Option<&ParamSlot> {
        self.slots.get(p as usize)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn ps(v: &[&str]) -> Vec<String> {
        v.iter().map(|s| s.to_string()).collect()
    }

    #[test]
    fn reference_table() {
        // 1: nicht statisch (IJ), .locals 2
        let m = RegisterModel::new(false, Some("LFoo;"), &ps(&["I", "J"]), None, Some(2));
        assert_eq!((m.ins, m.total), (4, 6));
        assert_eq!(m.to_v(true, 0), 2);
        assert_eq!(m.to_v(true, 1), 3);
        assert_eq!((m.to_v(true, 2), m.to_v(true, 3)), (4, 5));
        // 2: statisch
        let m = RegisterModel::new(true, None, &ps(&["I", "J"]), None, Some(2));
        assert_eq!(m.ins, 3);
        assert_eq!(m.slot(0).unwrap().desc, "I");
        // 3: Arrays haben Breite 1
        let m = RegisterModel::new(false, None, &ps(&["[J", "[D"]), None, Some(0));
        assert_eq!(m.ins, 3);
        assert_eq!(m.to_v(true, 2), 2);
        // Referenz §2
        let m = RegisterModel::new(false, None, &ps(&["I", "J", "[D", "Ljava/lang/String;"]), None, Some(3));
        assert_eq!((m.ins, m.total), (6, 9));
        assert_eq!(m.to_v(true, 5), 8);
        assert!(m.slot(3).unwrap().second_half);
        // .registers
        let m = RegisterModel::new(false, None, &ps(&["I"]), Some(5), None);
        assert_eq!((m.locals, m.to_p(4)), (3, Some(1)));
    }
}
