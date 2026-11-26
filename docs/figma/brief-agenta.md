# Wspólny brief dla agentów rysujących w Figmie

Plik Figma: **KaucJuz UI** (konto edu, plan Education, miejsce Full), fileKey `F5JvVPNzDoIu1BPAXWUlgR`, sessionId `aa459d49-d113-4151-91a0-c44b1a8af28d` (przekazuj go w każdym wywołaniu narzędzi Figmy, które go przyjmują).
URL: https://www.figma.com/design/F5JvVPNzDoIu1BPAXWUlgR
Limity: 200 wywołań odczytu/dzień, 10/min. Stary plik (Dqrpn6dJgX6S7uvAv87spo) z konta Starter jest nieużywany; nie dotykaj go.
Wersja pliku wcześniej budowana na Starterze miała ograniczenia (3 strony, 1 tryb zmiennej); tu ich NIE MA: używaj trybów Light/Dark w jednej kolekcji Color i pełnej liczby stron.

## Źródła prawdy (czytaj, nie zmieniaj)
- `docs/figma/spec-apka.md` – apka Android (tokeny, komponenty, 18 ekranów, ramka 360x800)
- `docs/figma/spec-strona.md` – strona www i panele (desktop 1440, mobile 390)
- kod: `android/app/src/main/java/pl/kaucjuz/app/ui/**`, `KaucJuz_web_server/public/**` – gdy spec jest niejasny
- ikony SVG: `KaucJuz_web_server/public/img/ikony/*.svg`, logo: `public/img/logo.svg`, `logo_ciemne.svg`, `ikona.svg`

## Zasady techniczne (obowiązkowe)
1. Narzędzia Figmy to `mcp__figma__*` (załaduj schematy przez ToolSearch `select:mcp__figma__use_figma,mcp__figma__get_screenshot,mcp__figma__get_metadata`). Przed pierwszym `use_figma` przeczytaj zasoby MCP (ReadMcpResourceTool, server `figma`): `skill://figma/figma-use/SKILL.md`, `skill://figma/figma-use/references/gotchas.md`, a dla komponentów/zmiennych `skill://figma/figma-generate-library/SKILL.md`. W `skillNames` podawaj `resource:figma-use`.
2. Wywołania `use_figma` **tylko sekwencyjnie**, nigdy równolegle. Żaden inny agent nie pisze do pliku w tym samym czasie.
3. Czcionka: **Lato** (Regular, Bold, Black). Sprawdź `figma.listAvailableFontsAsync()` i dokładne nazwy stylów. Jeśli Lato niedostępne, użyj Inter i zapisz to w raporcie.
4. Zmienne (variables) z zakresami (scopes) i trybami Light/Dark; kolory i odstępy z tokenów, nie na sztywno. Style tekstu wg specyfikacji.
5. Auto-layout dla kontenerów, nazwy warstw po polsku i czytelne (`Ekran/Portfel`, `Komponent/Przycisk`).
6. Strony (pages) pliku: `Tokeny`, `Apka – komponenty`, `Apka – ekrany`, `Strona – komponenty`, `Strona – widoki`, `Panel admina`. Nowe ramki umieszczaj z odstępem 80 px od poprzednich, nie w (0,0).
7. Teksty dokładnie jak w kodzie (po polsku, z polskimi znakami).
8. Każdy ekran/widok: po zbudowaniu zrób zrzut (`get_screenshot` lub `node.screenshot()`) i popraw obcięty tekst, nakładanie, złe odstępy.
9. Nie zostawiaj ramek testowych ani `placeholder = true`.
10. Limity MCP (200/dzień, 10/min): łącz pracę w większe, bezpieczne do powtórzenia skrypty; zrzuty tylko po skończonej sekcji. Przy błędzie limitu przerwij i zgłoś.
11. NIE używaj żadnych narzędzi html.to.design ani importu HTML; wszystko budujesz przez use_figma.

## Raport końcowy (krótki)
Lista stron i ramek z ich node ID, co pominięto lub uproszczono, odchylenia od specyfikacji.
