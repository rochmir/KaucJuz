# Graph Report - KaucjuszAPP  (2026-12-04)

## Corpus Check
- 228 files · ~255,107 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 89 file(s) not represented in the graph (top: .xml 29, .typ 20, .ttf 12)

## Summary
- 3492 nodes · 9644 edges · 168 communities (111 shown, 57 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 470 edges (avg confidence: 0.68)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `9313dd08`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- KaucApi
- LoginScreen.kt
- admin.rs
- wspolne.rs
- ScanScreen.kt
- smoke-admin.js
- demo.js
- konta.rs
- NotificationsScreen.kt
- bony.rs
- admin_proby.rs
- ReportViewModel.kt
- SessionStore
- ReportRepository.kt
- ReportScreen.kt
- ApiErrorType
- CommunityViewModel
- AuthViewModel
- VoucherDao
- ApiResult
- App
- FriendsViewModel.kt
- MainActivity.kt
- Zadanie
- admin-proby.js
- u.js
- Invites05Test.kt
- with
- AuthRepository
- Inject
- KJ
- NetworkRepository
- NetworkModule.kt
- VoucherRepository
- SettingsScreen.kt
- WalletViewModel.kt
- TrainingPhotoWorker.kt
- Friend
- ArchiveAndUpdateTest
- VoucherStatus
- NetworkDao
- PendingLink
- 4. Zmiana AI: własna sieć zamiast LLM
- UpdateRepository.kt
- VoucherRepository.kt
- VoucherFormScreen.kt
- admin_wydania.rs
- ShareDao
- InviteQr.kt
- 3. Milestone'y
- AppNavHost.kt
- NotificationsViewModel.kt
- VersionViewModel.kt
- admin-regulamin.js
- ShareRepository
- KaucDatabase
- Blad
- udostepnienia.rs
- main.js
- FriendRepository.kt
- znajomi.rs
- smoke-0.4.5.js
- AppHaptics
- AddSharedViewModel.kt
- BarcodeGenerator.kt
- environment
- environment
- JsBarcode.all.min.js
- zalaczniki.rs
- zaproszenia.rs
- stripSymbologyPrefix
- SharedScreen.kt
- FriendsTest
- ApkInstaller.kt
- KaucBottomBar.kt
- md.test.js
- ArchiveViewModel.kt
- Voucher
- admin/admin.js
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
- StatsScreen.kt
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
- AvatarStore.kt
- smoke-0.3.js
- smoke-0.4.js
- KaucApi.kt
- 2. Komponenty (components/)
- DownloadResult
- Theme.kt
- KaucJuż – strona WWW i mały serwer
- NotificationsTest.kt
- 1. Tokeny (theme/)
- AuthInterceptor
- TrainingMetadata
- formatGrosze
- KaucJuż – kontrakt API, zmiany w wersji 0.3
- KaucDatabase
- smoke-0.5.js
- Wspólny brief dla agentów rysujących w Figmie
- ShareDtos.kt
- kaucjuz-web
- FriendDtos.kt
- ReceivedViewModel.kt
- .format
- Group
- NotificationStore
- Voucher
- VoucherEntity
- Test
- WalletScreen
- NotificationModels.kt
- API 0.5 (zmiany względem 0.4.5)

## God Nodes (most connected - your core abstractions)
1. `App` - 152 edges
2. `Zadanie` - 112 edges
3. `Wynik` - 92 edges
4. `ApiResult` - 78 edges
5. `KaucApi` - 62 edges
6. `VoucherRepository` - 50 edges
7. `Blad` - 47 edges
8. `FakeKaucApi` - 47 edges
9. `safeApiCall()` - 47 edges
10. `SessionStore` - 42 edges

## Surprising Connections (you probably didn't know these)
- `1.2 Cienie (`kaucShadow`, theme/Theme.kt)` --references--> `kaucShadow()`  [INFERRED]
  docs/figma/spec-apka.md → android/app/src/main/java/pl/kaucjuz/app/ui/theme/Theme.kt
- `M2 – Architektura` --references--> `Voucher`  [INFERRED]
  plan_projektu.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/Voucher.kt
- `3.5 Model danych (encje z `plan_projektu.md`)` --references--> `Voucher`  [INFERRED]
  Prezentacje/prezentacja2/wyjasnienie_M2_M3.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/Voucher.kt
- `M2 – Architektura` --references--> `User`  [INFERRED]
  plan_projektu.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/User.kt
- `3.5 Model danych (encje z `plan_projektu.md`)` --references--> `User`  [INFERRED]
  Prezentacje/prezentacja2/wyjasnienie_M2_M3.md → android/app/src/main/java/pl/kaucjuz/app/domain/model/User.kt

## Import Cycles
- None detected.

## Communities (168 total, 57 thin omitted)

### Community 0 - "KaucApi"
Cohesion: 0.13
Nodes (3): NetworkDto, NetworksResponseDto, KaucApi

### Community 1 - "LoginScreen.kt"
Cohesion: 0.07
Nodes (8): PlaceholderScreen(), rememberAppHaptics(), LoginScreen(), ProfileMode, COMPLETE, EDIT, ProfileScreen(), RegisterScreen()

### Community 2 - "admin.rs"
Cohesion: 0.05
Nodes (88): blad_500(), blokada_uzytkownika(), blokuj(), brak_uprawnien(), buduj_ciastko(), CACHE_ZDJECIA_MS, cel_dzialania(), CZAS_TRWANIA_SESJI (+80 more)

### Community 3 - "wspolne.rs"
Cohesion: 0.05
Nodes (45): main(), obsluz(), obsluz_api(), port(), przygotuj(), rozmiar_katalogu(), sprawdz_zdrowie(), blad() (+37 more)

### Community 4 - "ScanScreen.kt"
Cohesion: 0.04
Nodes (12): ScanShutter, GeometriaLogo, KaucJuzLoader(), rysujStrzalke(), zawin(), findActivity(), ScanScreen(), GeometriaLogo (+4 more)

### Community 5 - "smoke-admin.js"
Cohesion: 0.15
Nodes (20): assert, crypto, czekajNaSerwer(), dane64(), DATA_DIR, { DatabaseSync }, fs, krok() (+12 more)

### Community 6 - "demo.js"
Cohesion: 0.10
Nodes (43): anulujPowrot(), anulujSkan(), anulujSuwak(), arkuszBonu(), cofnijSuwak(), cyfry(), dopasuj(), idz() (+35 more)

### Community 7 - "konta.rs"
Cohesion: 0.07
Nodes (47): edytuj_zgloszenie(), logowanie(), stale_czasowo_rowne(), dane_logowania(), dane_profilu(), ja(), logowanie(), MAX_WIEK (+39 more)

### Community 8 - "NotificationsScreen.kt"
Cohesion: 0.04
Nodes (24): KaucCard(), KaucTopBar(), NetworkAvatar(), ArchiveScreen(), DetailRow(), formatUsedAt(), NotificationVisual, FriendsRow() (+16 more)

### Community 9 - "bony.rs"
Cohesion: 0.07
Nodes (35): BonWejscie, BonWiersz, DOZWOLONE_TYPY_KODU, obsluz(), opis_bonu_po_id(), pobierz_bon_pelny(), pobierz_bony(), pole_opcjonalny_tekst() (+27 more)

### Community 10 - "admin_proby.rs"
Cohesion: 0.07
Nodes (43): lista_zgloszen(), param(), pobierz_sieci(), BUFOR_WYMIAROW, czy_liczba_01(), edytuj(), eksport(), lista() (+35 more)

### Community 11 - "ReportViewModel.kt"
Cohesion: 0.10
Nodes (22): formatAttachmentSize(), AttachmentFeedbackBanner(), AttachmentRow(), AttachmentsSection(), ErrorText(), ReportCard(), ReportScreen(), StatusPill() (+14 more)

### Community 12 - "SessionStore"
Cohesion: 0.10
Nodes (4): Session, SessionStore, MainViewModel, UpdateBanner

### Community 13 - "ReportRepository.kt"
Cohesion: 0.08
Nodes (24): AndroidAttachmentSource, RequestBody, asciiAt(), AttachmentInspectionBatch, AttachmentInspectResult, Accepted, Rejected, AttachmentValidationError (+16 more)

### Community 14 - "ReportScreen.kt"
Cohesion: 0.10
Nodes (7): ButtonVariant, Ghost, Primary, Soft, GradientButton(), AddSharedScreen(), SharedVoucherCard()

### Community 15 - "ApiErrorType"
Cohesion: 0.11
Nodes (18): ApiErrorType, ACCOUNT_BLOCKED, ALREADY_ADDED, ALREADY_IN_GROUP, BAD_CREDENTIALS, EMAIL_TAKEN, GROUP_FULL, INVALID_DATA (+10 more)

### Community 16 - "CommunityViewModel"
Cohesion: 0.09
Nodes (14): CommunityEvent, Message, Text, CommunityUiState, CommunityViewModel, Local, InviteDialogError, Message (+6 more)

### Community 17 - "AuthViewModel"
Cohesion: 0.05
Nodes (19): Gender, FEMALE, MALE, OTHER, UNDISCLOSED, AuthEvent, Error, Success (+11 more)

### Community 19 - "ApiResult"
Cohesion: 0.08
Nodes (8): ApiResult, NetworkError, Success, safeApiCall(), ErrorDto, GroupRepository, InviteRepository, toDomain()

### Community 20 - "App"
Cohesion: 0.08
Nodes (14): App, apk(), liczba(), LIMIT_APK_IP, najnowsze(), najnowsze_apk(), obsluz(), regulamin() (+6 more)

### Community 21 - "FriendsViewModel.kt"
Cohesion: 0.13
Nodes (11): FriendPreviewState, Failed, Idle, Loading, Ready, FriendsEvent, Message, Text (+3 more)

### Community 23 - "Zadanie"
Cohesion: 0.14
Nodes (28): ALFABET_KODU, DLUGOSC_KODU, dolacz_do_grupy(), dolacz_uzytkownika(), Grupa, grupa_po_kodzie(), kontekst(), MAX_CZLONKOW (+20 more)

### Community 24 - "admin-proby.js"
Cohesion: 0.18
Nodes (27): idz(), kwotaTekst(), montuj(), nazwaSieci(), odswiezPrzyciski(), odswiezRamki(), odswiezStatus(), otworz() (+19 more)

### Community 25 - "u.js"
Cohesion: 0.18
Nodes (28): formatujKwote(), formatujTermin(), formatujWaznoscLinku(), inicjalizujFullscreen(), czyFullscreen(), zmienStanPrzyciskFullscreen(), mapujFormatJsBarcode(), obliczStatus() (+20 more)

### Community 26 - "Invites05Test.kt"
Cohesion: 0.16
Nodes (3): canInviteMemberAsFriend(), sentInvitesByRecipient(), Invites05Test

### Community 27 - "with"
Cohesion: 0.07
Nodes (29): jobs, obraz, name, runs-on, steps, on, push, workflow_dispatch (+21 more)

### Community 28 - "AuthRepository"
Cohesion: 0.09
Nodes (7): toDomain(), NotificationCenterRepository, NotificationRefreshResult, AuthRepository, SyncLock, User, UserProfile

### Community 29 - "Inject"
Cohesion: 0.06
Nodes (4): SyncScheduler, TrainingPhotoQueue, KaucJuzApp, ScanViewModel

### Community 31 - "NetworkRepository"
Cohesion: 0.05
Nodes (12): NetworkRepository, CodeKind, BARCODE, QR, Network, Routes, UsedResult, VoucherDetailsUiState (+4 more)

### Community 34 - "SettingsScreen.kt"
Cohesion: 0.12
Nodes (4): SettingsRow(), SettingsScreen(), SettingsSwitchRow(), TrainingConsentDialog()

### Community 35 - "WalletViewModel.kt"
Cohesion: 0.17
Nodes (6): last30DaysSums(), VoucherItemUi, WalletSums, WalletUiState, WalletViewModel, SelectionState

### Community 37 - "Friend"
Cohesion: 0.28
Nodes (10): toDomain(), applyNotificationDiff(), NotificationDiffInput, PersistedNotificationState, Report, Friend, ReceivedShare, ReceivedVoucher (+2 more)

### Community 38 - "ArchiveAndUpdateTest"
Cohesion: 0.18
Nodes (3): VoucherArchive, minuteTicker(), ArchiveAndUpdateTest

### Community 39 - "VoucherStatus"
Cohesion: 0.15
Nodes (9): isArchived(), VoucherStatus, ACTIVE, EXPIRED, EXPIRING, USED, calculateVoucherStatus(), daysUntil() (+1 more)

### Community 40 - "NetworkDao"
Cohesion: 0.19
Nodes (4): NetworkDao, NetworkEntity, toDomain(), toEntity()

### Community 41 - "PendingLink"
Cohesion: 0.18
Nodes (13): isAcceptedHost(), parseDeepLink(), parseDeepLinkParts(), PendingLink, AddFriend, AddShared, JoinGroup, mapBarcodeFormat() (+5 more)

### Community 42 - "4. Zmiana AI: własna sieć zamiast LLM"
Cohesion: 0.04
Nodes (46): 1. W skrócie, 2. Gdzie jesteśmy, 3.1 Wynik wymagany, 3.2 Zasada: najpierw klient, 3.3 Warstwy (MVVM), 3.4 Moduły, 3.5 Model danych (encje z `plan_projektu.md`), 3.6 Diagramy UML do przygotowania (3–4) (+38 more)

### Community 43 - "UpdateRepository.kt"
Cohesion: 0.18
Nodes (7): AppRelease, toRelease(), UpdateCheck, Available, Failed, UpToDate, UpdateRepository

### Community 44 - "VoucherRepository.kt"
Cohesion: 0.25
Nodes (10): isOwnedBy(), toDomain(), toEntity(), toSyncDto(), OwnerDto, SyncVoucherItemDto, SyncVouchersRequest, SyncVouchersResponseDto (+2 more)

### Community 45 - "VoucherFormScreen.kt"
Cohesion: 0.08
Nodes (14): CircleIconButton(), StatusBadge(), findActivity(), formatEpochMillis(), InfoRow(), SheetActionRow(), VoucherScreen(), FamilyChip() (+6 more)

### Community 46 - "admin_wydania.rs"
Cohesion: 0.08
Nodes (15): blad_zapisu(), maks_kod(), MAX_APK, MAX_KOD, NAGLOWEK_ZIP, NIE_APK, odbierz(), posprzataj_tymczasowe() (+7 more)

### Community 47 - "ShareDao"
Cohesion: 0.19
Nodes (3): ShareDao, ShareEntity, toEntity()

### Community 48 - "InviteQr.kt"
Cohesion: 0.09
Nodes (5): InviteMethodsPanel(), InviteQrCode(), KaucTextField(), valueStyle(), KaucToastHost()

### Community 49 - "3. Milestone'y"
Cohesion: 0.06
Nodes (29): Funkcje aplikacji, Grupa docelowa, KaucJuż, Logo i wygląd, Problem, Zasada „najpierw klient”, 1. Role w zespole, 2. Wymagania techniczne z założeń projektu – jak je spełniamy (+21 more)

### Community 50 - "AppNavHost.kt"
Cohesion: 0.07
Nodes (18): navEnter(), navExit(), navPopEnter(), navPopExit(), navTween(), route(), routeTab(), Scope (+10 more)

### Community 51 - "NotificationsViewModel.kt"
Cohesion: 0.08
Nodes (25): AppNotification, AppUpdateAvailable, BecameGroupAdmin, GroupMemberJoined, GroupMemberLeft, IncompleteProfile, NewFriend, PendingInvite (+17 more)

### Community 52 - "VersionViewModel.kt"
Cohesion: 0.15
Nodes (12): CheckStatus, CHECKING, FAILED, IDLE, UP_TO_DATE, DownloadError, FAILED, HASH (+4 more)

### Community 53 - "admin-regulamin.js"
Cohesion: 0.20
Nodes (14): bajty(), montuj(), odswiezPodglad(), podgladStarej(), pokaz(), publikuj(), renderHistorii(), zaladuj() (+6 more)

### Community 54 - "ShareRepository"
Cohesion: 0.09
Nodes (15): recipientsOf(), ShareRepository, ShareRecipient, Share, countUniqueActiveSharedVouchers(), groupSharesByVoucher(), SharedVoucherGroupUi, SharedVouchersEvent (+7 more)

### Community 57 - "Blad"
Cohesion: 0.13
Nodes (17): Blad, brak_miejsca(), czytaj_surowe_cialo(), dodaj_zalacznik(), id_ze_sciezki(), LIMIT_NA_DOBE, LIMIT_ZALACZNIKOW_GODZINA, lista() (+9 more)

### Community 58 - "udostepnienia.rs"
Cohesion: 0.17
Nodes (20): BonPelny, dodaj_kopie(), obsluz(), opis_bonu_po_id(), opis_osoby(), pobierz_bon_pelny(), pobierz_odebrane(), pobierz_pub_u() (+12 more)

### Community 59 - "main.js"
Cohesion: 0.13
Nodes (9): dodajPliki(), komunikat(), listaMin, msgZdjecia, odswiezPrzycisk(), pasek, przyciskZdjecia, rysujMiniatury() (+1 more)

### Community 60 - "FriendRepository.kt"
Cohesion: 0.24
Nodes (5): sortFriends(), toFriendInvite(), FriendRepository, normalizeFriendCode(), FriendInvite

### Community 61 - "znajomi.rs"
Cohesion: 0.15
Nodes (19): ALFABET_KODU, DLUGOSC_KODU, dodaj(), dodaj_znajomosc(), lista(), MAX_ZNAJOMYCH, nowe_zaproszenie(), nowy_kod() (+11 more)

### Community 62 - "smoke-0.4.5.js"
Cohesion: 0.16
Nodes (14): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+6 more)

