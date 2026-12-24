# Graph Report - KaucJuz  (2026-12-24)

## Corpus Check
- 243 files · ~270,013 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 91 file(s) not represented in the graph (top: .xml 29, .typ 20, .ttf 12)

## Summary
- 3749 nodes · 10240 edges · 199 communities (111 shown, 88 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 486 edges (avg confidence: 0.69)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `1edd1724`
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
- NotificationCenterRepository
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
- FriendsViewModel.kt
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
- smoke-0.7.js
- ArchiveAndUpdateTest.kt
- localdate
- NetworkDao
- MainViewModel.kt
- 4. Zmiana AI: własna sieć zamiast LLM
- ScanScreen.kt
- VoucherDto
- background
- admin_wydania.rs
- ShareDao
- dispatchers
- 3. Milestone'y
- AppNavHost.kt
- ArchiveViewModel.kt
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
- UpdatePreferences
- Box
- PendingLink
- PhotoScans.kt
- KaucBottomBar.kt
- md.test.js
- file
- StatsViewModel.kt
- admin.js
- TrainingPhotoPreferences
- AppModule.kt
- admin-pulpit.js
- Zip<W>
- admin-wersje.js
- admin-uzytkownicy.js
- KaucJuż – kontrakt API (v1)
- FakeKaucApi
- admin-testerzy.js
- _this
- Color.kt
- 1. Tokeny
- Stan pliku Figma „KaucJuz UI” – etap 1 (fundamenty i komponenty apki)
- WalletScreen.kt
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
- KaucApi
- 3. Ekrany (screens/)
- WalletScreen
- smoke-0.3.js
- smoke-0.4.js
- AuthDtos.kt
- 2. Komponenty (components/)
- .format
- ProfileViewModel.kt
- KaucJuż – strona WWW i mały serwer
- 1. Tokeny (theme/)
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
- ArchiveAndUpdateTest.kt
- GroupRepository
- VoucherViewModel.kt
- NotificationStore
- Voucher
- VoucherLayoutTest.kt
- VoucherRepository.kt
- Rozpoznawanie bonów: nauka sieci
- NotificationsTest.kt
- AuthInterceptor
- API 0.5 (zmiany względem 0.4.5)
- NetworksResponseDto

## God Nodes (most connected - your core abstractions)
1. `App` - 152 edges
2. `Zadanie` - 112 edges
3. `Wynik` - 92 edges
4. `ApiResult` - 78 edges
5. `Box` - 62 edges
6. `KaucApi` - 62 edges
7. `VoucherRepository` - 50 edges
8. `FakeKaucApi` - 47 edges
9. `safeApiCall()` - 47 edges
10. `Blad` - 47 edges

## Surprising Connections (you probably didn't know these)
- `M2 – Architektura` --references--> `User`  [INFERRED]
  plan_projektu.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/User.kt
- `3.5 Model danych (encje z `plan_projektu.md`)` --references--> `User`  [INFERRED]
  Prezentacje/prezentacja2/wyjasnienie_M2_M3.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/User.kt
- `Jak to działa` --references--> `VoucherFeaturesTest`  [INFERRED]
  ml/README.md → android/app/src/test/java/pl/kaucjuz/app/VoucherFeaturesTest.kt
- `1.2 Cienie (`kaucShadow`, theme/Theme.kt)` --references--> `kaucShadow()`  [INFERRED]
  docs/figma/spec-apka.md → android/app/src/main/java/pl/kaucjuz/app/ui/theme/Theme.kt
- `1.1 Kolory – `KaucColors` (theme/Color.kt)` --references--> `KaucColors`  [INFERRED]
  docs/figma/spec-apka.md → android/app/src/main/java/pl/kaucjuz/app/ui/theme/Color.kt

## Import Cycles
- None detected.

## Communities (199 total, 88 thin omitted)

### Community 0 - "AuthRepository"
Cohesion: 0.11
Nodes (6): toDomain(), AuthRepository, SyncLock, User, UserProfile, KaucJuzApp

### Community 1 - "WalletScreen.kt"
Cohesion: 0.08
Nodes (10): ButtonVariant, Ghost, Primary, Soft, KaucTopBar(), PlaceholderScreen(), NotificationVisual, KaucTheme (+2 more)

### Community 2 - "App"
Cohesion: 0.05
Nodes (111): blad_500(), blokada_uzytkownika(), blokuj(), brak_uprawnien(), buduj_ciastko(), CACHE_ZDJECIA_MS, cel_dzialania(), CZAS_TRWANIA_SESJI (+103 more)

### Community 3 - "wspolne.rs"
Cohesion: 0.06
Nodes (38): R, blad(), dane_z_naglowka(), dekoduj_sciezke(), LIMIT_TESTY_IP, LIMIT_ZDJEC_IP, MAX_ZDJECIE, nie_znaleziono() (+30 more)

### Community 4 - "ReportScreen.kt"
Cohesion: 0.19
Nodes (8): AttachmentFeedbackBanner(), AttachmentRow(), AttachmentsSection(), ErrorText(), ReportCard(), ReportScreen(), StatusPill(), typeLabel()

### Community 5 - "smoke-admin.js"
Cohesion: 0.15
Nodes (20): assert, crypto, czekajNaSerwer(), dane64(), DATA_DIR, { DatabaseSync }, fs, krok() (+12 more)

### Community 6 - "demo.js"
Cohesion: 0.10
Nodes (43): anulujPowrot(), anulujSkan(), anulujSuwak(), arkuszBonu(), cofnijSuwak(), cyfry(), dopasuj(), idz() (+35 more)

### Community 7 - "konta.rs"
Cohesion: 0.07
Nodes (44): logowanie(), stale_czasowo_rowne(), ustaw_ustawienie(), dane_logowania(), dane_profilu(), ja(), logowanie(), MAX_WIEK (+36 more)

### Community 9 - "bony.rs"
Cohesion: 0.09
Nodes (32): BonWejscie, BonWiersz, DOZWOLONE_TYPY_KODU, opis_bonu_po_id(), pobierz_bon_pelny(), pole_opcjonalny_tekst(), REGEX_UUID_V4, synchronizuj_bony() (+24 more)

### Community 10 - "admin_proby.rs"
Cohesion: 0.07
Nodes (41): BUFOR_WYMIAROW, czy_liczba_01(), edytuj(), eksport(), MAX_RAMEK, MAX_ZDJEC_W_ZIP, obsluz(), parsuj_json() (+33 more)

### Community 11 - "ReportViewModel.kt"
Cohesion: 0.14
Nodes (13): AttachmentFeedbackUi, AttachmentUploadState, Failed, Pending, Uploaded, Uploading, ReportAttachmentItem, ReportError (+5 more)

### Community 13 - "ReportRepository.kt"
Cohesion: 0.07
Nodes (25): AndroidAttachmentSource, RequestBody, asciiAt(), AttachmentInspectionBatch, AttachmentInspectResult, Accepted, Rejected, AttachmentValidationError (+17 more)

### Community 14 - "AddSharedScreen.kt"
Cohesion: 0.11
Nodes (4): GradientButton(), InviteMethodsPanel(), InviteQrCode(), kaucShadow()

### Community 15 - "ApiErrorType"
Cohesion: 0.11
Nodes (18): ApiErrorType, ACCOUNT_BLOCKED, ALREADY_ADDED, ALREADY_IN_GROUP, BAD_CREDENTIALS, EMAIL_TAKEN, GROUP_FULL, INVALID_DATA (+10 more)

### Community 16 - "VersionViewModel.kt"
Cohesion: 0.15
Nodes (12): CheckStatus, CHECKING, FAILED, IDLE, UP_TO_DATE, DownloadError, FAILED, HASH (+4 more)

### Community 17 - "AuthViewModel"
Cohesion: 0.08
Nodes (11): Gender, FEMALE, MALE, OTHER, UNDISCLOSED, AuthEvent, Error, Success (+3 more)

### Community 19 - "ApiResult"
Cohesion: 0.08
Nodes (11): sortFriends(), toFriendInvite(), ApiResult, NetworkError, Success, safeApiCall(), ErrorDto, FriendRepository (+3 more)

### Community 20 - "trenuj.py"
Cohesion: 0.05
Nodes (38): cechy(), _cyfry(), data(), dni(), kotwica(), kwota(), liczbowe(), _miesiac() (+30 more)

### Community 21 - "FriendsViewModel.kt"
Cohesion: 0.06
Nodes (18): AvatarStore, NotificationsEvent, Message, Text, NotificationsUiState, NotificationsViewModel, LocalState, FriendPreviewState (+10 more)

### Community 22 - "MainActivity.kt"
Cohesion: 0.18
Nodes (3): MainActivity, StartupGate(), KaucJuzTheme()

### Community 23 - "grupy.rs"
Cohesion: 0.16
Nodes (27): ALFABET_KODU, DLUGOSC_KODU, dolacz_do_grupy(), dolacz_uzytkownika(), Grupa, grupa_po_kodzie(), kontekst(), MAX_CZLONKOW (+19 more)

### Community 24 - "admin-proby.js"
Cohesion: 0.17
Nodes (28): idz(), kwotaTekst(), montuj(), nazwaSieci(), odswiezPrzyciski(), odswiezRamki(), odswiezStatus(), odswiezZalezne() (+20 more)

### Community 25 - "u.js"
Cohesion: 0.18
Nodes (28): formatujKwote(), formatujTermin(), formatujWaznoscLinku(), inicjalizujFullscreen(), czyFullscreen(), zmienStanPrzyciskFullscreen(), mapujFormatJsBarcode(), obliczStatus() (+20 more)

### Community 26 - "Invites05Test.kt"
Cohesion: 0.19
Nodes (7): DirectInvitesResponseDto, SendInviteRequest, SentInviteDto, canInviteMemberAsFriend(), invitableFriendsForGroup(), sentInvitesByRecipient(), Invites05Test

### Community 27 - "with"
Cohesion: 0.07
Nodes (29): jobs, obraz, name, runs-on, steps, on, push, workflow_dispatch (+21 more)

### Community 28 - "FriendRepository"
Cohesion: 0.12
Nodes (9): normalizeFriendCode(), ShareAction, FRIEND, LINK, shareActionFor(), ShareViewModel, Local, toggleFriendSelection() (+1 more)

### Community 31 - "VoucherFormViewModel.kt"
Cohesion: 0.13
Nodes (9): RecognizedVoucher, VoucherField, AMOUNT, EXPIRY, ISSUE_DATE, NETWORK, VoucherFormUiState, VoucherFormViewModel (+1 more)

### Community 34 - "SettingsScreen.kt"
Cohesion: 0.12
Nodes (4): SettingsRow(), SettingsScreen(), SettingsSwitchRow(), TrainingConsentDialog()

### Community 35 - "WalletViewModel.kt"
Cohesion: 0.17
Nodes (6): last30DaysSums(), VoucherItemUi, WalletSums, WalletUiState, WalletViewModel, SelectionState

### Community 37 - "smoke-0.7.js"
Cohesion: 0.16
Nodes (19): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+11 more)

