# Graph Report - KaucjuszAPP  (2026-11-26)

## Corpus Check
- 203 files · ~221,196 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 84 file(s) not represented in the graph (top: .xml 24, .typ 20, .ttf 12)

## Summary
- 2636 nodes · 6862 edges · 142 communities (90 shown, 52 thin omitted)
- Extraction: 98% EXTRACTED · 2% INFERRED · 0% AMBIGUOUS · INFERRED: 169 edges (avg confidence: 0.86)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `d1921665`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- KaucApi
- LoginScreen.kt
- server/admin.js
- utworzAdmin
- animacja/KaucJuzLoader.kt
- smoke-admin.js
- demo.js
- transakcja
- GroupScreen.kt
- server.js
- VoucherScreen.kt
- mutablestateflow
- GradientButton
- Gender
- ScanScreen.kt
- ApiErrorType
- CommunityViewModel
- launch
- VoucherDao
- ApiResult
- VoucherViewModel.kt
- FriendsViewModel.kt
- MainActivity.kt
- admin_wydania.js
- admin-proby.js
- u.js
- with
- AuthRepository
- TrainingPhotoQueue
- KJ
- VoucherFormViewModel.kt
- SessionStore
- VoucherRepository
- SettingsScreen.kt
- WalletViewModel.kt
- TrainingPhotoWorker.kt
- UpdatePreferences
- ArchiveAndUpdateTest
- VoucherStatus
- NetworkDao
- GroupRepository
- 4. Zmiana AI: własna sieć zamiast LLM
- UpdateRepository.kt
- VoucherRepository.kt
- VoucherFormScreen.kt
- ProfileViewModel.kt
- ShareDao
- ShareScreen.kt
- 3. Milestone'y
- AppNavHost.kt
- SettingsViewModel.kt
- VersionViewModel.kt
- admin-regulamin.js
- ShareRepository
- KaucDatabase
- AppNavHost
- ShareViewModel.kt
- SharedVouchersViewModel.kt
- main.js
- FriendRepository.kt
- Inject
- WalletScreen.kt
- AppHaptics
- AddSharedViewModel.kt
- stripSymbologyPrefix
- environment
- environment
- JsBarcode.all.min.js
- bladApi
- SyncScheduler
- BottomTab
- publiczne.js
- FriendsTest
- ApkInstaller.kt
- KaucBottomBar.kt
- md.test.js
- ArchiveViewModel.kt
- StatsViewModel.kt
- admin/admin.js
- SyncPreferences
- AppModule.kt
- admin-pulpit.js
- json
- admin-wersje.js
- admin-uzytkownicy.js
- KaucJuż – kontrakt API (v1)
- SettingsScreen
- admin-testerzy.js
- _this
- Color.kt
- 1. Tokeny
- Stan pliku Figma „KaucJuz UI” – etap 1 (fundamenty i komponenty apki)
- ProfileScreen
- SharedScreen
- KaucToastHost
- render
- .mcp.json
- prezentacja2/ekrany/codes.js
- prezentacja_wstepna/ekrany/codes.js
- ColorUtils.kt
- render.sh
- lokalnie.sh script
- render_ekrany.sh
- 3. Ekrany (screens/)
- TrainingPhotoPreferences
- smoke-0.3.js
- smoke-0.4.js
- NetworkRepository
- 2. Komponenty (components/)
- utworzGrupy
- Theme.kt
- KaucJuż – strona WWW i mały serwer
- Test
- 1. Tokeny (theme/)
- utworzZip
- VoucherEntity
- formatGrosze
- KaucJuż – kontrakt API, zmiany w wersji 0.3
- navTween
- GroupScreen
- Wspólny brief dla agentów rysujących w Figmie

## God Nodes (most connected - your core abstractions)
1. `bladApi()` - 84 edges
2. `json()` - 77 edges
3. `ApiResult` - 63 edges
4. `KaucApi` - 53 edges
5. `VoucherRepository` - 47 edges
6. `utworzAdmin()` - 45 edges
7. `safeApiCall()` - 43 edges
8. `AppNavHost()` - 39 edges
9. `KaucTopBar()` - 37 edges
10. `SessionStore` - 35 edges

## Surprising Connections (you probably didn't know these)
- `1.2 Cienie (`kaucShadow`, theme/Theme.kt)` --references--> `kaucShadow()`  [INFERRED]
  docs/figma/spec-apka.md → android/app/src/main/java/pl/kaucjuz/app/ui/theme/Theme.kt