### Community 64 - "AddSharedViewModel.kt"
Cohesion: 0.12
Nodes (11): toDomain(), SharedLinkVoucher, SharePreview, AddSharedError, ALREADY_ADDED, INACTIVE, NOT_FOUND, OFFLINE (+3 more)

### Community 65 - "BarcodeGenerator.kt"
Cohesion: 0.18
Nodes (6): BarcodeGenerator, BarcodeResult, Empty, Error, Loading, Success

### Community 66 - "environment"
Cohesion: 0.12
Nodes (15): ADRES_PUBLICZNY, ANDROID_CERT_SHA256, KLUCZ_DANYCH, MAX_GB, MAX_ZDJEC_DZIENNIE, OWNER_EMAIL, environment, image (+7 more)

### Community 67 - "environment"
Cohesion: 0.12
Nodes (15): ADRES_PUBLICZNY, ANDROID_CERT_SHA256, KLUCZ_DANYCH, MAX_GB, MAX_ZDJEC_DZIENNIE, OWNER_EMAIL, build, environment (+7 more)

### Community 68 - "JsBarcode.all.min.js"
Cohesion: 0.28
Nodes (14): a(), b(), c(), e(), f(), i(), n(), o() (+6 more)

### Community 69 - "zalaczniki.rs"
Cohesion: 0.16
Nodes (17): lista_dla_zgloszen(), lista_dla_zgloszenia(), MAX_ROZMIAR_ZALACZNIKA, MAX_ZALACZNIKOW, odczytaj_plik(), pobierz_wiersz(), rozszerzenie(), sciezka_pliku() (+9 more)