### Community 38 - "ArchiveAndUpdateTest.kt"
Cohesion: 0.16
Nodes (3): isArchived(), VoucherArchive, ArchiveAndUpdateTest

### Community 39 - "localdate"
Cohesion: 0.12
Nodes (9): VoucherStatus, ACTIVE, EXPIRED, EXPIRING, USED, calculateExpiryFromDays(), calculateVoucherStatus(), daysUntil() (+1 more)

### Community 41 - "MainViewModel.kt"
Cohesion: 0.10
Nodes (4): MainViewModel, UpdateBanner, SettingsUiState, SettingsViewModel

### Community 42 - "4. Zmiana AI: własna sieć zamiast LLM"
Cohesion: 0.04
Nodes (46): 1. W skrócie, 2. Gdzie jesteśmy, 3.1 Wynik wymagany, 3.2 Zasada: najpierw klient, 3.3 Warstwy (MVVM), 3.4 Moduły, 3.5 Model danych (encje z `plan_projektu.md`), 3.6 Diagramy UML do przygotowania (3–4) (+38 more)

### Community 43 - "ScanScreen.kt"
Cohesion: 0.03
Nodes (13): DissolvingContent(), ScanShutter, GeometriaLogo, KaucJuzLoader(), rysujStrzalke(), zawin(), findActivity(), ScanScreen() (+5 more)