- `M2 – Architektura` --references--> `User`  [INFERRED]
  plan_projektu.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/User.kt
- `3.5 Model danych (encje z `plan_projektu.md`)` --references--> `User`  [INFERRED]
  Prezentacje/prezentacja2/wyjasnienie_M2_M3.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/User.kt
- `M2 – Architektura` --references--> `Voucher`  [INFERRED]
  plan_projektu.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/Voucher.kt
- `3.5 Model danych (encje z `plan_projektu.md`)` --references--> `Voucher`  [INFERRED]
  Prezentacje/prezentacja2/wyjasnienie_M2_M3.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/Voucher.kt

## Import Cycles
- None detected.

## Communities (142 total, 52 thin omitted)

### Community 0 - "KaucApi"
Cohesion: 0.05
Nodes (51): toDto(), AuthResponseDto, BasicResponseDto, DeleteAccountRequest, LoginRequest, MeResponseDto, ProfileDto, RegisterRequest (+43 more)

### Community 1 - "LoginScreen.kt"
Cohesion: 0.08
Nodes (6): KaucTextField(), valueStyle(), PlaceholderScreen(), rememberAppHaptics(), LoginScreen(), RegisterScreen()

### Community 2 - "server/admin.js"
Cohesion: 0.08
Nodes (43): crypto, fs, fsp, path, czyLiczba01(), fs, fsp, parsujJson() (+35 more)

### Community 3 - "utworzAdmin"
Cohesion: 0.10
Nodes (39): budujCiastko(), czySecure(), pobierzCiastko(), uciekajCsv(), utworzAdmin(), bladPolSieci(), blokadaUzytkownika(), celDzialania() (+31 more)

### Community 4 - "animacja/KaucJuzLoader.kt"
Cohesion: 0.06
Nodes (10): DissolvingContent(), GeometriaLogo, KaucJuzLoader(), rysujStrzalke(), zawin(), GeometriaLogo, KaucJuzLoader(), rysujStrzalke() (+2 more)

### Community 5 - "smoke-admin.js"
Cohesion: 0.16
Nodes (20): assert, crypto, czekajNaSerwer(), dane64(), DATA_DIR, { DatabaseSync }, fs, krok() (+12 more)

### Community 6 - "demo.js"
Cohesion: 0.10
Nodes (43): anulujPowrot(), anulujSkan(), anulujSuwak(), arkuszBonu(), cofnijSuwak(), cyfry(), dopasuj(), idz() (+35 more)

### Community 7 - "transakcja"
Cohesion: 0.10
Nodes (32): DOZWOLONE_TYPY_KODU, utworzBony(), obsluz(), pobierzBony(), synchronizujBony(), walidujBon(), nazwaSkrocona(), utworzCzlonkostwo() (+24 more)

### Community 9 - "server.js"
Cohesion: 0.08
Nodes (42): publikujRegulamin(), ADRES_PUBLICZNY, APK_DIR, apkInfo(), crypto, czyAdminWlaczony(), daneZNaglowka(), DATA_DIR (+34 more)

### Community 10 - "VoucherScreen.kt"
Cohesion: 0.11
Nodes (5): findActivity(), formatEpochMillis(), InfoRow(), SheetActionRow(), VoucherScreen()

### Community 11 - "mutablestateflow"
Cohesion: 0.08
Nodes (23): Report, ReportRepository, ReportStatus, ACCEPTED, DONE, REJECTED, SENT, ReportType (+15 more)

### Community 12 - "GradientButton"
Cohesion: 0.17
Nodes (7): ButtonVariant, Ghost, Primary, Soft, GradientButton(), ErrorText(), VersionScreen()

### Community 13 - "Gender"
Cohesion: 0.11
Nodes (12): Gender, FEMALE, MALE, OTHER, UNDISCLOSED, AuthUiState, BirthDateField(), SelectableDates (+4 more)

### Community 14 - "ScanScreen.kt"
Cohesion: 0.04
Nodes (5): findActivity(), mapBarcodeFormat(), scanBarcodes(), ScanScreen(), VoucherSlider()