### Community 70 - "zaproszenia.rs"
Cohesion: 0.19
Nodes (17): jest_znajomym(), MAX_CZLONKOW, MAX_WYSLANYCH, MAX_ZNAJOMYCH, obsluz(), pobierz_admina_grupy(), pobierz_uzytkownika(), przyjmij() (+9 more)

### Community 72 - "SharedScreen.kt"
Cohesion: 0.27
Nodes (3): bottomBarContentPadding(), CommunityTile(), SharedScreen()

### Community 73 - "FriendsTest"
Cohesion: 0.12
Nodes (8): ShareAction, FRIEND, LINK, shareActionFor(), ShareViewModel, Local, toggleFriendSelection(), FriendsTest

### Community 74 - "ApkInstaller.kt"
Cohesion: 0.24
Nodes (5): ApkInstaller, InstallStart, FAILED, NEEDS_PERMISSION, STARTED

### Community 75 - "KaucBottomBar.kt"
Cohesion: 0.05
Nodes (9): DissolvingContent(), BottomTab, SETTINGS, SHARED, STATS, WALLET, KaucBottomBar(), NavItem() (+1 more)

### Community 76 - "md.test.js"
Cohesion: 0.15
Nodes (6): assert, ctx, fs, kod, path, vm

### Community 77 - "ArchiveViewModel.kt"
Cohesion: 0.26
Nodes (3): ArchiveItemUi, ArchiveUiState, ArchiveViewModel