### Community 44 - "VoucherDto"
Cohesion: 0.40
Nodes (6): OwnerDto, SyncVoucherItemDto, SyncVouchersRequest, SyncVouchersResponseDto, VoucherDto, VouchersResponseDto

### Community 45 - "background"
Cohesion: 0.08
Nodes (12): CircleIconButton(), KaucToastHost(), StatusBadge(), findActivity(), formatEpochMillis(), InfoRow(), SheetActionRow(), VoucherScreen() (+4 more)

### Community 46 - "admin_wydania.rs"
Cohesion: 0.06
Nodes (27): blad_zapisu(), jedno(), maks_kod(), MAX_APK, MAX_KOD, NAGLOWEK_ZIP, NIE_APK, odbierz() (+19 more)

### Community 47 - "ShareDao"
Cohesion: 0.18
Nodes (3): ShareDao, ShareEntity, toEntity()

### Community 48 - "dispatchers"
Cohesion: 0.17
Nodes (6): BarcodeGenerator, BarcodeResult, Empty, Error, Loading, Success

### Community 49 - "3. Milestone'y"
Cohesion: 0.06
Nodes (29): Funkcje aplikacji, Grupa docelowa, KaucJuż, Logo i wygląd, Problem, Zasada „najpierw klient”, 1. Role w zespole, 2. Wymagania techniczne z założeń projektu – jak je spełniamy (+21 more)