### Community 15 - "ApiErrorType"
Cohesion: 0.11
Nodes (18): ApiErrorType, ACCOUNT_BLOCKED, ALREADY_ADDED, ALREADY_IN_GROUP, BAD_CREDENTIALS, EMAIL_TAKEN, GROUP_FULL, INVALID_DATA (+10 more)

### Community 16 - "CommunityViewModel"
Cohesion: 0.10
Nodes (12): Share, CommunityEvent, Message, Text, CommunityUiState, CommunityViewModel, Local, InvitePreviewState (+4 more)

### Community 17 - "launch"
Cohesion: 0.13
Nodes (4): AuthEvent, Error, Success, AuthViewModel

### Community 19 - "ApiResult"
Cohesion: 0.14
Nodes (6): ApiResult, NetworkError, Success, safeApiCall(), ErrorDto, normalizeFriendCode()

### Community 21 - "FriendsViewModel.kt"
Cohesion: 0.12
Nodes (10): FriendPreviewState, Failed, Idle, Loading, Ready, FriendsEvent, Message, Text (+2 more)

### Community 23 - "admin_wydania.js"
Cohesion: 0.20
Nodes (13): crypto, fs, fsp, path, TYPY_APK, utworzWydania(), lista(), odrzuc() (+5 more)

### Community 24 - "admin-proby.js"
Cohesion: 0.18
Nodes (27): idz(), kwotaTekst(), montuj(), nazwaSieci(), odswiezPrzyciski(), odswiezRamki(), odswiezStatus(), otworz() (+19 more)

### Community 25 - "u.js"
Cohesion: 0.18
Nodes (28): formatujKwote(), formatujTermin(), formatujWaznoscLinku(), inicjalizujFullscreen(), czyFullscreen(), zmienStanPrzyciskFullscreen(), mapujFormatJsBarcode(), obliczStatus() (+20 more)

### Community 27 - "with"
Cohesion: 0.07
Nodes (27): jobs, obraz, name, runs-on, steps, on, push, workflow_dispatch (+19 more)

### Community 28 - "AuthRepository"
Cohesion: 0.16
Nodes (5): toDomain(), AuthRepository, SyncLock, User, UserProfile

### Community 31 - "VoucherFormViewModel.kt"
Cohesion: 0.13
Nodes (6): CodeKind, BARCODE, QR, calculateExpiryFromDays(), VoucherFormUiState, VoucherFormViewModel

### Community 32 - "SessionStore"
Cohesion: 0.06
Nodes (13): AuthInterceptor, Session, SessionStore, NetworkModule, MainViewModel, UpdateBanner, isAcceptedHost(), parseDeepLink() (+5 more)

### Community 35 - "WalletViewModel.kt"
Cohesion: 0.17
Nodes (5): VoucherItemUi, WalletSums, WalletUiState, WalletViewModel, SelectionState

### Community 38 - "ArchiveAndUpdateTest"
Cohesion: 0.18
Nodes (3): isArchived(), VoucherArchive, ArchiveAndUpdateTest

### Community 39 - "VoucherStatus"
Cohesion: 0.17
Nodes (8): VoucherStatus, ACTIVE, EXPIRED, EXPIRING, USED, calculateVoucherStatus(), daysUntil(), VoucherStatusTest

### Community 40 - "NetworkDao"
Cohesion: 0.17
Nodes (4): NetworkDao, NetworkEntity, toDomain(), toEntity()

### Community 41 - "GroupRepository"
Cohesion: 0.18
Nodes (6): toDomain(), GroupRepository, Group, GroupInvite, GroupInvitePreview, GroupMember

### Community 42 - "4. Zmiana AI: własna sieć zamiast LLM"
Cohesion: 0.04
Nodes (46): 1. W skrócie, 2. Gdzie jesteśmy, 3.1 Wynik wymagany, 3.2 Zasada: najpierw klient, 3.3 Warstwy (MVVM), 3.4 Moduły, 3.5 Model danych (encje z `plan_projektu.md`), 3.6 Diagramy UML do przygotowania (3–4) (+38 more)

### Community 43 - "UpdateRepository.kt"
Cohesion: 0.14
Nodes (11): AppRelease, DownloadResult, Done, Failed, HashMismatch, toRelease(), UpdateCheck, Available (+3 more)

### Community 44 - "VoucherRepository.kt"
Cohesion: 0.13
Nodes (8): isOwnedBy(), toDomain(), toEntity(), toForeignSyncDto(), toSyncDto(), shouldResetForGroupChange(), Voucher, minuteTicker()