### Community 78 - "Voucher"
Cohesion: 0.10
Nodes (24): buildTimeBuckets(), niceScaleMaxGr(), rangeGranularity(), StatBarUi, statDate(), StatGroup, statGroup(), ACTIVE (+16 more)

### Community 79 - "admin/admin.js"
Cohesion: 0.32
Nodes (9): init(), nawiguj(), pokazLogowanie(), pokazPanel(), sprawdzSesje(), ustawJa(), wyloguj(), zaloguj() (+1 more)

### Community 80 - "TrainingPhotoPreferences"
Cohesion: 0.05
Nodes (5): SyncPreferences, TrainingPhotoPreferences, UpdatePreferences, SettingsUiState, SettingsViewModel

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
Cohesion: 0.39
Nodes (5): KaucColors, NetworkColors, parseNetworkColor(), 1.1 Kolory – `KaucColors` (theme/Color.kt), 5. Podsumowanie

### Community 91 - "1. Tokeny"
Cohesion: 0.08
Nodes (24): 1.1 Kolory (HEX), 1.2 Typografia, 1.3 Zaokrąglenia, 1.4 Cienie, 1.5 Odstępy, 1.6 Breakpointy, 1.7 Ikony, 1.8 Logo i obrazy (+16 more)

### Community 92 - "Stan pliku Figma „KaucJuz UI” – etap 1 (fundamenty i komponenty apki)"
Cohesion: 0.08
Nodes (23): 0.4.0 – udostępnianie kilku bonów naraz, Etap 0.4.0 – nowości (strona „Apka – ekrany”, 2:3), Etap 2a – Ekrany 1–6 apki (strona „Apka – ekrany”, 2:3), Etap 2b – Ekrany 7–12 apki (strona „Apka – ekrany”, 2:3), Etap 2c – Ekrany 13–18 apki (strona „Apka – ekrany”, 2:3), Etap 3a – Strona www, część 1 (strony „Strona – komponenty” 2:4 i „Strona – widoki” 2:5), Etap 3b – Strona www, część 2 (strona „Strona – widoki”, 2:5), Etap 3c – Panel admina (strona „Panel admina”, 2:6) (+15 more)

