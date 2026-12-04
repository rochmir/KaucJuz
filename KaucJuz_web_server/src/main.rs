//! KaucJuż – serwer strony i API: pliki statyczne, zdjęcia bonów, zapisy na testy, API v1, panel admina.
//! Nie logujemy ścieżek żądań (zawierają tokeny udostępnień), e-maili ani adresów IP.

mod admin;
mod admin_proby;
mod admin_wspolne;
mod admin_wydania;
mod admin_zip;
mod app;
mod bony;
mod czlonkostwo;
mod db;
mod grupy;
mod konta;
mod krypto;
mod publiczne;
mod sieci;
mod strona;
mod udostepnienia;
mod wspolne;
mod zalaczniki;
mod zaproszenia;
mod zgloszenia;
mod znajomi;

use app::App;
use hyper::body::Incoming;
use hyper::server::conn::http1;
use hyper::service::service_fn;
use hyper::Request;
use hyper_util::rt::{TokioIo, TokioTimer};
use hyper_util::server::graceful::GracefulShutdown;
use std::net::SocketAddr;
use std::path::{Path, PathBuf};
use std::sync::Arc;
use std::time::Duration;
use wspolne::{log, Blad, Odp, Zadanie};

fn port() -> u16 {
    std::env::var("PORT").ok().and_then(|p| p.parse().ok()).filter(|p| *p != 0).unwrap_or(8080)
}

/// (bajty, liczba plików) w katalogu, rekurencyjnie
fn rozmiar_katalogu(dir: &Path) -> (u64, u64) {
    let Ok(wpisy) = std::fs::read_dir(dir) else { return (0, 0) };
    wpisy.flatten().fold((0, 0), |(b, p), w| match w.file_type() {
        Ok(t) if t.is_dir() => {
            let (bb, pp) = rozmiar_katalogu(&w.path());
            (b + bb, p + pp)
        }
        Ok(t) if t.is_file() => (b + w.metadata().map_or(0, |m| m.len()), p + 1),
        _ => (b, p),
    })
}

fn przygotuj() -> Result<Arc<App>, Box<dyn std::error::Error>> {
    let data_dir = PathBuf::from(std::env::var("DATA_DIR").ok().filter(|v| !v.is_empty()).unwrap_or_else(|| "/data".into()));
    for pod in ["zdjecia", "zalaczniki", "tmp", "apk"] {
        std::fs::create_dir_all(data_dir.join(pod))?;
    }
    let krypto = krypto::Krypto::nowe(&data_dir)?;
    let baza = db::otworz(&data_dir)?;
    let app = Arc::new(App::nowa(baza, krypto, data_dir));
    konta::zapewnij_ownera(&app, &app.db());
    if app.owner_email.is_none() {
        log("UWAGA: brak OWNER_EMAIL – panel admina wyłączony.");
    }
    // sprzątanie niedokończonych wysyłek po poprzednim uruchomieniu
    for f in std::fs::read_dir(app.tmp_dir())?.flatten() {
        let _ = std::fs::remove_file(f.path());
    }
    app.dodaj_bajty(rozmiar_katalogu(&app.zdjecia_dir()).0 + rozmiar_katalogu(&app.zalaczniki_dir()).0);
    let dzien = strona::dzisiaj();
    let ile = rozmiar_katalogu(&app.zdjecia_dir().join(&dzien)).1;
    *app.zdjecia_dzis.lock().unwrap() = (dzien, ile);
    if let Ok(tekst) = std::fs::read_to_string(app.testerzy_plik()) {
        let mut testerzy = app.testerzy.lock().unwrap();
        for linia in tekst.lines() {
            if let Ok(v) = serde_json::from_str::<serde_json::Value>(linia) {
                if let Some(e) = v["email"].as_str() {
                    testerzy.insert(e.to_string());
                }
            }
        }
    }
    Ok(app)
}

async fn obsluz_api(app: &Arc<App>, req: &mut Zadanie) -> Odp {
    macro_rules! moduly {
        ($($m:ident),*) => {$(
            if let Some(w) = $m::obsluz(app, req).await {
                return w.unwrap_or_else(Blad::odpowiedz);
            }
        )*};
    }
    moduly!(konta, sieci, bony, udostepnienia, znajomi, grupy, zaproszenia, zgloszenia, publiczne);
    if app.owner_email.is_some() {
        moduly!(admin);
    }
    Blad::new(404, "NIE_ZNALEZIONO", "Nie znaleziono.").odpowiedz()
}