### Community 50 - "AppNavHost.kt"
Cohesion: 0.06
Nodes (21): navEnter(), navExit(), navPopEnter(), navPopExit(), navTween(), route(), routeTab(), Scope (+13 more)

### Community 51 - "ArchiveViewModel.kt"
Cohesion: 0.23
Nodes (3): ArchiveItemUi, ArchiveUiState, ArchiveViewModel

### Community 52 - "UpdateRepository.kt"
Cohesion: 0.13
Nodes (11): AppRelease, DownloadResult, Done, Failed, HashMismatch, toRelease(), UpdateCheck, Available (+3 more)

### Community 53 - "admin-regulamin.js"
Cohesion: 0.20
Nodes (14): bajty(), montuj(), odswiezPodglad(), podgladStarej(), pokaz(), publikuj(), renderHistorii(), zaladuj() (+6 more)

### Community 54 - "CommunityViewModel"
Cohesion: 0.09
Nodes (14): CommunityEvent, Message, Text, CommunityUiState, CommunityViewModel, Local, InviteDialogError, Message (+6 more)

### Community 57 - "Blad"
Cohesion: 0.07
Nodes (35): Blad, lista_dla_zgloszen(), lista_dla_zgloszenia(), MAX_ROZMIAR_ZALACZNIKA, MAX_ZALACZNIKOW, odczytaj_plik(), pobierz_wiersz(), rozszerzenie() (+27 more)

### Community 58 - "udostepnienia.rs"
Cohesion: 0.09
Nodes (15): Krypto, BonPelny, dodaj_kopie(), opis_bonu_po_id(), opis_osoby(), pobierz_bon_pelny(), PubUdostepnienie, REGEX_PUB_U (+7 more)

### Community 59 - "main.js"
Cohesion: 0.13
Nodes (9): dodajPliki(), komunikat(), listaMin, msgZdjecia, odswiezPrzycisk(), pasek, przyciskZdjecia, rysujMiniatury() (+1 more)

### Community 60 - "OcrLine"
Cohesion: 0.12
Nodes (8): GrayImage, OcrLine, VoucherFeatures, Rules, VoucherInput, VoucherText, Parsed, VoucherFeaturesTest

### Community 61 - "znajomi.rs"
Cohesion: 0.19
Nodes (12): ALFABET_KODU, DLUGOSC_KODU, dodaj_znajomosc(), MAX_ZNAJOMYCH, nowe_zaproszenie(), nowy_kod(), opis_znajomego(), REGEX_PUB (+4 more)

### Community 62 - "smoke-0.4.5.js"
Cohesion: 0.16
Nodes (14): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+6 more)

### Community 64 - "AddSharedViewModel.kt"
Cohesion: 0.12
Nodes (11): toDomain(), SharedLinkVoucher, SharePreview, AddSharedError, ALREADY_ADDED, INACTIVE, NOT_FOUND, OFFLINE (+3 more)