### Community 93 - "StatsScreen.kt"
Cohesion: 0.08
Nodes (6): BirthDateField(), SelectableDates, GenderChoice(), labelRes(), ProfileFields(), Money

### Community 94 - "AppNotification"
Cohesion: 0.14
Nodes (12): ReportReply, ReportStatusChanged, ReportStatus, ACCEPTED, DONE, REJECTED, SENT, ReportType (+4 more)

### Community 95 - "ReportAttachmentsTest.kt"
Cohesion: 0.11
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
Cohesion: 0.21
Nodes (5): AttachmentSource, ReportRepository, ReportAttachmentsTest, FakeAttachmentSource, UploadedCall

### Community 117 - "GroupResponseDto"
Cohesion: 0.17
Nodes (9): GroupDto, GroupInviteDto, GroupMemberDto, GroupNameRequest, GroupPreviewResponseDto, GroupResponseDto, InviteResponseDto, JoinGroupRequest (+1 more)

### Community 122 - "3. Ekrany (screens/)"
Cohesion: 0.10
Nodes (20): 3.10 Grupa rodzinna (screens/shared/GroupScreen.kt), 3.11 Znajomi (screens/shared/FriendsScreen.kt), 3.12 Udostępnione bony – lista linków (screens/shared/SharedVouchersScreen.kt), 3.13 Dodanie bonu od znajomego z linku (screens/addshared/AddSharedScreen.kt), 3.14 Archiwum (screens/archive/ArchiveScreen.kt), 3.15 Statystyki (screens/stats/StatsScreen.kt), 3.16 Profil – uzupełnienie i edycja (screens/profile/ProfileScreen.kt, ProfileFields.kt), 3.17 Ustawienia (screens/settings/SettingsScreen.kt) (+12 more)

