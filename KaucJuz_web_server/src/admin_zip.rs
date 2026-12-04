//! Minimalny strumieniowy writer ZIP (metoda STORE).
//! Pliki są wysyłane kawałkami przez AsyncWrite, więc nie trzymamy ich w pamięci.

use chrono::{Datelike, Local, Timelike};
use std::io;
use std::path::Path;
use tokio::io::{AsyncReadExt, AsyncWrite, AsyncWriteExt};

const ROZMIAR_KAWALKA: usize = 64 * 1024;

struct Wpis {
    nazwa: String,
    flagi: u16,
    crc: u32,
    rozmiar: u32,
    offset: u32,
}

fn czas_dos() -> (u16, u16) {
    let dt = Local::now();
    let czas = ((dt.hour() as u16) << 11) | ((dt.minute() as u16) << 5) | ((dt.second() as u16) >> 1);
    let rok = dt.year().max(1980) as u16;
    let data = ((rok - 1980) << 9) | ((dt.month() as u16) << 5) | (dt.day() as u16);
    (czas, data)
}

fn naglowek_lokalny(nazwa: &str, flagi: u16, crc: u32, rozmiar: u32, czas: u16, data: u16) -> io::Result<Vec<u8>> {
    let n = nazwa.as_bytes();
    let len = u16::try_from(n.len()).map_err(|_| io::Error::other("Za długa nazwa wpisu ZIP."))?;
    let mut b = Vec::with_capacity(30 + n.len());
    b.extend_from_slice(&0x0403_4b50u32.to_le_bytes());
    b.extend_from_slice(&20u16.to_le_bytes()); // wersja potrzebna
    b.extend_from_slice(&flagi.to_le_bytes());
    b.extend_from_slice(&0u16.to_le_bytes()); // STORE
    b.extend_from_slice(&czas.to_le_bytes());
    b.extend_from_slice(&data.to_le_bytes());
    b.extend_from_slice(&crc.to_le_bytes());
    b.extend_from_slice(&rozmiar.to_le_bytes());
    b.extend_from_slice(&rozmiar.to_le_bytes());
    b.extend_from_slice(&len.to_le_bytes());
    b.extend_from_slice(&0u16.to_le_bytes());
    b.extend_from_slice(n);
    Ok(b)
}

pub struct Zip<W> {
    out: W,
    wpisy: Vec<Wpis>,
    przesuniecie: u64,
    czas: u16,
    data: u16,
}

impl<W: AsyncWrite + Unpin> Zip<W> {
    pub fn nowy(out: W) -> Self {
        let (czas, data) = czas_dos();
        Self { out, wpisy: Vec::new(), przesuniecie: 0, czas, data }
    }

    async fn zapisz(&mut self, bufor: &[u8]) -> io::Result<()> {
        self.out.write_all(bufor).await?;
        self.przesuniecie += bufor.len() as u64;
        Ok(())
    }

    pub async fn dodaj_bufor(&mut self, nazwa: &str, bufor: &[u8]) -> io::Result<()> {
        let crc = crc32fast::hash(bufor);
        let rozmiar = u32::try_from(bufor.len()).map_err(|_| io::Error::other("Za duży wpis ZIP."))?;
        let offset = u32::try_from(self.przesuniecie).map_err(|_| io::Error::other("Za duży ZIP."))?;
        let naglowek = naglowek_lokalny(nazwa, 0x0800, crc, rozmiar, self.czas, self.data)?;
        self.zapisz(&naglowek).await?;
        if !bufor.is_empty() {
            self.zapisz(bufor).await?;
        }
        self.wpisy.push(Wpis { nazwa: nazwa.to_string(), flagi: 0x0800, crc, rozmiar, offset });
        Ok(())
    }