### Community 65 - "stripSymbologyPrefix"
Cohesion: 0.19
Nodes (8): stripSymbologyPrefix(), mapBarcodeFormat(), parseKaucAppLink(), scanBarcodes(), ScanOutcome, AppLink, Voucher, CodeTextTest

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
Cohesion: 0.10
Nodes (15): recipientsOf(), ShareRepository, ShareRecipient, Share, countUniqueActiveSharedVouchers(), groupSharesByVoucher(), SharedVoucherGroupUi, SharedVouchersEvent (+7 more)

### Community 70 - "zaproszenia.rs"
Cohesion: 0.07
Nodes (24): main(), obsluz(), obsluz_api(), port(), przygotuj(), rozmiar_katalogu(), sprawdz_zdrowie(), dzisiaj() (+16 more)

### Community 72 - "Box"
Cohesion: 0.06
Nodes (34): Box, KaucCard(), NetworkAvatar(), EmptyNotificationsCard(), formatNotificationTime(), MarkAllReadButton(), NotificationCard(), NotificationsScreen() (+26 more)

### Community 73 - "PendingLink"
Cohesion: 0.33
Nodes (7): isAcceptedHost(), parseDeepLink(), parseDeepLinkParts(), PendingLink, AddFriend, AddShared, JoinGroup

### Community 74 - "PhotoScans.kt"
Cohesion: 0.11
Nodes (3): PhotoScan, PhotoScans, ScanViewModel

### Community 75 - "KaucBottomBar.kt"
Cohesion: 0.05
Nodes (11): bottomBarContentPadding(), BottomTab, SETTINGS, SHARED, STATS, WALLET, KaucBottomBar(), NavItem() (+3 more)

### Community 76 - "md.test.js"
Cohesion: 0.15
Nodes (6): assert, ctx, fs, kod, path, vm

### Community 77 - "file"
Cohesion: 0.24
Nodes (5): ApkInstaller, InstallStart, FAILED, NEEDS_PERMISSION, STARTED

### Community 78 - "StatsViewModel.kt"
Cohesion: 0.10
Nodes (24): buildTimeBuckets(), niceScaleMaxGr(), rangeGranularity(), StatBarUi, statDate(), StatGroup, statGroup(), ACTIVE (+16 more)

### Community 79 - "admin.js"
Cohesion: 0.32
Nodes (9): init(), nawiguj(), pokazLogowanie(), pokazPanel(), sprawdzSesje(), ustawJa(), wyloguj(), zaloguj() (+1 more)

### Community 80 - "TrainingPhotoPreferences"
Cohesion: 0.09
Nodes (3): SyncPreferences, TrainingPhotoPreferences, TrainingConsentTest

### Community 82 - "admin-pulpit.js"
Cohesion: 0.33
Nodes (9): kafel(), montuj(), obliczSkaleY(), pokaz(), renderujKafle(), renderujSieci(), renderujWykres(), svgEl() (+1 more)

### Community 83 - "Zip<W>"
Cohesion: 0.33
Nodes (3): czas_dos(), naglowek_lokalny(), Zip<W>

### Community 84 - "admin-wersje.js"
Cohesion: 0.40
Nodes (9): komunikat(), montuj(), pokaz(), renderuj(), skrotSha(), ustawPostep(), wiersz(), wyslij() (+1 more)

### Community 85 - "admin-uzytkownicy.js"
Cohesion: 0.36
Nodes (6): blokada(), montuj(), renderuj(), usun(), wyloguj(), zmienRange()

### Community 86 - "KaucJuż – kontrakt API (v1)"
Cohesion: 0.08
Nodes (25): Bony (synchronizacja), `DELETE /ja` (wymaga tokenu), `DELETE /udostepnienia/:id` (wymaga tokenu), `GET /bony?od=<wersja>` (wymaga tokenu), `GET /ja` (wymaga tokenu), `GET /pub/u/:token` (publiczne, limit 120 żądań na minutę z IP), `GET /sieci` (publiczne), `GET /udostepnienia` (wymaga tokenu) (+17 more)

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

### Community 93 - "WalletScreen.kt"
Cohesion: 0.04
Nodes (13): KaucTextField(), valueStyle(), rememberAppHaptics(), LoginScreen(), BirthDateField(), SelectableDates, GenderChoice(), labelRes() (+5 more)

