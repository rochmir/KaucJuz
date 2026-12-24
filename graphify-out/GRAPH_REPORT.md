# Graph Report - KaucJuz  (2026-12-24)

## Corpus Check
- 242 files · ~266,668 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 91 file(s) not represented in the graph (top: .xml 29, .typ 20, .ttf 12)

## Summary
- 3724 nodes · 10217 edges · 204 communities (119 shown, 85 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 483 edges (avg confidence: 0.71)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `a3fd45e2`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AuthRepository
- WalletScreen.kt
- App
- wspolne.rs
- ReportScreen.kt
- smoke-admin.js
- demo.js
- konta.rs
- KaucApi
- bony.rs
- admin_proby.rs
- ReportViewModel.kt
- SessionStore
- ReportRepository.kt
- AddSharedScreen.kt
- ApiErrorType
- VersionViewModel.kt
- AuthViewModel
- VoucherDao
- ApiResult
- trenuj.py
- FriendRepository
- MainActivity.kt
- grupy.rs
- admin-proby.js
- u.js
- Invites05Test.kt
- with
- FriendRepository
- Inject
- KJ
- VoucherFormViewModel.kt
- NetworkModule.kt
- VoucherRepository
- SettingsScreen.kt
- WalletViewModel.kt
- TrainingPhotoWorker.kt
- Friend
- ArchiveAndUpdateTest.kt
- localdate
- NetworkDao
- 4. Zmiana AI: własna sieć zamiast LLM
- ScanScreen.kt
- VoucherDto
- VoucherScreen.kt
- admin_wydania.rs
- ShareDao
- zalaczniki.rs
- 3. Milestone'y
- AppNavHost.kt
- NotificationsViewModel.kt
- UpdateRepository.kt
- admin-regulamin.js
- CommunityViewModel
- KaucDatabase
- Blad
- udostepnienia.rs
- main.js
- OcrLine
- znajomi.rs
- smoke-0.4.5.js
- Haptics.kt
- AddSharedViewModel.kt
- stripSymbologyPrefix
- environment
- environment
- JsBarcode.all.min.js
- ShareRepository
- zaproszenia.rs
- admin_wspolne.rs
- NotificationsScreen.kt
- PendingLink
- PhotoScans.kt
- KaucBottomBar.kt
- md.test.js
- file
- StatsViewModel.kt
- admin.js
- SettingsViewModel.kt
- AppModule.kt
- admin-pulpit.js
- admin_zip.rs
- admin-wersje.js
- admin-uzytkownicy.js
- KaucJuż – kontrakt API (v1)
- FakeKaucApi
- admin-testerzy.js
- _this
- Color.kt
- 1. Tokeny
- Stan pliku Figma „KaucJuz UI” – etap 1 (fundamenty i komponenty apki)
- ProfileFields.kt
- AppNotification
- ReportAttachmentsTest.kt
- admin-zgloszenia.js
- render
- .mcp.json
- prezentacja2/ekrany/codes.js
- prezentacja_wstepna/ekrany/codes.js
- ColorUtils.kt
- render.sh
- ReportRepository
- lokalnie.sh script
- render_ekrany.sh
- GroupResponseDto
- 3. Ekrany (screens/)
- mutablestateflow
- smoke-0.3.js
- smoke-0.4.js
- AuthDtos.kt
- 2. Komponenty (components/)
- StatsScreen.kt
- ProfileViewModel.kt
- KaucJuż – strona WWW i mały serwer
- NotificationsTest.kt
- 1. Tokeny (theme/)
- SharedVouchersViewModel
- TrainingPhotoQueue.kt
- formatGrosze
- KaucJuż – kontrakt API, zmiany w wersji 0.3
- VoucherRecognizer.kt
- smoke-0.5.js
- Wspólny brief dla agentów rysujących w Figmie
- KaucApi.kt
- kaucjuz-web
- FriendDtos.kt
- ReceivedViewModel.kt
- RecognitionFormTest.kt
- VoucherEntity
- GroupMember
- VoucherViewModel.kt
- NotificationStore
- Voucher
- VoucherLayoutTest.kt
- Test
- VoucherFeaturesTest.kt
- Voucher
- NotificationModels.kt
- AuthInterceptor
- API 0.5 (zmiany względem 0.4.5)
- TimeGranularity
- NetworksResponseDto
- localdate
- ErrorDto

## God Nodes (most connected - your core abstractions)
1. `App` - 152 edges
2. `Zadanie` - 112 edges
3. `Wynik` - 92 edges
4. `ApiResult` - 78 edges
5. `KaucApi` - 62 edges
6. `Box` - 62 edges
7. `VoucherRepository` - 50 edges
8. `FakeKaucApi` - 47 edges
9. `safeApiCall()` - 47 edges
10. `Blad` - 47 edges

## Surprising Connections (you probably didn't know these)
- `1.2 Cienie (`kaucShadow`, theme/Theme.kt)` --references--> `kaucShadow()`  [INFERRED]
  docs/figma/spec-apka.md → android/app/src/main/java/pl/kaucjuz/app/ui/theme/Theme.kt
- `M2 – Architektura` --references--> `User`  [INFERRED]
  plan_projektu.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/User.kt
- `3.5 Model danych (encje z `plan_projektu.md`)` --references--> `User`  [INFERRED]
  Prezentacje/prezentacja2/wyjasnienie_M2_M3.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/User.kt
- `Jak to działa` --references--> `VoucherFeaturesTest`  [INFERRED]
  ml/README.md → android/app/src/test/java/pl/kaucjuz/app/VoucherFeaturesTest.kt
- `1.1 Kolory – `KaucColors` (theme/Color.kt)` --references--> `KaucColors`  [INFERRED]
  docs/figma/spec-apka.md → android/app/src/main/java/pl/kaucjuz/app/ui/theme/Color.kt

## Import Cycles
- None detected.

## Communities (204 total, 85 thin omitted)

### Community 0 - "AuthRepository"
Cohesion: 0.10
Nodes (11): toDomain(), AuthRepository, Gender, FEMALE, MALE, OTHER, UNDISCLOSED, User (+3 more)

### Community 2 - "App"
Cohesion: 0.05
Nodes (110): blad_500(), blokada_uzytkownika(), blokuj(), brak_uprawnien(), CACHE_ZDJECIA_MS, cel_dzialania(), CZAS_TRWANIA_SESJI, czy_secure() (+102 more)

### Community 3 - "wspolne.rs"
Cohesion: 0.05
Nodes (44): main(), obsluz(), obsluz_api(), port(), przygotuj(), rozmiar_katalogu(), sprawdz_zdrowie(), blad() (+36 more)

### Community 4 - "ReportScreen.kt"
Cohesion: 0.16
Nodes (8): AttachmentFeedbackBanner(), AttachmentRow(), AttachmentsSection(), ErrorText(), ReportCard(), ReportScreen(), StatusPill(), typeLabel()

### Community 5 - "smoke-admin.js"
Cohesion: 0.15
Nodes (20): assert, crypto, czekajNaSerwer(), dane64(), DATA_DIR, { DatabaseSync }, fs, krok() (+12 more)

### Community 6 - "demo.js"
Cohesion: 0.10
Nodes (43): anulujPowrot(), anulujSkan(), anulujSuwak(), arkuszBonu(), cofnijSuwak(), cyfry(), dopasuj(), idz() (+35 more)

### Community 7 - "konta.rs"
Cohesion: 0.07
Nodes (42): buduj_ciastko(), logowanie(), uciete(), ustaw_ustawienie(), dane_logowania(), dane_profilu(), ja(), logowanie() (+34 more)

### Community 9 - "bony.rs"
Cohesion: 0.09
Nodes (32): BonWejscie, BonWiersz, DOZWOLONE_TYPY_KODU, opis_bonu_po_id(), pobierz_bon_pelny(), pole_opcjonalny_tekst(), REGEX_UUID_V4, synchronizuj_bony() (+24 more)

### Community 10 - "admin_proby.rs"
Cohesion: 0.10
Nodes (28): BUFOR_WYMIAROW, czy_liczba_01(), edytuj(), eksport(), MAX_RAMEK, MAX_ZDJEC_W_ZIP, obsluz(), parsuj_json() (+20 more)

### Community 11 - "ReportViewModel.kt"
Cohesion: 0.11
Nodes (13): AttachmentFeedbackUi, AttachmentUploadState, Failed, Pending, Uploaded, Uploading, ReportAttachmentItem, ReportError (+5 more)

### Community 12 - "SessionStore"
Cohesion: 0.12
Nodes (4): Session, SessionStore, MainViewModel, UpdateBanner

### Community 13 - "ReportRepository.kt"
Cohesion: 0.08
Nodes (25): AndroidAttachmentSource, asciiAt(), AttachmentInspectionBatch, AttachmentInspectResult, Accepted, Rejected, AttachmentSource, AttachmentValidationError (+17 more)

### Community 14 - "AddSharedScreen.kt"
Cohesion: 0.09
Nodes (11): ButtonVariant, Ghost, Primary, Soft, GradientButton(), MultiVoucherRevokeDialog(), RevokeTarget, SharedVoucherCard() (+3 more)

### Community 15 - "ApiErrorType"
Cohesion: 0.11
Nodes (18): ApiErrorType, ACCOUNT_BLOCKED, ALREADY_ADDED, ALREADY_IN_GROUP, BAD_CREDENTIALS, EMAIL_TAKEN, GROUP_FULL, INVALID_DATA (+10 more)

### Community 16 - "VersionViewModel.kt"
Cohesion: 0.12
Nodes (12): CheckStatus, CHECKING, FAILED, IDLE, UP_TO_DATE, DownloadError, FAILED, HASH (+4 more)

### Community 17 - "AuthViewModel"
Cohesion: 0.13
Nodes (4): AuthEvent, Error, Success, AuthViewModel

### Community 19 - "ApiResult"
Cohesion: 0.08
Nodes (9): ApiResult, NetworkError, Success, safeApiCall(), GroupRepository, InviteRepository, toDomain(), Group (+1 more)

### Community 20 - "trenuj.py"
Cohesion: 0.05
Nodes (38): cechy(), _cyfry(), data(), dni(), kotwica(), kwota(), liczbowe(), _miesiac() (+30 more)

### Community 21 - "FriendRepository"
Cohesion: 0.11
Nodes (11): FriendPreviewState, Failed, Idle, Loading, Ready, FriendsEvent, Message, Text (+3 more)

### Community 22 - "MainActivity.kt"
Cohesion: 0.18
Nodes (3): MainActivity, StartupGate(), KaucJuzTheme()

### Community 23 - "grupy.rs"
Cohesion: 0.16
Nodes (27): ALFABET_KODU, DLUGOSC_KODU, dolacz_do_grupy(), dolacz_uzytkownika(), Grupa, grupa_po_kodzie(), kontekst(), MAX_CZLONKOW (+19 more)

### Community 24 - "admin-proby.js"
Cohesion: 0.18
Nodes (27): idz(), kwotaTekst(), montuj(), nazwaSieci(), odswiezPrzyciski(), odswiezRamki(), odswiezStatus(), otworz() (+19 more)

### Community 25 - "u.js"
Cohesion: 0.18
Nodes (28): formatujKwote(), formatujTermin(), formatujWaznoscLinku(), inicjalizujFullscreen(), czyFullscreen(), zmienStanPrzyciskFullscreen(), mapujFormatJsBarcode(), obliczStatus() (+20 more)

### Community 26 - "Invites05Test.kt"
Cohesion: 0.21
Nodes (7): DirectInvitesResponseDto, SendInviteRequest, SentInviteDto, canInviteMemberAsFriend(), invitableFriendsForGroup(), sentInvitesByRecipient(), Invites05Test

### Community 27 - "with"
Cohesion: 0.07
Nodes (29): jobs, obraz, name, runs-on, steps, on, push, workflow_dispatch (+21 more)

### Community 28 - "FriendRepository"
Cohesion: 0.07
Nodes (17): sortFriends(), toDomain(), toFriendInvite(), FriendRepository, normalizeFriendCode(), FriendInvite, ReceivedShare, ReceivedVoucher (+9 more)

### Community 31 - "VoucherFormViewModel.kt"
Cohesion: 0.11
Nodes (6): CodeKind, BARCODE, QR, VoucherFormUiState, VoucherFormViewModel, withPhoto()

### Community 33 - "VoucherRepository"
Cohesion: 0.06
Nodes (5): SyncPreferences, NotificationCenterRepository, shouldResetForGroupChange(), VoucherRepository, SyncLock

### Community 34 - "SettingsScreen.kt"
Cohesion: 0.12
Nodes (4): SettingsRow(), SettingsScreen(), SettingsSwitchRow(), TrainingConsentDialog()

### Community 35 - "WalletViewModel.kt"
Cohesion: 0.17
Nodes (5): VoucherItemUi, WalletSums, WalletUiState, WalletViewModel, SelectionState

### Community 37 - "Friend"
Cohesion: 0.41
Nodes (6): applyNotificationDiff(), NotificationDiffInput, PersistedNotificationState, Report, Friend, NotificationsTest

### Community 38 - "ArchiveAndUpdateTest.kt"
Cohesion: 0.12
Nodes (5): TrainingMetadata, isArchived(), VoucherArchive, minuteTicker(), ArchiveAndUpdateTest

### Community 39 - "localdate"
Cohesion: 0.32
Nodes (3): calculateExpiryFromDays(), calculateVoucherStatus(), VoucherStatusTest

### Community 40 - "NetworkDao"
Cohesion: 0.17
Nodes (4): NetworkDao, NetworkEntity, toDomain(), toEntity()

### Community 42 - "4. Zmiana AI: własna sieć zamiast LLM"
Cohesion: 0.04
Nodes (46): 1. W skrócie, 2. Gdzie jesteśmy, 3.1 Wynik wymagany, 3.2 Zasada: najpierw klient, 3.3 Warstwy (MVVM), 3.4 Moduły, 3.5 Model danych (encje z `plan_projektu.md`), 3.6 Diagramy UML do przygotowania (3–4) (+38 more)

### Community 43 - "ScanScreen.kt"
Cohesion: 0.03
Nodes (16): DissolvingContent(), ScanShutter, GeometriaLogo, KaucJuzLoader(), rysujStrzalke(), zawin(), rememberAppHaptics(), LoginScreen() (+8 more)

### Community 44 - "VoucherDto"
Cohesion: 0.40
Nodes (6): OwnerDto, SyncVoucherItemDto, SyncVouchersRequest, SyncVouchersResponseDto, VoucherDto, VouchersResponseDto

### Community 45 - "VoucherScreen.kt"
Cohesion: 0.05
Nodes (21): CircleIconButton(), InviteMethodsPanel(), InviteQrCode(), KaucToastHost(), NetworkAvatar(), StatusBadge(), findActivity(), formatEpochMillis() (+13 more)

### Community 46 - "admin_wydania.rs"
Cohesion: 0.09
Nodes (23): blad_zapisu(), maks_kod(), MAX_APK, MAX_KOD, NAGLOWEK_ZIP, NIE_APK, odbierz(), Tymczasowy (+15 more)

### Community 47 - "ShareDao"
Cohesion: 0.18
Nodes (3): ShareDao, ShareEntity, toEntity()

### Community 48 - "zalaczniki.rs"
Cohesion: 0.18
Nodes (15): lista_dla_zgloszen(), lista_dla_zgloszenia(), MAX_ROZMIAR_ZALACZNIKA, MAX_ZALACZNIKOW, pobierz_wiersz(), rozszerzenie(), sprawdz_poczatek(), sprawdz_sygnature() (+7 more)

### Community 49 - "3. Milestone'y"
Cohesion: 0.06
Nodes (29): Funkcje aplikacji, Grupa docelowa, KaucJuż, Logo i wygląd, Problem, Zasada „najpierw klient”, 1. Role w zespole, 2. Wymagania techniczne z założeń projektu – jak je spełniamy (+21 more)

### Community 50 - "AppNavHost.kt"
Cohesion: 0.06
Nodes (20): navEnter(), navExit(), navPopEnter(), navPopExit(), navTween(), route(), routeTab(), Scope (+12 more)

### Community 51 - "NotificationsViewModel.kt"
Cohesion: 0.17
Nodes (6): NotificationsEvent, Message, Text, NotificationsUiState, NotificationsViewModel, LocalState

### Community 52 - "UpdateRepository.kt"
Cohesion: 0.14
Nodes (11): AppRelease, DownloadResult, Done, Failed, HashMismatch, toRelease(), UpdateCheck, Available (+3 more)

### Community 53 - "admin-regulamin.js"
Cohesion: 0.20
Nodes (14): bajty(), montuj(), odswiezPodglad(), podgladStarej(), pokaz(), publikuj(), renderHistorii(), zaladuj() (+6 more)

### Community 54 - "CommunityViewModel"
Cohesion: 0.08
Nodes (14): CommunityEvent, Message, Text, CommunityUiState, CommunityViewModel, Local, InviteDialogError, Message (+6 more)

### Community 57 - "Blad"
Cohesion: 0.11
Nodes (17): Blad, brak_miejsca(), czytaj_surowe_cialo(), dodaj_zalacznik(), id_ze_sciezki(), LIMIT_NA_DOBE, LIMIT_ZALACZNIKOW_GODZINA, lista() (+9 more)

### Community 58 - "udostepnienia.rs"
Cohesion: 0.08
Nodes (25): Krypto, skrot(), BonPelny, dodaj_kopie(), obsluz(), opis_bonu_po_id(), opis_osoby(), pobierz_bon_pelny() (+17 more)

### Community 59 - "main.js"
Cohesion: 0.13
Nodes (9): dodajPliki(), komunikat(), listaMin, msgZdjecia, odswiezPrzycisk(), pasek, przyciskZdjecia, rysujMiniatury() (+1 more)

### Community 60 - "OcrLine"
Cohesion: 0.18
Nodes (7): GrayImage, OcrLine, VoucherFeatures, Rules, VoucherInput, VoucherText, Parsed

### Community 61 - "znajomi.rs"
Cohesion: 0.19
Nodes (12): ALFABET_KODU, DLUGOSC_KODU, dodaj_znajomosc(), MAX_ZNAJOMYCH, nowe_zaproszenie(), nowy_kod(), opis_znajomego(), REGEX_PUB (+4 more)

### Community 62 - "smoke-0.4.5.js"
Cohesion: 0.16
Nodes (14): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+6 more)