### Community 124 - "smoke-0.3.js"
Cohesion: 0.16
Nodes (15): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+7 more)

### Community 125 - "smoke-0.4.js"
Cohesion: 0.16
Nodes (14): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+6 more)

### Community 126 - "KaucApi.kt"
Cohesion: 0.17
Nodes (8): toDto(), AuthResponseDto, DeleteAccountRequest, LoginRequest, MeResponseDto, ProfileDto, RegisterRequest, UserDto

### Community 127 - "2. Komponenty (components/)"
Cohesion: 0.13
Nodes (15): 2.10 StartupGate (StartupGate.kt) – ekran startowy, 2.11 KaucToastHost (KaucToastHost.kt) – komunikat (toast/snackbar), 2.12 StatBar (w screens/stats/StatsScreen.kt) – pasek kwoty (używany tylko na Statystykach), 2.13 Pozostałe elementy wspólne, 2.14 PlaceholderScreen (components/PlaceholderScreen.kt), 2.1 CircleIconButton (CircleIconButton.kt), 2.2 GradientButton (GradientButton.kt) – trzy warianty + stan wyłączony/ładowania, 2.3 KaucCard (KaucCard.kt) (+7 more)

### Community 128 - "DownloadResult"
Cohesion: 0.33
Nodes (4): DownloadResult, Done, Failed, HashMismatch