### Community 94 - "AppNotification"
Cohesion: 0.08
Nodes (26): AppNotification, AppUpdateAvailable, BecameGroupAdmin, GroupMemberJoined, GroupMemberLeft, IncompleteProfile, NewFriend, PendingInvite (+18 more)

### Community 95 - "ReportAttachmentsTest.kt"
Cohesion: 0.14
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
Cohesion: 0.24
Nodes (5): AttachmentSource, ReportRepository, ReportAttachmentsTest, FakeAttachmentSource, UploadedCall

### Community 117 - "KaucApi"
Cohesion: 0.09
Nodes (10): GroupDto, GroupInviteDto, GroupMemberDto, GroupNameRequest, GroupPreviewResponseDto, GroupResponseDto, InviteResponseDto, JoinGroupRequest (+2 more)

### Community 122 - "3. Ekrany (screens/)"
Cohesion: 0.10
Nodes (20): 3.10 Grupa rodzinna (screens/shared/GroupScreen.kt), 3.11 Znajomi (screens/shared/FriendsScreen.kt), 3.12 Udostępnione bony – lista linków (screens/shared/SharedVouchersScreen.kt), 3.13 Dodanie bonu od znajomego z linku (screens/addshared/AddSharedScreen.kt), 3.14 Archiwum (screens/archive/ArchiveScreen.kt), 3.15 Statystyki (screens/stats/StatsScreen.kt), 3.16 Profil – uzupełnienie i edycja (screens/profile/ProfileScreen.kt, ProfileFields.kt), 3.17 Ustawienia (screens/settings/SettingsScreen.kt) (+12 more)

### Community 123 - "WalletScreen"
Cohesion: 0.44
Nodes (6): FilterPill(), NotificationsBellButton(), StatCard(), VoucherRow(), WalletHero(), WalletScreen()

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

### Community 128 - ".format"
Cohesion: 0.23
Nodes (8): ChartWithScale(), cleanBarLabel(), DetailCard(), formatScaleZl(), SectionTitle(), StatsScreen(), timeBarDimensions(), VBar()

### Community 129 - "ProfileViewModel.kt"
Cohesion: 0.12
Nodes (8): ProfileEvent, FormInvalid, NetworkError, Saved, ServerError, TooYoung, ProfileUiState, ProfileViewModel

### Community 130 - "KaucJuż – strona WWW i mały serwer"
Cohesion: 0.14
Nodes (13): Budowanie lokalne, Cloudflare Tunnel (cloudflared), Dane, Jak powstaje obraz, Jednorazowa konfiguracja GHCR, KaucJuż – strona WWW i mały serwer, Migracja ze starego wolumenu, Podgląd lokalny bez Dockera (+5 more)

### Community 132 - "1. Tokeny (theme/)"
Cohesion: 0.17
Nodes (11): 1.2 Cienie (`kaucShadow`, theme/Theme.kt), 1.3 Typografia (theme/Type.kt) – rodzina **Lato**, 1.4 Zaokrąglenia (theme/Shape.kt), 1.5 Odstępy i wymiary typowe, 1. Tokeny (theme/), 4.1 Dolny pasek – zakładki (BottomTab), 4.2 Przejścia ekranów, 4.3 Mapa przepływów (+3 more)

### Community 134 - "TrainingPhotoQueue.kt"
Cohesion: 0.11
Nodes (5): FieldBox, VoucherLayout, TrainingMetadata, TrainingPhotoQueue, StagedPhoto

### Community 135 - "formatGrosze"
Cohesion: 0.36
Nodes (3): formatGrosze(), parseKwotaDoGroszy(), MoneyTest

### Community 136 - "KaucJuż – kontrakt API, zmiany w wersji 0.3"
Cohesion: 0.18
Nodes (10): KaucJuż – kontrakt API, zmiany w wersji 0.3, Migracja `user_version = 7`, Panel admina (0.3), Rangi, Regulamin, Wersje aplikacji (aktualizacje), Wysyłanie bonu znajomemu, Zdjęcia do nauki z danymi (opt-in „Pomagam uczyć KaucJuż”) (+2 more)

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
Cohesion: 0.18
Nodes (10): toDomain(), ReceivedShare, ReceivedVoucher, filterVisibleReceivedShares(), ReceivedEvent, Message, Text, ReceivedUiState (+2 more)