async fn obsluz(app: Arc<App>, zadanie: Request<Incoming>, peer: String) -> Result<Odp, std::convert::Infallible> {
    let (czesci, cialo) = zadanie.into_parts();
    let mut req = Zadanie {
        metoda: czesci.method,
        sciezka: czesci.uri.path().to_string(),
        query: czesci.uri.query().unwrap_or("").to_string(),
        naglowki: czesci.headers,
        peer,
        cialo: Some(cialo),
    };
    // 10 min: wgrywanie APK (do 200 MB) trwa dłużej niż minutę
    let praca = async {
        if req.sciezka.starts_with("/api/v1/") {
            obsluz_api(&app, &mut req).await
        } else {
            strona::obsluz(&app, &mut req).await
        }
    };
    Ok(tokio::time::timeout(Duration::from_secs(600), praca)
        .await
        .unwrap_or_else(|_| Blad::new(408, "NIEPOPRAWNE_DANE", "Przekroczono czas żądania.").zamknij().odpowiedz()))
}

async fn sygnal() {
    #[cfg(unix)]
    {
        let mut term = tokio::signal::unix::signal(tokio::signal::unix::SignalKind::terminate()).expect("SIGTERM");
        tokio::select! { _ = term.recv() => {}, _ = tokio::signal::ctrl_c() => {} }
    }
    #[cfg(not(unix))]
    let _ = tokio::signal::ctrl_c().await;
}

/// `kaucjuz-web healthz` – dla HEALTHCHECK w Dockerze
fn sprawdz_zdrowie() -> bool {
    use std::io::{Read, Write};
    let Ok(mut s) = std::net::TcpStream::connect(("127.0.0.1", port())) else { return false };
    let _ = s.set_read_timeout(Some(Duration::from_secs(4)));
    let mut odp = String::new();
    s.write_all(b"GET /healthz HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n").is_ok()
        && s.read_to_string(&mut odp).is_ok()
        && odp.starts_with("HTTP/1.1 200")
}

#[tokio::main]
async fn main() -> Result<(), Box<dyn std::error::Error>> {
    if std::env::args().nth(1).as_deref() == Some("healthz") {
        std::process::exit(if sprawdz_zdrowie() { 0 } else { 1 });
    }
    let app = przygotuj().map_err(|e| format!("Nie udało się uruchomić serwera: {e}"))?;

    let sprzatacz = app.clone();
    tokio::spawn(async move {
        let mut co = tokio::time::interval(Duration::from_secs(600));
        loop {
            co.tick().await;
            sprzatacz.posprzataj_limity();
            sprzatacz.admin.posprzataj();
            konta::posprzataj_sesje(&sprzatacz.db());
            zaproszenia::posprzataj(&sprzatacz.db());
        }
    });

    let nasluch = tokio::net::TcpListener::bind(SocketAddr::from(([0, 0, 0, 0], port()))).await?;
    log(format!("Serwer działa na porcie {}", port()));
    let zamykanie = GracefulShutdown::new();
    let mut stop = std::pin::pin!(sygnal());
    loop {
        tokio::select! {
            polaczenie = nasluch.accept() => {
                let Ok((gniazdo, adres)) = polaczenie else {
                    tokio::time::sleep(Duration::from_millis(100)).await;
                    continue;
                };
                let app = app.clone();
                let peer = adres.ip().to_string();
                let serwis = service_fn(move |r| obsluz(app.clone(), r, peer.clone()));
                let c = http1::Builder::new()
                    .timer(TokioTimer::new())
                    .header_read_timeout(Duration::from_secs(15))
                    .serve_connection(TokioIo::new(gniazdo), serwis);
                let c = zamykanie.watch(c);
                tokio::spawn(async move { let _ = c.await; });
            }
            _ = &mut stop => break,
        }
    }
    log("Zamykanie serwera");
    drop(nasluch);
    let _ = tokio::time::timeout(Duration::from_secs(5), zamykanie.shutdown()).await;
    Ok(())
}