### Community 45 - "VoucherFormScreen.kt"
Cohesion: 0.08
Nodes (8): CircleIconButton(), FamilyChip(), ToggleSegment(), TwoOptionToggle(), KaucDatePickerDialog(), VoucherFormScreen(), kaucShadow(), KaucTheme

### Community 46 - "ProfileViewModel.kt"
Cohesion: 0.13
Nodes (8): ProfileEvent, FormInvalid, NetworkError, Saved, ServerError, TooYoung, ProfileUiState, ProfileViewModel

### Community 47 - "ShareDao"
Cohesion: 0.19
Nodes (3): ShareDao, ShareEntity, toEntity()

### Community 48 - "ShareScreen.kt"
Cohesion: 0.08
Nodes (25): KaucCard(), NetworkAvatar(), AddSharedScreen(), SharedVoucherCard(), ArchiveScreen(), DetailRow(), formatUsedAt(), FriendsRow() (+17 more)

### Community 49 - "3. Milestone'y"
Cohesion: 0.06
Nodes (29): Funkcje aplikacji, Grupa docelowa, KaucJuż, Logo i wygląd, Problem, Zasada „najpierw klient”, 1. Role w zespole, 2. Wymagania techniczne z założeń projektu – jak je spełniamy (+21 more)

### Community 52 - "VersionViewModel.kt"
Cohesion: 0.16
Nodes (12): CheckStatus, CHECKING, FAILED, IDLE, UP_TO_DATE, DownloadError, FAILED, HASH (+4 more)

### Community 53 - "admin-regulamin.js"
Cohesion: 0.20
Nodes (14): bajty(), montuj(), odswiezPodglad(), podgladStarej(), pokaz(), publikuj(), renderHistorii(), zaladuj() (+6 more)

### Community 54 - "ShareRepository"
Cohesion: 0.29
Nodes (3): recipientsOf(), ShareRepository, ShareRecipient

### Community 57 - "ShareViewModel.kt"
Cohesion: 0.18
Nodes (8): ShareAction, FRIEND, LINK, shareActionFor(), ShareUiState, ShareViewModel, Local, toggleFriendSelection()

### Community 58 - "SharedVouchersViewModel.kt"
Cohesion: 0.18
Nodes (8): SharedVoucherRow, SharedVouchersEvent, Message, Text, SharedVouchersUiState, SharedVouchersViewModel, Local, ShareItemUi

### Community 59 - "main.js"
Cohesion: 0.13
Nodes (9): dodajPliki(), komunikat(), listaMin, msgZdjecia, odswiezPrzycisk(), pasek, przyciskZdjecia, rysujMiniatury() (+1 more)

### Community 60 - "FriendRepository.kt"
Cohesion: 0.29
Nodes (9): sortFriends(), toDomain(), toFriendInvite(), FriendRepository, Friend, FriendInvite, ReceivedShare, ReceivedVoucher (+1 more)

### Community 62 - "WalletScreen.kt"
Cohesion: 0.15
Nodes (6): StatusBadge(), FilterPill(), StatCard(), VoucherRow(), WalletHero(), WalletScreen()

### Community 64 - "AddSharedViewModel.kt"
Cohesion: 0.13
Nodes (11): toDomain(), SharedLinkVoucher, SharePreview, AddSharedError, ALREADY_ADDED, INACTIVE, NOT_FOUND, OFFLINE (+3 more)

### Community 65 - "stripSymbologyPrefix"
Cohesion: 0.12
Nodes (8): stripSymbologyPrefix(), BarcodeGenerator, BarcodeResult, Empty, Error, Loading, Success, CodeTextTest

### Community 66 - "environment"
Cohesion: 0.12
Nodes (15): ADRES_PUBLICZNY, ANDROID_CERT_SHA256, KLUCZ_DANYCH, MAX_GB, MAX_ZDJEC_DZIENNIE, OWNER_EMAIL, environment, image (+7 more)

### Community 67 - "environment"
Cohesion: 0.12
Nodes (15): ADRES_PUBLICZNY, ANDROID_CERT_SHA256, KLUCZ_DANYCH, MAX_GB, MAX_ZDJEC_DZIENNIE, OWNER_EMAIL, build, environment (+7 more)