### Community 64 - "AddSharedViewModel.kt"
Cohesion: 0.15
Nodes (8): AddSharedError, ALREADY_ADDED, INACTIVE, NOT_FOUND, OFFLINE, OTHER, AddSharedUiState, AddSharedViewModel

### Community 65 - "stripSymbologyPrefix"
Cohesion: 0.10
Nodes (14): stripSymbologyPrefix(), mapBarcodeFormat(), parseKaucAppLink(), scanBarcodes(), ScanOutcome, AppLink, Voucher, BarcodeGenerator (+6 more)

### Community 66 - "environment"
Cohesion: 0.12
Nodes (15): ADRES_PUBLICZNY, ANDROID_CERT_SHA256, KLUCZ_DANYCH, MAX_GB, MAX_ZDJEC_DZIENNIE, OWNER_EMAIL, environment, image (+7 more)

### Community 67 - "environment"
Cohesion: 0.12
Nodes (15): ADRES_PUBLICZNY, ANDROID_CERT_SHA256, KLUCZ_DANYCH, MAX_GB, MAX_ZDJEC_DZIENNIE, OWNER_EMAIL, build, environment (+7 more)

### Community 68 - "JsBarcode.all.min.js"
Cohesion: 0.28
Nodes (14): a(), b(), c(), e(), f(), i(), n(), o() (+6 more)