### Community 151 - "GroupRepository"
Cohesion: 0.15
Nodes (6): toDomain(), GroupRepository, Group, GroupInvite, GroupInvitePreview, GroupMember

### Community 152 - "VoucherViewModel.kt"
Cohesion: 0.17
Nodes (3): UsedResult, VoucherDetailsUiState, VoucherViewModel

### Community 156 - "VoucherRepository.kt"
Cohesion: 0.12
Nodes (10): isOwnedBy(), toDomain(), toEntity(), toSyncDto(), shouldResetForGroupChange(), CodeKind, BARCODE, QR (+2 more)

### Community 157 - "Rozpoznawanie bonów: nauka sieci"
Cohesion: 0.33
Nodes (5): Czas odczytu i obróbka zdjęcia, Jak to działa, Rozpoznawanie bonów: nauka sieci, Uruchomienie, Wyniki, paczka 1 (46 zdjęć po odrzuceniu 3 duplikatów i bonu w euro)

### Community 159 - "NotificationsTest.kt"
Cohesion: 0.09
Nodes (35): toDomain(), toEntity(), NotificationRefreshResult, applyNotificationDiff(), buildNotificationList(), expiringVoucherNotificationId(), inviteNotificationId(), mergeLiveTimestamps() (+27 more)

### Community 161 - "API 0.5 (zmiany względem 0.4.5)"
Cohesion: 0.25
Nodes (7): API 0.5 (zmiany względem 0.4.5), Kod grupy: jednorazowy, Kod znajomego: stały, Otrzymane udostępnienia, Usunięcie jednego bonu z udostępnienia, Zaproszenia w aplikacji (nowe), Załączniki do zgłoszeń (nowe)

## Knowledge Gaps
- **123 isolated node(s):** `Pending`, `Uploaded`, `Uploading`, `Network`, `FormInvalid` (+118 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1033 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **88 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `VoucherRepository` connect `VoucherRepository` to `AuthRepository`, `NotificationCenterRepository`, `SessionStore`, `VoucherDao`, `ApiResult`, `ReceivedViewModel.kt`, `GroupRepository`, `VoucherViewModel.kt`, `FriendRepository`, `VoucherRepository.kt`, `Inject`, `VoucherFormViewModel.kt`, `WalletViewModel.kt`, `TrainingPhotoWorker.kt`, `ArchiveViewModel.kt`, `KaucDatabase`, `AddSharedViewModel.kt`, `ShareRepository`, `zaproszenia.rs`, `StatsViewModel.kt`, `TrainingPhotoPreferences`, `KaucApi`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._
- **Are the 97 inferred relationships involving `Zadanie` (e.g. with `blokada_uzytkownika()` and `czy_secure()`) actually correct?**
  _`Zadanie` has 97 INFERRED edges - model-reasoned connections that need verification._
- **What connects `Pending`, `Uploaded`, `Uploading` to the rest of the system?**
  _123 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `AuthRepository` be split into smaller, more focused modules?**
  _Cohesion score 0.11174242424242424 - nodes in this community are weakly interconnected._
- **Why does `KaucApi` connect `KaucApi` to `AuthRepository`, `VoucherRepository`, `NetworkModule.kt`, `ShareRepository`, `NotificationCenterRepository`, `VoucherDto`, `ReportRepository.kt`, `KaucApi.kt`, `ReportRepository`, `FriendDtos.kt`, `ApiResult`, `UpdateRepository.kt`, `FakeKaucApi`, `GroupRepository`, `VoucherRepository.kt`, `AuthDtos.kt`, `ReportAttachmentsTest.kt`?**
  _High betweenness centrality (0.040) - this node is a cross-community bridge._
- **Are the 90 inferred relationships involving `Wynik` (e.g. with `blokada_uzytkownika()` and `do_prob()`) actually correct?**
  _`Wynik` has 90 INFERRED edges - model-reasoned connections that need verification._
- **Should `WalletScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.07672176308539945 - nodes in this community are weakly interconnected._