### Community 68 - "JsBarcode.all.min.js"
Cohesion: 0.28
Nodes (14): a(), b(), c(), e(), f(), i(), n(), o() (+6 more)

### Community 69 - "bladApi"
Cohesion: 0.20
Nodes (24): pobierzZdjecie(), sciezkaZdjecia(), usunZdjecie(), utworzKonta(), daneLogowania(), daneProfilu(), ja(), logowanie() (+16 more)

### Community 71 - "BottomTab"
Cohesion: 0.18
Nodes (10): BottomTab, SETTINGS, SHARED, STATS, WALLET, KaucBottomBar(), NavItem(), route() (+2 more)

### Community 72 - "publiczne.js"
Cohesion: 0.10
Nodes (20): crypto, fs, hashujHaslo(), losowyToken(), path, scryptAsync(), skrot(), sprawdzHaslo() (+12 more)

### Community 74 - "ApkInstaller.kt"
Cohesion: 0.18
Nodes (5): ApkInstaller, InstallStart, FAILED, NEEDS_PERMISSION, STARTED

### Community 75 - "KaucBottomBar.kt"
Cohesion: 0.09
Nodes (4): bottomBarContentPadding(), StatBar(), StatsScreen(), KaucShapes

### Community 76 - "md.test.js"
Cohesion: 0.15
Nodes (6): assert, ctx, fs, kod, path, vm

### Community 77 - "ArchiveViewModel.kt"
Cohesion: 0.29
Nodes (3): ArchiveItemUi, ArchiveUiState, ArchiveViewModel

### Community 78 - "StatsViewModel.kt"
Cohesion: 0.57
Nodes (3): NetworkStatItem, StatsUiState, StatsViewModel

### Community 79 - "admin/admin.js"
Cohesion: 0.32
Nodes (9): init(), nawiguj(), pokazLogowanie(), pokazPanel(), sprawdzSesje(), ustawJa(), wyloguj(), zaloguj() (+1 more)

### Community 82 - "admin-pulpit.js"
Cohesion: 0.33
Nodes (9): kafel(), montuj(), obliczSkaleY(), pokaz(), renderujKafle(), renderujSieci(), renderujWykres(), svgEl() (+1 more)

### Community 83 - "json"
Cohesion: 0.20
Nodes (27): dolaczDoGrupy(), podgladZaproszenia(), utworzUdostepnienia(), dodajKopie(), obsluz(), opisOsoby(), pobierzOdebrane(), pobierzPubU() (+19 more)

### Community 84 - "admin-wersje.js"
Cohesion: 0.40
Nodes (9): komunikat(), montuj(), pokaz(), renderuj(), skrotSha(), ustawPostep(), wiersz(), wyslij() (+1 more)

### Community 85 - "admin-uzytkownicy.js"
Cohesion: 0.36
Nodes (6): blokada(), montuj(), renderuj(), usun(), wyloguj(), zmienRange()

### Community 86 - "KaucJuż – kontrakt API (v1)"
Cohesion: 0.08
Nodes (25): Bony (synchronizacja), `DELETE /ja` (wymaga tokenu), `DELETE /udostepnienia/:id` (wymaga tokenu), `GET /bony?od=<wersja>` (wymaga tokenu), `GET /ja` (wymaga tokenu), `GET /pub/u/:token` (publiczne, limit 120 żądań na minutę z IP), `GET /sieci` (publiczne), `GET /udostepnienia` (wymaga tokenu) (+17 more)

### Community 87 - "SettingsScreen"
Cohesion: 0.43
Nodes (4): SettingsRow(), SettingsScreen(), SettingsSwitchRow(), TrainingConsentDialog()

### Community 88 - "admin-testerzy.js"
Cohesion: 0.39
Nodes (6): montuj(), pokaz(), przefiltrowane(), renderuj(), usun(), zaladuj()

### Community 90 - "Color.kt"
Cohesion: 0.39
Nodes (5): KaucColors, NetworkColors, parseNetworkColor(), 1.1 Kolory – `KaucColors` (theme/Color.kt), 5. Podsumowanie

### Community 91 - "1. Tokeny"
Cohesion: 0.08
Nodes (24): 1.1 Kolory (HEX), 1.2 Typografia, 1.3 Zaokrąglenia, 1.4 Cienie, 1.5 Odstępy, 1.6 Breakpointy, 1.7 Ikony, 1.8 Logo i obrazy (+16 more)