### Community 130 - "KaucJuż – strona WWW i mały serwer"
Cohesion: 0.14
Nodes (13): Budowanie lokalne, Cloudflare Tunnel (cloudflared), Dane, Jak powstaje obraz, Jednorazowa konfiguracja GHCR, KaucJuż – strona WWW i mały serwer, Migracja ze starego wolumenu, Podgląd lokalny bez Dockera (+5 more)

### Community 131 - "NotificationsTest.kt"
Cohesion: 0.20
Nodes (10): buildNotificationList(), expiringVoucherNotificationId(), inviteNotificationId(), mergeLiveTimestamps(), updateNotificationId(), DirectInvitesResponseDto, InvitePersonDto, ReceivedInviteDto (+2 more)

### Community 132 - "1. Tokeny (theme/)"
Cohesion: 0.17
Nodes (11): 1.2 Cienie (`kaucShadow`, theme/Theme.kt), 1.3 Typografia (theme/Type.kt) – rodzina **Lato**, 1.4 Zaokrąglenia (theme/Shape.kt), 1.5 Odstępy i wymiary typowe, 1. Tokeny (theme/), 4.1 Dolny pasek – zakładki (BottomTab), 4.2 Przejścia ekranów, 4.3 Mapa przepływów (+3 more)

### Community 135 - "formatGrosze"
Cohesion: 0.31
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

### Community 142 - "ShareDtos.kt"
Cohesion: 0.29
Nodes (9): AddSharedVoucherRequest, AddSharedVoucherResponseDto, CreateShareRequest, CreateShareResponseDto, PublicNetworkDto, PublicShareResponseDto, PublicVoucherDto, ShareDto (+1 more)