    /// Plik ze znanym rozmiarem; CRC liczone w locie, wpisane w „data descriptor”.
    pub async fn dodaj_plik(&mut self, nazwa: &str, sciezka: &Path, rozmiar: u64) -> io::Result<()> {
        let rozmiar_u32 = u32::try_from(rozmiar).map_err(|_| io::Error::other("Za duży plik w ZIP."))?;
        let offset = u32::try_from(self.przesuniecie).map_err(|_| io::Error::other("Za duży ZIP."))?;
        let flagi = 0x0808u16;
        let naglowek = naglowek_lokalny(nazwa, flagi, 0, 0, self.czas, self.data)?;
        self.zapisz(&naglowek).await?;

        let mut plik = tokio::fs::File::open(sciezka).await?;
        let mut hasher = crc32fast::Hasher::new();
        let mut wyslano: u64 = 0;
        let mut buf = vec![0u8; ROZMIAR_KAWALKA];
        loop {
            let n = plik.read(&mut buf).await?;
            if n == 0 {
                break;
            }
            hasher.update(&buf[..n]);
            wyslano += n as u64;
            self.zapisz(&buf[..n]).await?;
        }
        if wyslano != rozmiar {
            return Err(io::Error::other("Rozmiar pliku zmienił się w trakcie eksportu."));
        }

        let crc = hasher.finalize();
        let mut d = Vec::with_capacity(16);
        d.extend_from_slice(&0x0807_4b50u32.to_le_bytes());
        d.extend_from_slice(&crc.to_le_bytes());
        d.extend_from_slice(&rozmiar_u32.to_le_bytes());
        d.extend_from_slice(&rozmiar_u32.to_le_bytes());
        self.zapisz(&d).await?;

        self.wpisy.push(Wpis { nazwa: nazwa.to_string(), flagi, crc, rozmiar: rozmiar_u32, offset });
        Ok(())
    }

    pub async fn zakoncz(mut self) -> io::Result<()> {
        let poczatek_katalogu = self.przesuniecie;
        let wpisy = std::mem::take(&mut self.wpisy);
        for w in &wpisy {
            let n = w.nazwa.as_bytes();
            let len = u16::try_from(n.len()).map_err(|_| io::Error::other("Za długa nazwa wpisu ZIP."))?;
            let mut b = Vec::with_capacity(46 + n.len());
            b.extend_from_slice(&0x0201_4b50u32.to_le_bytes());
            b.extend_from_slice(&20u16.to_le_bytes()); // wersja, która utworzyła
            b.extend_from_slice(&20u16.to_le_bytes()); // wersja potrzebna
            b.extend_from_slice(&w.flagi.to_le_bytes());
            b.extend_from_slice(&0u16.to_le_bytes()); // STORE
            b.extend_from_slice(&self.czas.to_le_bytes());
            b.extend_from_slice(&self.data.to_le_bytes());
            b.extend_from_slice(&w.crc.to_le_bytes());
            b.extend_from_slice(&w.rozmiar.to_le_bytes());
            b.extend_from_slice(&w.rozmiar.to_le_bytes());
            b.extend_from_slice(&len.to_le_bytes());
            b.extend_from_slice(&[0u8; 12]);
            b.extend_from_slice(&w.offset.to_le_bytes());
            b.extend_from_slice(n);
            self.zapisz(&b).await?;
        }
        let rozmiar_katalogu = u32::try_from(self.przesuniecie - poczatek_katalogu)
            .map_err(|_| io::Error::other("Za duży katalog ZIP."))?;
        let poczatek_u32 = u32::try_from(poczatek_katalogu).map_err(|_| io::Error::other("Za duży ZIP."))?;
        let liczba_wpisow = u16::try_from(wpisy.len()).map_err(|_| io::Error::other("Za dużo wpisów ZIP."))?;

        let mut e = Vec::with_capacity(22);
        e.extend_from_slice(&0x0605_4b50u32.to_le_bytes());
        e.extend_from_slice(&[0u8; 4]);
        e.extend_from_slice(&liczba_wpisow.to_le_bytes());
        e.extend_from_slice(&liczba_wpisow.to_le_bytes());
        e.extend_from_slice(&rozmiar_katalogu.to_le_bytes());
        e.extend_from_slice(&poczatek_u32.to_le_bytes());
        e.extend_from_slice(&[0u8; 2]);
        self.zapisz(&e).await?;
        self.out.shutdown().await
    }
}