### Community 92 - "Stan pliku Figma „KaucJuz UI” – etap 1 (fundamenty i komponenty apki)"
Cohesion: 0.08
Nodes (23): 0.4.0 – udostępnianie kilku bonów naraz, Etap 0.4.0 – nowości (strona „Apka – ekrany”, 2:3), Etap 2a – Ekrany 1–6 apki (strona „Apka – ekrany”, 2:3), Etap 2b – Ekrany 7–12 apki (strona „Apka – ekrany”, 2:3), Etap 2c – Ekrany 13–18 apki (strona „Apka – ekrany”, 2:3), Etap 3a – Strona www, część 1 (strony „Strona – komponenty” 2:4 i „Strona – widoki” 2:5), Etap 3b – Strona www, część 2 (strona „Strona – widoki”, 2:5), Etap 3c – Panel admina (strona „Panel admina”, 2:6) (+15 more)

### Community 93 - "ProfileScreen"
Cohesion: 0.33
Nodes (4): ProfileMode, COMPLETE, EDIT, ProfileScreen()

### Community 97 - "render"
Cohesion: 0.70
Nodes (4): inline(), render(), ucieknij(), wyroznienia()

### Community 100 - ".mcp.json"
Cohesion: 0.50
Nodes (3): npx, figma, TalkToFigma

### Community 101 - "prezentacja2/ekrany/codes.js"
Cohesion: 0.83
Nodes (3): drawBarcode(), drawQR(), rng()

### Community 102 - "prezentacja_wstepna/ekrany/codes.js"
Cohesion: 0.83
Nodes (3): drawBarcode(), drawQR(), rng()

### Community 122 - "3. Ekrany (screens/)"
Cohesion: 0.10
Nodes (20): 3.10 Grupa rodzinna (screens/shared/GroupScreen.kt), 3.11 Znajomi (screens/shared/FriendsScreen.kt), 3.12 Udostępnione bony – lista linków (screens/shared/SharedVouchersScreen.kt), 3.13 Dodanie bonu od znajomego z linku (screens/addshared/AddSharedScreen.kt), 3.14 Archiwum (screens/archive/ArchiveScreen.kt), 3.15 Statystyki (screens/stats/StatsScreen.kt), 3.16 Profil – uzupełnienie i edycja (screens/profile/ProfileScreen.kt, ProfileFields.kt), 3.17 Ustawienia (screens/settings/SettingsScreen.kt) (+12 more)

### Community 124 - "smoke-0.3.js"
Cohesion: 0.16
Nodes (15): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+7 more)

### Community 125 - "smoke-0.4.js"
Cohesion: 0.16
Nodes (14): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+6 more)

### Community 126 - "NetworkRepository"
Cohesion: 0.21
Nodes (3): NetworkRepository, Network, VoucherDetailsUiState

### Community 127 - "2. Komponenty (components/)"
Cohesion: 0.13
Nodes (15): 2.10 StartupGate (StartupGate.kt) – ekran startowy, 2.11 KaucToastHost (KaucToastHost.kt) – komunikat (toast/snackbar), 2.12 StatBar (w screens/stats/StatsScreen.kt) – pasek kwoty (używany tylko na Statystykach), 2.13 Pozostałe elementy wspólne, 2.14 PlaceholderScreen (components/PlaceholderScreen.kt), 2.1 CircleIconButton (CircleIconButton.kt), 2.2 GradientButton (GradientButton.kt) – trzy warianty + stan wyłączony/ładowania, 2.3 KaucCard (KaucCard.kt) (+7 more)

### Community 128 - "utworzGrupy"
Cohesion: 0.28
Nodes (15): utworzGrupy(), kontekst(), nazwaZBody(), noweZaproszenie(), nowyKod(), obsluz(), opisGrupy(), opisZaproszenia() (+7 more)

### Community 130 - "KaucJuż – strona WWW i mały serwer"
Cohesion: 0.15
Nodes (12): Budowanie lokalne, Cloudflare Tunnel (cloudflared), Dane, Jak powstaje obraz, Jednorazowa konfiguracja GHCR, KaucJuż – strona WWW i mały serwer, Migracja ze starego wolumenu, Podgląd lokalny bez Dockera (+4 more)