### Community 69 - "ShareRepository"
Cohesion: 0.12
Nodes (13): toDomain(), recipientsOf(), ShareRepository, ShareRecipient, Share, SharedLinkVoucher, SharePreview, countUniqueActiveSharedVouchers() (+5 more)

### Community 70 - "zaproszenia.rs"
Cohesion: 0.20
Nodes (15): jest_znajomym(), MAX_CZLONKOW, MAX_WYSLANYCH, MAX_ZNAJOMYCH, pobierz_admina_grupy(), pobierz_uzytkownika(), przyjmij(), REGEX_PRZYJMIJ (+7 more)

### Community 71 - "admin_wspolne.rs"
Cohesion: 0.19
Nodes (12): data(), data_warszawa(), dodaj_dni(), DZIEN_MS, maska_emaila(), NA_STRONE, poczatek_dnia(), przesun() (+4 more)

### Community 72 - "NotificationsScreen.kt"
Cohesion: 0.08
Nodes (18): Box, KaucCard(), PlaceholderScreen(), EmptyNotificationsCard(), formatNotificationTime(), MarkAllReadButton(), NotificationCard(), NotificationsScreen() (+10 more)

### Community 73 - "PendingLink"
Cohesion: 0.33
Nodes (7): isAcceptedHost(), parseDeepLink(), parseDeepLinkParts(), PendingLink, AddFriend, AddShared, JoinGroup