### Community 145 - "FriendDtos.kt"
Cohesion: 0.24
Nodes (9): AddFriendRequest, AddFriendResponseDto, FriendDto, FriendPreviewResponseDto, FriendsResponseDto, PersonDto, ReceivedShareDto, ReceivedSharesResponseDto (+1 more)

### Community 146 - "ReceivedViewModel.kt"
Cohesion: 0.22
Nodes (6): ReceivedEvent, Message, Text, ReceivedUiState, ReceivedViewModel, Local

### Community 150 - ".format"
Cohesion: 0.23
Nodes (8): ChartWithScale(), cleanBarLabel(), DetailCard(), formatScaleZl(), SectionTitle(), StatsScreen(), timeBarDimensions(), VBar()

### Community 151 - "Group"
Cohesion: 0.28
Nodes (11): toDomain(), Group, GroupInvite, GroupInvitePreview, GroupMember, invitableFriendsForGroup(), GroupCard(), GroupScreen() (+3 more)

### Community 158 - "WalletScreen"
Cohesion: 0.44
Nodes (6): FilterPill(), NotificationsBellButton(), StatCard(), VoucherRow(), WalletHero(), WalletScreen()

### Community 159 - "NotificationModels.kt"
Cohesion: 0.14
Nodes (18): toSnapshot(), FriendSnapshot, GroupMemberSnapshot, GroupSnapshot, PersistedNotification, PersistedNotificationKind, GROUP_BECAME_ADMIN, GROUP_MEMBER_JOINED (+10 more)

### Community 161 - "API 0.5 (zmiany względem 0.4.5)"
Cohesion: 0.25
Nodes (7): API 0.5 (zmiany względem 0.4.5), Kod grupy: jednorazowy, Kod znajomego: stały, Otrzymane udostępnienia, Usunięcie jednego bonu z udostępnienia, Zaproszenia w aplikacji (nowe), Załączniki do zgłoszeń (nowe)

## Knowledge Gaps
- **119 isolated node(s):** `kaucjuz-web`, `Pending`, `Uploaded`, `Uploading`, `Network` (+114 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 936 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **57 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `Voucher` connect `Voucher` to `VoucherRepository`, `NotificationsTest.kt`, `WalletViewModel.kt`, `ArchiveAndUpdateTest`, `VoucherStatus`, `NotificationsScreen.kt`, `FriendsTest`, `4. Zmiana AI: własna sieć zamiast LLM`, `VoucherRepository.kt`, `ArchiveViewModel.kt`, `Voucher`, `3. Milestone'y`, `ShareRepository`, `Invites05Test.kt`, `NetworkRepository`?**
  _High betweenness centrality (0.053) - this node is a cross-community bridge._
- **Are the 97 inferred relationships involving `Zadanie` (e.g. with `blokada_uzytkownika()` and `czy_secure()`) actually correct?**
  _`Zadanie` has 97 INFERRED edges - model-reasoned connections that need verification._
- **What connects `kaucjuz-web`, `Pending`, `Uploaded` to the rest of the system?**
  _119 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `KaucApi` be split into smaller, more focused modules?**
  _Cohesion score 0.12698412698412698 - nodes in this community are weakly interconnected._
- **Why does `VoucherRepository` connect `VoucherRepository` to `KaucApi`, `AddSharedViewModel.kt`, `WalletViewModel.kt`, `TrainingPhotoWorker.kt`, `KaucDatabase`, `FriendsTest`, `SessionStore`, `ArchiveViewModel.kt`, `Voucher`, `TrainingPhotoPreferences`, `VoucherDao`, `ApiResult`, `ReceivedViewModel.kt`, `ShareRepository`, `Invites05Test.kt`, `AuthRepository`, `Inject`, `NetworkRepository`?**
  _High betweenness centrality (0.050) - this node is a cross-community bridge._
- **Are the 90 inferred relationships involving `Wynik` (e.g. with `blokada_uzytkownika()` and `do_prob()`) actually correct?**
  _`Wynik` has 90 INFERRED edges - model-reasoned connections that need verification._
- **Should `LoginScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.07270865335381464 - nodes in this community are weakly interconnected._