### Community 132 - "1. Tokeny (theme/)"
Cohesion: 0.17
Nodes (11): 1.2 Cienie (`kaucShadow`, theme/Theme.kt), 1.3 Typografia (theme/Type.kt) – rodzina **Lato**, 1.4 Zaokrąglenia (theme/Shape.kt), 1.5 Odstępy i wymiary typowe, 1. Tokeny (theme/), 4.1 Dolny pasek – zakładki (BottomTab), 4.2 Przejścia ekranów, 4.3 Mapa przepływów (+3 more)

### Community 133 - "utworzZip"
Cohesion: 0.26
Nodes (9): czasDos(), fs, utworzZip(), dodajBufor(), dodajPlik(), naglowekLokalny(), zakoncz(), zapisz() (+1 more)

### Community 135 - "formatGrosze"
Cohesion: 0.31
Nodes (3): formatGrosze(), parseKwotaDoGroszy(), MoneyTest

### Community 136 - "KaucJuż – kontrakt API, zmiany w wersji 0.3"
Cohesion: 0.20
Nodes (9): KaucJuż – kontrakt API, zmiany w wersji 0.3, Panel admina (0.3), Rangi, Regulamin, Wersje aplikacji (aktualizacje), Wysyłanie bonu znajomemu, Zdjęcia do nauki z danymi (opt-in „Pomagam uczyć KaucJuż”), Zgłoszenia od użytkowników (+1 more)

### Community 137 - "navTween"
Cohesion: 0.43
Nodes (6): navEnter(), navExit(), navPopEnter(), navPopExit(), navTween(), tabDirection()

### Community 138 - "GroupScreen"
Cohesion: 0.48
Nodes (5): GroupCard(), GroupScreen(), memberName(), MemberRow(), SectionTitle()

### Community 139 - "Wspólny brief dla agentów rysujących w Figmie"
Cohesion: 0.40
Nodes (4): Raport końcowy (krótki), Wspólny brief dla agentów rysujących w Figmie, Zasady techniczne (obowiązkowe), Źródła prawdy (czytaj, nie zmieniaj)

## Knowledge Gaps
- **78 isolated node(s):** `npx`, `TOO_YOUNG`, `ALREADY_IN_GROUP`, `GROUP_FULL`, `LINK_INACTIVE` (+73 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 742 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **52 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `KaucApi` connect `KaucApi` to `SessionStore`, `VoucherRepository`, `GroupRepository`, `mutablestateflow`, `VoucherRepository.kt`, `UpdateRepository.kt`, `FriendRepository.kt`, `ShareRepository`, `AuthRepository`, `NetworkRepository`?**
  _High betweenness centrality (0.062) - this node is a cross-community bridge._
- **What connects `npx`, `TOO_YOUNG`, `ALREADY_IN_GROUP` to the rest of the system?**
  _78 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `KaucApi` be split into smaller, more focused modules?**
  _Cohesion score 0.05078469405748545 - nodes in this community are weakly interconnected._
- **Why does `Voucher` connect `VoucherRepository.kt` to `WalletViewModel.kt`, `ArchiveAndUpdateTest`, `VoucherStatus`, `4. Zmiana AI: własna sieć zamiast LLM`, `ArchiveViewModel.kt`, `3. Milestone'y`, `VoucherViewModel.kt`, `ShareViewModel.kt`, `ArchiveAndUpdateTest.kt`, `NetworkRepository`, `VoucherFormViewModel.kt`?**
  _High betweenness centrality (0.036) - this node is a cross-community bridge._
- **Should `LoginScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.0797872340425532 - nodes in this community are weakly interconnected._
- **Why does `VoucherRepository` connect `VoucherRepository` to `KaucApi`, `VoucherDao`, `VoucherViewModel.kt`, `FriendsViewModel.kt`, `AuthRepository`, `VoucherFormViewModel.kt`, `SessionStore`, `WalletViewModel.kt`, `TrainingPhotoWorker.kt`, `GroupRepository`, `VoucherRepository.kt`, `KaucDatabase`, `ShareViewModel.kt`, `SharedVouchersViewModel.kt`, `AddSharedViewModel.kt`, `SyncScheduler`, `ArchiveViewModel.kt`, `StatsViewModel.kt`, `SyncPreferences`?**
  _High betweenness centrality (0.036) - this node is a cross-community bridge._
- **Should `server/admin.js` be split into smaller, more focused modules?**
  _Cohesion score 0.07755102040816327 - nodes in this community are weakly interconnected._