### Community 74 - "PhotoScans.kt"
Cohesion: 0.12
Nodes (3): PhotoScan, PhotoScans, ScanViewModel

### Community 75 - "KaucBottomBar.kt"
Cohesion: 0.07
Nodes (10): bottomBarContentPadding(), BottomTab, SETTINGS, SHARED, STATS, WALLET, KaucBottomBar(), NavItem() (+2 more)

### Community 76 - "md.test.js"
Cohesion: 0.15
Nodes (6): assert, ctx, fs, kod, path, vm

### Community 77 - "file"
Cohesion: 0.24
Nodes (5): ApkInstaller, InstallStart, FAILED, NEEDS_PERMISSION, STARTED

### Community 78 - "StatsViewModel.kt"
Cohesion: 0.10
Nodes (14): StatBarUi, StatGroup, ACTIVE, EXPIRED, USED, StatsPeriod, ALL, MONTH (+6 more)

### Community 79 - "admin.js"
Cohesion: 0.32
Nodes (9): init(), nawiguj(), pokazLogowanie(), pokazPanel(), sprawdzSesje(), ustawJa(), wyloguj(), zaloguj() (+1 more)

### Community 80 - "SettingsViewModel.kt"
Cohesion: 0.06
Nodes (5): TrainingPhotoPreferences, UpdatePreferences, SettingsUiState, SettingsViewModel, TrainingConsentTest

