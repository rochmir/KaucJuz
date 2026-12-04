//! Słownik sieci sklepów (GET /api/v1/sieci).

use crate::app::App;
use crate::db::ustawienie;
use crate::wspolne::*;
use hyper::Method;
use serde_json::{json, Value};
use std::sync::Arc;

fn lista(app: &App) -> Wynik {
    let db = app.db();
    let wersja: i64 = ustawienie(&db, "wersja_sieci")?.and_then(|w| w.parse().ok()).unwrap_or(1);
    let mut q = db.prepare("SELECT id, nazwa, litera, kolor, tylko_placowka, aktywna FROM sieci ORDER BY kolejnosc, nazwa")?;
    let sieci = q
        .query_map([], |s| {
            Ok(json!({
                "id": s.get::<_, String>(0)?,
                "nazwa": s.get::<_, String>(1)?,
                "litera": s.get::<_, String>(2)?,
                "kolor": s.get::<_, String>(3)?,
                "tylkoPlacowka": s.get::<_, i64>(4)? == 1,
                "aktywna": s.get::<_, i64>(5)? == 1,
            }))
        })?
        .collect::<rusqlite::Result<Vec<Value>>>()?;
    let tresc = json!({"ok": true, "wersja": wersja, "sieci": sieci}).to_string();
    Ok(wyslij(200, tresc, TYP_JSON, &[("Cache-Control", "no-cache")]))
}

pub async fn obsluz(app: &Arc<App>, req: &mut Zadanie) -> Option<Wynik> {
    if req.sciezka != "/api/v1/sieci" {
        return None;
    }
    Some(if req.metoda == Method::GET { lista(app) } else { Err(Blad::metoda()) })
}