### Community 82 - "admin-pulpit.js"
Cohesion: 0.33
Nodes (9): kafel(), montuj(), obliczSkaleY(), pokaz(), renderujKafle(), renderujSieci(), renderujWykres(), svgEl() (+1 more)

### Community 83 - "admin_zip.rs"
Cohesion: 0.14
Nodes (6): czas_dos(), naglowek_lokalny(), ROZMIAR_KAWALKA, Wpis, Zip, Zip<W>

### Community 84 - "admin-wersje.js"
Cohesion: 0.40
Nodes (9): komunikat(), montuj(), pokaz(), renderuj(), skrotSha(), ustawPostep(), wiersz(), wyslij() (+1 more)

### Community 85 - "admin-uzytkownicy.js"
Cohesion: 0.36
Nodes (6): blokada(), montuj(), renderuj(), usun(), wyloguj(), zmienRange()

### Community 86 - "KaucJuż – kontrakt API (v1)"
Cohesion: 0.08
Nodes (25): Bony (synchronizacja), `DELETE /ja` (wymaga tokenu), `DELETE /udostepnienia/:id` (wymaga tokenu), `GET /bony?od=<wersja>` (wymaga tokenu), `GET /ja` (wymaga tokenu), `GET /pub/u/:token` (publiczne, limit 120 żądań na minutę z IP), `GET /sieci` (publiczne), `GET /udostepnienia` (wymaga tokenu) (+17 more)

### Community 87 - "FakeKaucApi"
Cohesion: 0.10
Nodes (4): BasicResponseDto, InviteResponseDto, RequestBody, FakeKaucApi

### Community 88 - "admin-testerzy.js"
Cohesion: 0.39
Nodes (5): pokaz(), przefiltrowane(), renderuj(), usun(), zaladuj()

### Community 90 - "Color.kt"
Cohesion: 0.29
Nodes (6): KaucColors, NetworkColors, parseNetworkColor(), toScheme(), 1.1 Kolory – `KaucColors` (theme/Color.kt), 5. Podsumowanie

### Community 91 - "1. Tokeny"
Cohesion: 0.08
Nodes (24): 1.1 Kolory (HEX), 1.2 Typografia, 1.3 Zaokrąglenia, 1.4 Cienie, 1.5 Odstępy, 1.6 Breakpointy, 1.7 Ikony, 1.8 Logo i obrazy (+16 more)

### Community 92 - "Stan pliku Figma „KaucJuz UI” – etap 1 (fundamenty i komponenty apki)"
Cohesion: 0.08
Nodes (23): 0.4.0 – udostępnianie kilku bonów naraz, Etap 0.4.0 – nowości (strona „Apka – ekrany”, 2:3), Etap 2a – Ekrany 1–6 apki (strona „Apka – ekrany”, 2:3), Etap 2b – Ekrany 7–12 apki (strona „Apka – ekrany”, 2:3), Etap 2c – Ekrany 13–18 apki (strona „Apka – ekrany”, 2:3), Etap 3a – Strona www, część 1 (strony „Strona – komponenty” 2:4 i „Strona – widoki” 2:5), Etap 3b – Strona www, część 2 (strona „Strona – widoki”, 2:5), Etap 3c – Panel admina (strona „Panel admina”, 2:6) (+15 more)

### Community 93 - "ProfileFields.kt"
Cohesion: 0.06
Nodes (12): KaucTextField(), valueStyle(), BirthDateField(), SelectableDates, GenderChoice(), labelRes(), ProfileFields(), ProfileMode (+4 more)

### Community 94 - "AppNotification"
Cohesion: 0.08
Nodes (23): AppNotification, AppUpdateAvailable, BecameGroupAdmin, GroupMemberJoined, GroupMemberLeft, IncompleteProfile, NewFriend, PendingInvite (+15 more)

### Community 95 - "ReportAttachmentsTest.kt"
Cohesion: 0.16
Nodes (6): LatestVersionDto, ReportDto, ReportRequest, ReportResponseDto, ReportsResponseDto, VersionResponseDto

### Community 96 - "admin-zgloszenia.js"
Cohesion: 0.36
Nodes (5): karta(), otworzPodglad(), renderujZalaczniki(), zalacznikUrl(), zapewnijModalPodgladu()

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

### Community 108 - "ReportRepository"
Cohesion: 0.22
Nodes (4): ReportRepository, ReportAttachmentsTest, FakeAttachmentSource, UploadedCall

### Community 117 - "GroupResponseDto"
Cohesion: 0.20
Nodes (8): GroupDto, GroupInviteDto, GroupMemberDto, GroupNameRequest, GroupPreviewResponseDto, GroupResponseDto, JoinGroupRequest, TransferAdminRequest

### Community 122 - "3. Ekrany (screens/)"
Cohesion: 0.10
Nodes (20): 3.10 Grupa rodzinna (screens/shared/GroupScreen.kt), 3.11 Znajomi (screens/shared/FriendsScreen.kt), 3.12 Udostępnione bony – lista linków (screens/shared/SharedVouchersScreen.kt), 3.13 Dodanie bonu od znajomego z linku (screens/addshared/AddSharedScreen.kt), 3.14 Archiwum (screens/archive/ArchiveScreen.kt), 3.15 Statystyki (screens/stats/StatsScreen.kt), 3.16 Profil – uzupełnienie i edycja (screens/profile/ProfileScreen.kt, ProfileFields.kt), 3.17 Ustawienia (screens/settings/SettingsScreen.kt) (+12 more)

### Community 124 - "smoke-0.3.js"
Cohesion: 0.16
Nodes (15): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+7 more)

### Community 125 - "smoke-0.4.js"
Cohesion: 0.16
Nodes (14): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+6 more)

### Community 126 - "AuthDtos.kt"
Cohesion: 0.18
Nodes (8): toDto(), AuthResponseDto, DeleteAccountRequest, LoginRequest, MeResponseDto, ProfileDto, RegisterRequest, UserDto

### Community 127 - "2. Komponenty (components/)"
Cohesion: 0.13
Nodes (15): 2.10 StartupGate (StartupGate.kt) – ekran startowy, 2.11 KaucToastHost (KaucToastHost.kt) – komunikat (toast/snackbar), 2.12 StatBar (w screens/stats/StatsScreen.kt) – pasek kwoty (używany tylko na Statystykach), 2.13 Pozostałe elementy wspólne, 2.14 PlaceholderScreen (components/PlaceholderScreen.kt), 2.1 CircleIconButton (CircleIconButton.kt), 2.2 GradientButton (GradientButton.kt) – trzy warianty + stan wyłączony/ładowania, 2.3 KaucCard (KaucCard.kt) (+7 more)

### Community 128 - "StatsScreen.kt"
Cohesion: 0.08
Nodes (20): KaucTopBar(), FriendsRow(), InfoText(), MultipleVouchersSummary(), ShareScreen(), shareScreenTitle(), VoucherSummary(), ShareUiState (+12 more)

### Community 129 - "ProfileViewModel.kt"
Cohesion: 0.12
Nodes (8): ProfileEvent, FormInvalid, NetworkError, Saved, ServerError, TooYoung, ProfileUiState, ProfileViewModel

### Community 130 - "KaucJuż – strona WWW i mały serwer"
Cohesion: 0.14
Nodes (13): Budowanie lokalne, Cloudflare Tunnel (cloudflared), Dane, Jak powstaje obraz, Jednorazowa konfiguracja GHCR, KaucJuż – strona WWW i mały serwer, Migracja ze starego wolumenu, Podgląd lokalny bez Dockera (+5 more)

### Community 131 - "NotificationsTest.kt"
Cohesion: 0.26
Nodes (8): NotificationRefreshResult, buildNotificationList(), expiringVoucherNotificationId(), inviteNotificationId(), mergeLiveTimestamps(), updateNotificationId(), InvitePersonDto, ReceivedInviteDto

### Community 132 - "1. Tokeny (theme/)"
Cohesion: 0.17
Nodes (11): 1.2 Cienie (`kaucShadow`, theme/Theme.kt), 1.3 Typografia (theme/Type.kt) – rodzina **Lato**, 1.4 Zaokrąglenia (theme/Shape.kt), 1.5 Odstępy i wymiary typowe, 1. Tokeny (theme/), 4.1 Dolny pasek – zakładki (BottomTab), 4.2 Przejścia ekranów, 4.3 Mapa przepływów (+3 more)

### Community 133 - "SharedVouchersViewModel"
Cohesion: 0.19
Nodes (5): SharedVouchersEvent, Message, Text, SharedVouchersViewModel, Local

### Community 134 - "TrainingPhotoQueue.kt"
Cohesion: 0.14
Nodes (4): FieldBox, VoucherLayout, TrainingPhotoQueue, StagedPhoto

### Community 135 - "formatGrosze"
Cohesion: 0.24
Nodes (3): formatGrosze(), parseKwotaDoGroszy(), MoneyTest

### Community 136 - "KaucJuż – kontrakt API, zmiany w wersji 0.3"
Cohesion: 0.20
Nodes (9): KaucJuż – kontrakt API, zmiany w wersji 0.3, Panel admina (0.3), Rangi, Regulamin, Wersje aplikacji (aktualizacje), Wysyłanie bonu znajomemu, Zdjęcia do nauki z danymi (opt-in „Pomagam uczyć KaucJuż”), Zgłoszenia od użytkowników (+1 more)

### Community 138 - "smoke-0.5.js"
Cohesion: 0.14
Nodes (19): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, http, krok() (+11 more)

### Community 139 - "Wspólny brief dla agentów rysujących w Figmie"
Cohesion: 0.40
Nodes (4): Raport końcowy (krótki), Wspólny brief dla agentów rysujących w Figmie, Zasady techniczne (obowiązkowe), Źródła prawdy (czytaj, nie zmieniaj)

### Community 142 - "KaucApi.kt"
Cohesion: 0.24
Nodes (9): AddSharedVoucherRequest, AddSharedVoucherResponseDto, CreateShareRequest, CreateShareResponseDto, PublicNetworkDto, PublicShareResponseDto, PublicVoucherDto, ShareDto (+1 more)

### Community 145 - "FriendDtos.kt"
Cohesion: 0.29
Nodes (9): AddFriendRequest, AddFriendResponseDto, FriendDto, FriendPreviewResponseDto, FriendsResponseDto, PersonDto, ReceivedShareDto, ReceivedSharesResponseDto (+1 more)

### Community 146 - "ReceivedViewModel.kt"
Cohesion: 0.20
Nodes (6): ReceivedEvent, Message, Text, ReceivedUiState, ReceivedViewModel, Local

### Community 149 - "RecognitionFormTest.kt"
Cohesion: 0.15
Nodes (7): RecognizedVoucher, VoucherField, AMOUNT, EXPIRY, ISSUE_DATE, NETWORK, RecognitionFormTest

### Community 150 - "VoucherEntity"
Cohesion: 0.24
Nodes (6): VoucherEntity, isOwnedBy(), toDomain(), toEntity(), toSyncDto(), VoucherMapperTest

### Community 151 - "GroupMember"
Cohesion: 0.28
Nodes (9): toDomain(), GroupInvite, GroupInvitePreview, GroupMember, GroupCard(), GroupScreen(), memberName(), MemberRow() (+1 more)

### Community 152 - "VoucherViewModel.kt"
Cohesion: 0.06
Nodes (9): NetworkRepository, Network, Routes, ArchiveItemUi, ArchiveUiState, ArchiveViewModel, UsedResult, VoucherDetailsUiState (+1 more)

### Community 154 - "Voucher"
Cohesion: 0.19
Nodes (7): buildTimeBuckets(), niceScaleMaxGr(), rangeGranularity(), statDate(), statGroup(), last30DaysSums(), StatsLogicTest

### Community 157 - "VoucherFeaturesTest.kt"
Cohesion: 0.13
Nodes (6): VoucherFeaturesTest, Czas odczytu i obróbka zdjęcia, Jak to działa, Rozpoznawanie bonów: nauka sieci, Uruchomienie, Wyniki, paczka 1 (46 zdjęć po odrzuceniu 3 duplikatów i bonu w euro)

### Community 159 - "NotificationModels.kt"
Cohesion: 0.14
Nodes (18): toSnapshot(), FriendSnapshot, GroupMemberSnapshot, GroupSnapshot, PersistedNotification, PersistedNotificationKind, GROUP_BECAME_ADMIN, GROUP_MEMBER_JOINED (+10 more)

### Community 161 - "API 0.5 (zmiany względem 0.4.5)"
Cohesion: 0.25
Nodes (7): API 0.5 (zmiany względem 0.4.5), Kod grupy: jednorazowy, Kod znajomego: stały, Otrzymane udostępnienia, Usunięcie jednego bonu z udostępnienia, Zaproszenia w aplikacji (nowe), Załączniki do zgłoszeń (nowe)

### Community 163 - "TimeGranularity"
Cohesion: 0.40
Nodes (5): TimeGranularity, DAY, MONTH, WEEK, YEAR

### Community 165 - "localdate"
Cohesion: 0.22
Nodes (6): VoucherStatus, ACTIVE, EXPIRED, EXPIRING, USED, daysUntil()

## Knowledge Gaps
- **123 isolated node(s):** `Pending`, `Uploaded`, `Uploading`, `Network`, `FormInvalid` (+118 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1020 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **85 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `VoucherRepository` connect `VoucherRepository` to `AddSharedViewModel.kt`, `WalletViewModel.kt`, `TrainingPhotoWorker.kt`, `KaucApi`, `Inject`, `SessionStore`, `admin_wydania.rs`, `VoucherDao`, `ApiResult`, `ReceivedViewModel.kt`, `KaucDatabase`, `VoucherViewModel.kt`, `FriendRepository`, `Inject`, `Voucher`, `VoucherFormViewModel.kt`?**
  _High betweenness centrality (0.056) - this node is a cross-community bridge._
- **Are the 97 inferred relationships involving `Zadanie` (e.g. with `blokada_uzytkownika()` and `czy_secure()`) actually correct?**
  _`Zadanie` has 97 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Pending`, `Uploaded`, `Uploading` to the rest of the system?**
  _123 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `AuthRepository` be split into smaller, more focused modules?**
  _Cohesion score 0.10338680926916222 - nodes in this community are weakly interconnected._
- **Why does `KaucApi` connect `KaucApi` to `AuthRepository`, `VoucherRepository`, `NetworkModule.kt`, `ShareRepository`, `VoucherDto`, `ReportRepository.kt`, `KaucApi.kt`, `ReportRepository`, `FriendDtos.kt`, `ApiResult`, `UpdateRepository.kt`, `GroupResponseDto`, `FakeKaucApi`, `VoucherViewModel.kt`, `FriendRepository`, `AuthDtos.kt`, `ReportAttachmentsTest.kt`?**
  _High betweenness centrality (0.046) - this node is a cross-community bridge._
- **Are the 90 inferred relationships involving `Wynik` (e.g. with `blokada_uzytkownika()` and `do_prob()`) actually correct?**
  _`Wynik` has 90 INFERRED edges - model-reasoned connections that need verification._
- **Should `WalletScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.12240896358543417 - nodes in this community are weakly interconnected._