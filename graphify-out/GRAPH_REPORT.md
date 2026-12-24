# Graph Report - KaucJuz  (2026-12-24)

## Corpus Check
- 245 files · ~276,166 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 91 file(s) not represented in the graph (top: .xml 29, .typ 20, .ttf 12)

## Summary
- 3809 nodes · 10410 edges · 213 communities (118 shown, 95 thin omitted)
- Extraction: 95% EXTRACTED · 5% INFERRED · 0% AMBIGUOUS · INFERRED: 491 edges (avg confidence: 0.7)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `297e05a5`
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
- db.rs
- admin_proby.rs
- ReportViewModel.kt
- SessionStore
- ReportRepository.kt
- FriendsScreen
- ApiErrorType
- admin.rs
- AuthViewModel
- VoucherDao
- KaucApi
- trenuj.py
- FriendsViewModel
- MainActivity.kt
- grupy.rs
- admin-proby.js
- u.js
- Invites05Test.kt
- with
- FriendRepository
- Friend
- KJ
- VoucherFormViewModel.kt
- ArchiveScreen
- VoucherRepository
- cechy.py
- WalletViewModel.kt
- TrainingPhotoWorker.kt
- smoke-0.7.js
- ArchiveAndUpdateTest.kt
- localdate
- NetworkDao
- CommunityViewModel.kt
- 4. Zmiana AI: własna sieć zamiast LLM
- ScanScreen.kt
- VoucherDto
- VoucherScreen.kt
- admin_wydania.rs
- ShareDao
- dispatchers
- 3. Milestone'y
- AppNavHost.kt
- NotificationsTest.kt
- UpdateRepository.kt
- admin-regulamin.js
- CommunityViewModel
- KaucDatabase
- Blad
- udostepnienia.rs
- main.js
- OcrLine
- Gender
- smoke-0.4.5.js
- Haptics.kt
- AddSharedViewModel.kt
- stripSymbologyPrefix
- environment
- environment
- JsBarcode.all.min.js
- ShareRepository
- znajomi.rs
- uprosc
- StatsScreen.kt
- Routes
- PhotoScans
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
- KaucApi
- 3. Ekrany (screens/)
- WalletScreen.kt
- smoke-0.3.js
- smoke-0.4.js
- AuthDtos.kt
- 2. Komponenty (components/)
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
- PackageCounts
- ApiResult
- VoucherViewModel.kt
- AvatarStore.kt
- wzorzec
- VoucherLayoutTest.kt
- Test
- VoucherFeaturesTest.kt
- zloz
- PersistedNotificationState
- CodeKind
- API 0.5 (zmiany względem 0.4.5)
- VoucherEntity
- NetworksResponseDto
- DirectInvitesResponseDto
- scanBarcodes
- 1. Tokeny (theme/)
- Kind
- RemoteState

## God Nodes (most connected - your core abstractions)
1. `App` - 152 edges
2. `Zadanie` - 112 edges
3. `Wynik` - 92 edges
4. `ApiResult` - 78 edges
5. `Box` - 66 edges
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
- `1.2 Cienie (`kaucShadow`, theme/Theme.kt)` --references--> `kaucShadow()`  [INFERRED]
  docs/figma/spec-apka.md → android/app/src/main/java/pl/kaucjuz/app/ui/theme/Theme.kt
- `1.1 Kolory – `KaucColors` (theme/Color.kt)` --references--> `toScheme()`  [INFERRED]
  docs/figma/spec-apka.md → android/app/src/main/java/pl/kaucjuz/app/ui/theme/Theme.kt
- `Jak to działa` --references--> `VoucherFeaturesTest`  [INFERRED]
  ml/README.md → android/app/src/test/java/pl/kaucjuz/app/VoucherFeaturesTest.kt

## Import Cycles
- None detected.

## Communities (213 total, 95 thin omitted)

### Community 0 - "AuthRepository"
Cohesion: 0.06
Nodes (4): AuthRepository, SyncLock, SyncScheduler, KaucJuzApp

### Community 2 - "App"
Cohesion: 0.08
Nodes (73): blad_500(), do_prob(), dodaj_siec(), edytuj_siec(), edytuj_zgloszenie(), id_sieci(), katalogi_dni(), lista_zdjec() (+65 more)

### Community 3 - "wspolne.rs"
Cohesion: 0.05
Nodes (43): main(), obsluz(), obsluz_api(), port(), przygotuj(), rozmiar_katalogu(), sprawdz_zdrowie(), blad() (+35 more)

### Community 4 - "ReportScreen.kt"
Cohesion: 0.09
Nodes (15): formatAttachmentSize(), ButtonVariant, Ghost, Primary, Soft, GradientButton(), AttachmentFeedbackBanner(), AttachmentRow() (+7 more)

### Community 5 - "smoke-admin.js"
Cohesion: 0.15
Nodes (20): assert, crypto, czekajNaSerwer(), dane64(), DATA_DIR, { DatabaseSync }, fs, krok() (+12 more)

### Community 6 - "demo.js"
Cohesion: 0.10
Nodes (43): anulujPowrot(), anulujSkan(), anulujSuwak(), arkuszBonu(), cofnijSuwak(), cyfry(), dopasuj(), idz() (+35 more)

### Community 7 - "konta.rs"
Cohesion: 0.07
Nodes (38): dane_logowania(), dane_profilu(), ja(), logowanie(), MAX_WIEK, MIN_WIEK, nowa_sesja(), obsluz() (+30 more)

### Community 8 - "NotificationCenterRepository"
Cohesion: 0.11
Nodes (7): NotificationCenterRepository, NotificationsEvent, Message, Text, NotificationsUiState, NotificationsViewModel, LocalState

### Community 9 - "db.rs"
Cohesion: 0.15
Nodes (18): podbij_wersje_sieci(), wersja_sieci(), aktualna_wersja(), dodaj_kolumne(), MIGRACJA_2, MIGRACJA_3, MIGRACJA_4, MIGRACJA_5 (+10 more)

### Community 10 - "admin_proby.rs"
Cohesion: 0.06
Nodes (35): BUFOR_WYMIAROW, czy_liczba_01(), LICZNIKI, MAX_RAMEK, MAX_ZDJEC_W_ZIP, parsuj_json(), POLA, poprawna_siec() (+27 more)

### Community 11 - "ReportViewModel.kt"
Cohesion: 0.17
Nodes (12): AttachmentFeedbackUi, AttachmentUploadState, Failed, Pending, Uploaded, Uploading, ReportAttachmentItem, ReportError (+4 more)

### Community 13 - "ReportRepository.kt"
Cohesion: 0.08
Nodes (24): AndroidAttachmentSource, asciiAt(), AttachmentInspectionBatch, AttachmentInspectResult, Accepted, Rejected, AttachmentSource, AttachmentValidationError (+16 more)

### Community 14 - "FriendsScreen"
Cohesion: 0.14
Nodes (14): normalizeFriendCode(), InviteMethodsPanel(), InviteQrCode(), AddFriendDialog(), friendInitial(), FriendRow(), FriendsScreen(), InviteCard() (+6 more)

### Community 15 - "ApiErrorType"
Cohesion: 0.08
Nodes (19): ApiErrorType, ACCOUNT_BLOCKED, ALREADY_ADDED, ALREADY_IN_GROUP, BAD_CREDENTIALS, EMAIL_TAKEN, GROUP_FULL, INVALID_DATA (+11 more)

### Community 16 - "admin.rs"
Cohesion: 0.06
Nodes (46): blokada_uzytkownika(), blokuj(), brak_uprawnien(), buduj_ciastko(), CACHE_ZDJECIA_MS, cel_dzialania(), CZAS_TRWANIA_SESJI, czy_secure() (+38 more)

### Community 17 - "AuthViewModel"
Cohesion: 0.13
Nodes (4): AuthEvent, Error, Success, AuthViewModel

### Community 20 - "trenuj.py"
Cohesion: 0.09
Nodes (12): cv(), _czesc(), dane(), Eksport, eksport(), maska(), ocena(), odpornosc() (+4 more)

### Community 21 - "FriendsViewModel"
Cohesion: 0.11
Nodes (11): FriendPreviewState, Failed, Idle, Loading, Ready, FriendsEvent, Message, Text (+3 more)

### Community 23 - "grupy.rs"
Cohesion: 0.16
Nodes (27): ALFABET_KODU, DLUGOSC_KODU, dolacz_do_grupy(), dolacz_uzytkownika(), Grupa, grupa_po_kodzie(), kontekst(), MAX_CZLONKOW (+19 more)

### Community 24 - "admin-proby.js"
Cohesion: 0.16
Nodes (31): idz(), kwotaTekst(), montuj(), nazwaSieci(), odswiezPrzyciski(), odswiezRamki(), odswiezRazem(), odswiezStatus() (+23 more)

### Community 25 - "u.js"
Cohesion: 0.18
Nodes (28): formatujKwote(), formatujTermin(), formatujWaznoscLinku(), inicjalizujFullscreen(), czyFullscreen(), zmienStanPrzyciskFullscreen(), mapujFormatJsBarcode(), obliczStatus() (+20 more)

### Community 26 - "Invites05Test.kt"
Cohesion: 0.12
Nodes (10): isAcceptedHost(), parseDeepLink(), parseDeepLinkParts(), PendingLink, AddFriend, AddShared, JoinGroup, canInviteMemberAsFriend() (+2 more)

### Community 27 - "with"
Cohesion: 0.07
Nodes (29): jobs, obraz, name, runs-on, steps, on, push, workflow_dispatch (+21 more)

### Community 28 - "FriendRepository"
Cohesion: 0.16
Nodes (6): ShareAction, FRIEND, LINK, shareActionFor(), toggleFriendSelection(), FriendsTest

### Community 29 - "Friend"
Cohesion: 0.35
Nodes (5): applyNotificationDiff(), NotificationDiffInput, Report, Friend, NotificationsTest

### Community 32 - "ArchiveScreen"
Cohesion: 0.15
Nodes (10): AddSharedScreen(), SharedVoucherCard(), ArchiveScreen(), DetailRow(), formatUsedAt(), MultiVoucherRevokeDialog(), RevokeTarget, SharedVoucherCard() (+2 more)

### Community 33 - "VoucherRepository"
Cohesion: 0.12
Nodes (5): shouldResetForGroupChange(), VoucherRepository, ArchiveItemUi, ArchiveUiState, ArchiveViewModel

### Community 34 - "cechy.py"
Cohesion: 0.22
Nodes (10): cechy(), dni(), kotwica(), liczbowe(), norm(), pole_linii(), pole_naglowka(), szary() (+2 more)

### Community 35 - "WalletViewModel.kt"
Cohesion: 0.16
Nodes (6): last30DaysSums(), VoucherItemUi, WalletSums, WalletUiState, WalletViewModel, SelectionState

### Community 36 - "TrainingPhotoWorker.kt"
Cohesion: 0.08
Nodes (4): AuthInterceptor, SyncWorker, TrainingPhotoWorker, NetworkModule

### Community 37 - "smoke-0.7.js"
Cohesion: 0.16
Nodes (19): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+11 more)

### Community 39 - "localdate"
Cohesion: 0.17
Nodes (10): isArchived(), VoucherStatus, ACTIVE, EXPIRED, EXPIRING, USED, calculateVoucherStatus(), Dates (+2 more)

### Community 40 - "NetworkDao"
Cohesion: 0.19
Nodes (4): NetworkDao, NetworkEntity, toDomain(), toEntity()

### Community 41 - "CommunityViewModel.kt"
Cohesion: 0.09
Nodes (6): MainViewModel, UpdateBanner, SettingsUiState, SettingsViewModel, ShareViewModel, Local

### Community 42 - "4. Zmiana AI: własna sieć zamiast LLM"
Cohesion: 0.04
Nodes (46): 1. W skrócie, 2. Gdzie jesteśmy, 3.1 Wynik wymagany, 3.2 Zasada: najpierw klient, 3.3 Warstwy (MVVM), 3.4 Moduły, 3.5 Model danych (encje z `plan_projektu.md`), 3.6 Diagramy UML do przygotowania (3–4) (+38 more)

### Community 43 - "ScanScreen.kt"
Cohesion: 0.03
Nodes (14): DissolvingContent(), GeometriaLogo, KaucJuzLoader(), rysujStrzalke(), zawin(), rememberAppHaptics(), findActivity(), ScanScreen() (+6 more)

### Community 44 - "VoucherDto"
Cohesion: 0.24
Nodes (10): isOwnedBy(), toDomain(), toEntity(), toSyncDto(), OwnerDto, SyncVoucherItemDto, SyncVouchersRequest, SyncVouchersResponseDto (+2 more)

### Community 45 - "VoucherScreen.kt"
Cohesion: 0.06
Nodes (15): CircleIconButton(), NetworkAvatar(), findActivity(), formatEpochMillis(), InfoRow(), SheetActionRow(), VoucherScreen(), FamilyChip() (+7 more)

### Community 46 - "admin_wydania.rs"
Cohesion: 0.06
Nodes (29): blad_zapisu(), jedno(), maks_kod(), MAX_APK, MAX_KOD, NAGLOWEK_ZIP, NIE_APK, odbierz() (+21 more)

### Community 47 - "ShareDao"
Cohesion: 0.19
Nodes (3): ShareDao, ShareEntity, toEntity()

### Community 48 - "dispatchers"
Cohesion: 0.18
Nodes (6): BarcodeGenerator, BarcodeResult, Empty, Error, Loading, Success

### Community 49 - "3. Milestone'y"
Cohesion: 0.06
Nodes (29): Funkcje aplikacji, Grupa docelowa, KaucJuż, Logo i wygląd, Problem, Zasada „najpierw klient”, 1. Role w zespole, 2. Wymagania techniczne z założeń projektu – jak je spełniamy (+21 more)

### Community 50 - "AppNavHost.kt"
Cohesion: 0.06
Nodes (15): KaucToastHost(), navEnter(), navExit(), navPopEnter(), navPopExit(), navTween(), route(), routeTab() (+7 more)

### Community 51 - "NotificationsTest.kt"
Cohesion: 0.28
Nodes (8): NotificationRefreshResult, buildNotificationList(), expiringVoucherNotificationId(), inviteNotificationId(), mergeLiveTimestamps(), updateNotificationId(), AppRelease, User

### Community 52 - "UpdateRepository.kt"
Cohesion: 0.07
Nodes (22): DownloadResult, Done, Failed, HashMismatch, toRelease(), UpdateCheck, Available, Failed (+14 more)

### Community 53 - "admin-regulamin.js"
Cohesion: 0.20
Nodes (14): bajty(), montuj(), odswiezPodglad(), podgladStarej(), pokaz(), publikuj(), renderHistorii(), zaladuj() (+6 more)

### Community 54 - "CommunityViewModel"
Cohesion: 0.08
Nodes (14): CommunityEvent, Message, Text, CommunityUiState, CommunityViewModel, Local, InviteDialogError, Message (+6 more)

### Community 57 - "Blad"
Cohesion: 0.07
Nodes (35): Blad, lista_dla_zgloszen(), lista_dla_zgloszenia(), MAX_ROZMIAR_ZALACZNIKA, MAX_ZALACZNIKOW, odczytaj_plik(), pobierz_wiersz(), rozszerzenie() (+27 more)

### Community 58 - "udostepnienia.rs"
Cohesion: 0.06
Nodes (34): BonWejscie, BonWiersz, DOZWOLONE_TYPY_KODU, opis_bonu_po_id(), pobierz_bon_pelny(), pole_opcjonalny_tekst(), REGEX_UUID_V4, synchronizuj_bony() (+26 more)

### Community 59 - "main.js"
Cohesion: 0.13
Nodes (9): dodajPliki(), komunikat(), listaMin, msgZdjecia, odswiezPrzycisk(), pasek, przyciskZdjecia, rysujMiniatury() (+1 more)

### Community 60 - "OcrLine"
Cohesion: 0.17
Nodes (8): GrayImage, OcrLine, VoucherFeatures, Rules, VoucherInput, VoucherText, PackageLine, Parsed

### Community 61 - "Gender"
Cohesion: 0.17
Nodes (9): toDomain(), Gender, FEMALE, MALE, OTHER, UNDISCLOSED, UserProfile, AuthUiState (+1 more)

### Community 62 - "smoke-0.4.5.js"
Cohesion: 0.16
Nodes (14): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+6 more)

### Community 64 - "AddSharedViewModel.kt"
Cohesion: 0.17
Nodes (8): AddSharedError, ALREADY_ADDED, INACTIVE, NOT_FOUND, OFFLINE, OTHER, AddSharedUiState, AddSharedViewModel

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
Cohesion: 0.09
Nodes (17): recipientsOf(), ShareRepository, ShareRecipient, Network, Share, ProfileUiState, countUniqueActiveSharedVouchers(), groupSharesByVoucher() (+9 more)

### Community 70 - "znajomi.rs"
Cohesion: 0.08
Nodes (31): teraz_ms(), jest_znajomym(), lista(), MAX_CZLONKOW, MAX_WYSLANYCH, MAX_ZNAJOMYCH, obsluz(), pobierz_admina_grupy() (+23 more)

### Community 71 - "uprosc"
Cohesion: 0.21
Nodes (9): data(), kwota(), _miesiac(), uprosc(), znaki(), etykiety(), przygotuj(), urozmaic() (+1 more)

### Community 72 - "StatsScreen.kt"
Cohesion: 0.05
Nodes (38): Box, KaucCard(), KaucTopBar(), PlaceholderScreen(), EmptyNotificationsCard(), formatNotificationTime(), MarkAllReadButton(), NotificationCard() (+30 more)

### Community 75 - "KaucBottomBar.kt"
Cohesion: 0.05
Nodes (12): bottomBarContentPadding(), BottomTab, SETTINGS, SHARED, STATS, WALLET, KaucBottomBar(), NavItem() (+4 more)

### Community 76 - "md.test.js"
Cohesion: 0.15
Nodes (6): assert, ctx, fs, kod, path, vm

### Community 77 - "file"
Cohesion: 0.24
Nodes (5): ApkInstaller, InstallStart, FAILED, NEEDS_PERMISSION, STARTED

### Community 78 - "StatsViewModel.kt"
Cohesion: 0.07
Nodes (30): Voucher, buildTimeBuckets(), niceScaleMaxGr(), PackageStats, packageStats(), rangeGranularity(), shopOf(), StatBarUi (+22 more)

### Community 79 - "admin.js"
Cohesion: 0.32
Nodes (9): init(), nawiguj(), pokazLogowanie(), pokazPanel(), sprawdzSesje(), ustawJa(), wyloguj(), zaloguj() (+1 more)

### Community 80 - "TrainingPhotoPreferences"
Cohesion: 0.06
Nodes (5): SyncPreferences, NotificationStore, TrainingPhotoPreferences, UpdatePreferences, TrainingConsentTest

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

### Community 87 - "FakeKaucApi"
Cohesion: 0.14
Nodes (3): BasicResponseDto, RequestBody, FakeKaucApi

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

### Community 93 - "ProfileFields.kt"
Cohesion: 0.06
Nodes (12): KaucTextField(), valueStyle(), LoginScreen(), BirthDateField(), SelectableDates, GenderChoice(), labelRes(), ProfileFields() (+4 more)

### Community 94 - "AppNotification"
Cohesion: 0.09
Nodes (22): AppNotification, AppUpdateAvailable, BecameGroupAdmin, GroupMemberJoined, GroupMemberLeft, IncompleteProfile, NewFriend, PendingInvite (+14 more)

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
Cohesion: 0.15
Nodes (5): ReportRepository, ReportViewModel, ReportAttachmentsTest, FakeAttachmentSource, UploadedCall

### Community 117 - "KaucApi"
Cohesion: 0.12
Nodes (9): GroupDto, GroupInviteDto, GroupMemberDto, GroupNameRequest, GroupPreviewResponseDto, GroupResponseDto, InviteResponseDto, JoinGroupRequest (+1 more)

### Community 122 - "3. Ekrany (screens/)"
Cohesion: 0.10
Nodes (20): 3.10 Grupa rodzinna (screens/shared/GroupScreen.kt), 3.11 Znajomi (screens/shared/FriendsScreen.kt), 3.12 Udostępnione bony – lista linków (screens/shared/SharedVouchersScreen.kt), 3.13 Dodanie bonu od znajomego z linku (screens/addshared/AddSharedScreen.kt), 3.14 Archiwum (screens/archive/ArchiveScreen.kt), 3.15 Statystyki (screens/stats/StatsScreen.kt), 3.16 Profil – uzupełnienie i edycja (screens/profile/ProfileScreen.kt, ProfileFields.kt), 3.17 Ustawienia (screens/settings/SettingsScreen.kt) (+12 more)

### Community 123 - "WalletScreen.kt"
Cohesion: 0.12
Nodes (7): StatusBadge(), FilterPill(), NotificationsBellButton(), StatCard(), VoucherRow(), WalletHero(), WalletScreen()

### Community 124 - "smoke-0.3.js"
Cohesion: 0.16
Nodes (15): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+7 more)

### Community 125 - "smoke-0.4.js"
Cohesion: 0.16
Nodes (14): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+6 more)

### Community 126 - "AuthDtos.kt"
Cohesion: 0.19
Nodes (8): toDto(), AuthResponseDto, DeleteAccountRequest, LoginRequest, MeResponseDto, ProfileDto, RegisterRequest, UserDto

### Community 127 - "2. Komponenty (components/)"
Cohesion: 0.13
Nodes (15): 2.10 StartupGate (StartupGate.kt) – ekran startowy, 2.11 KaucToastHost (KaucToastHost.kt) – komunikat (toast/snackbar), 2.12 StatBar (w screens/stats/StatsScreen.kt) – pasek kwoty (używany tylko na Statystykach), 2.13 Pozostałe elementy wspólne, 2.14 PlaceholderScreen (components/PlaceholderScreen.kt), 2.1 CircleIconButton (CircleIconButton.kt), 2.2 GradientButton (GradientButton.kt) – trzy warianty + stan wyłączony/ładowania, 2.3 KaucCard (KaucCard.kt) (+7 more)

### Community 129 - "ProfileViewModel.kt"
Cohesion: 0.13
Nodes (7): ProfileEvent, FormInvalid, NetworkError, Saved, ServerError, TooYoung, ProfileViewModel

### Community 130 - "KaucJuż – strona WWW i mały serwer"
Cohesion: 0.14
Nodes (13): Budowanie lokalne, Cloudflare Tunnel (cloudflared), Dane, Jak powstaje obraz, Jednorazowa konfiguracja GHCR, KaucJuż – strona WWW i mały serwer, Migracja ze starego wolumenu, Podgląd lokalny bez Dockera (+5 more)

### Community 132 - "1. Tokeny (theme/)"
Cohesion: 0.29
Nodes (6): 4.1 Dolny pasek – zakładki (BottomTab), 4.2 Przejścia ekranów, 4.3 Mapa przepływów, 4.4 Lista tras (ekranów) – do ułożenia w Figmie, 4. Nawigacja (navigation/), Specyfikacja wyglądu aplikacji KaucJuż – do odtworzenia w Figmie

### Community 134 - "TrainingPhotoQueue.kt"
Cohesion: 0.12
Nodes (5): FieldBox, VoucherLayout, TrainingMetadata, TrainingPhotoQueue, StagedPhoto

### Community 135 - "formatGrosze"
Cohesion: 0.31
Nodes (3): formatGrosze(), parseKwotaDoGroszy(), MoneyTest

### Community 136 - "KaucJuż – kontrakt API, zmiany w wersji 0.3"
Cohesion: 0.17
Nodes (11): KaucJuż – kontrakt API, zmiany w wersji 0.3, Migracja `user_version = 7`, Migracja `user_version = 8`, Panel admina (0.3), Rangi, Regulamin, Wersje aplikacji (aktualizacje), Wysyłanie bonu znajomemu (+3 more)

### Community 138 - "smoke-0.5.js"
Cohesion: 0.14
Nodes (19): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, http, krok() (+11 more)

### Community 139 - "Wspólny brief dla agentów rysujących w Figmie"
Cohesion: 0.40
Nodes (4): Raport końcowy (krótki), Wspólny brief dla agentów rysujących w Figmie, Zasady techniczne (obowiązkowe), Źródła prawdy (czytaj, nie zmieniaj)

### Community 142 - "KaucApi.kt"
Cohesion: 0.25
Nodes (9): AddSharedVoucherRequest, AddSharedVoucherResponseDto, CreateShareRequest, CreateShareResponseDto, PublicNetworkDto, PublicShareResponseDto, PublicVoucherDto, ShareDto (+1 more)

### Community 145 - "FriendDtos.kt"
Cohesion: 0.26
Nodes (9): AddFriendRequest, AddFriendResponseDto, FriendDto, FriendPreviewResponseDto, FriendsResponseDto, PersonDto, ReceivedShareDto, ReceivedSharesResponseDto (+1 more)

### Community 146 - "ReceivedViewModel.kt"
Cohesion: 0.12
Nodes (14): sortFriends(), toDomain(), toFriendInvite(), FriendRepository, FriendInvite, ReceivedShare, ReceivedVoucher, filterVisibleReceivedShares() (+6 more)

### Community 149 - "PackageCounts"
Cohesion: 0.11
Nodes (14): PhotoScan, PackageCounts, RecognizedVoucher, VoucherField, ADDRESS, AMOUNT, EXPIRY, ISSUE_DATE (+6 more)

### Community 151 - "ApiResult"
Cohesion: 0.09
Nodes (13): toDomain(), ApiResult, NetworkError, Success, safeApiCall(), GroupRepository, InviteRepository, toDomain() (+5 more)

### Community 152 - "VoucherViewModel.kt"
Cohesion: 0.10
Nodes (4): NetworkRepository, UsedResult, VoucherDetailsUiState, VoucherViewModel

### Community 154 - "wzorzec"
Cohesion: 0.18
Nodes (7): adres(), _cyfry(), dodatki(), opakowania(), placowka(), zlicz(), wzorzec()

### Community 157 - "VoucherFeaturesTest.kt"
Cohesion: 0.12
Nodes (7): VoucherFeaturesTest, Czas odczytu i obróbka zdjęcia, Jak to działa, Rozpoznawanie bonów: nauka sieci, Uruchomienie, Wyniki, paczka 1 (46 zdjęć po odrzuceniu 3 duplikatów i bonu w euro), Wyniki, paczka 2 (50 zdjęć po odrzuceniu 3 duplikatów i bonu w euro)

### Community 158 - "zloz"
Cohesion: 0.22
Nodes (7): obca_waluta(), _odl(), pod_do_dnia(), reguly(), slownik(), zloz(), naj()

### Community 159 - "PersistedNotificationState"
Cohesion: 0.20
Nodes (16): toSnapshot(), FriendSnapshot, GroupMemberSnapshot, GroupSnapshot, PersistedNotification, PersistedNotificationKind, GROUP_BECAME_ADMIN, GROUP_MEMBER_JOINED (+8 more)

### Community 160 - "CodeKind"
Cohesion: 0.21
Nodes (6): toDomain(), CodeKind, BARCODE, QR, SharedLinkVoucher, SharePreview

### Community 161 - "API 0.5 (zmiany względem 0.4.5)"
Cohesion: 0.25
Nodes (7): API 0.5 (zmiany względem 0.4.5), Kod grupy: jednorazowy, Kod znajomego: stały, Otrzymane udostępnienia, Usunięcie jednego bonu z udostępnienia, Zaproszenia w aplikacji (nowe), Załączniki do zgłoszeń (nowe)

### Community 165 - "DirectInvitesResponseDto"
Cohesion: 0.44
Nodes (5): DirectInvitesResponseDto, InvitePersonDto, ReceivedInviteDto, SendInviteRequest, SentInviteDto

### Community 166 - "scanBarcodes"
Cohesion: 0.36
Nodes (6): mapBarcodeFormat(), parseKaucAppLink(), scanBarcodes(), ScanOutcome, AppLink, Voucher

### Community 169 - "1. Tokeny (theme/)"
Cohesion: 0.40
Nodes (5): 1.2 Cienie (`kaucShadow`, theme/Theme.kt), 1.3 Typografia (theme/Type.kt) – rodzina **Lato**, 1.4 Zaokrąglenia (theme/Shape.kt), 1.5 Odstępy i wymiary typowe, 1. Tokeny (theme/)

### Community 177 - "Kind"
Cohesion: 0.50
Nodes (4): Kind, BOTTLES, CANS, OTHER

### Community 178 - "RemoteState"
Cohesion: 0.67
Nodes (3): RemoteState, Known, Unknown

## Knowledge Gaps
- **129 isolated node(s):** `NETWORK`, `AMOUNT`, `ISSUE_DATE`, `EXPIRY`, `PACKAGES` (+124 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 1052 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **95 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `VoucherRepository` connect `VoucherRepository` to `AuthRepository`, `NotificationCenterRepository`, `SessionStore`, `VoucherDao`, `KaucApi`, `ReceivedViewModel.kt`, `PackageCounts`, `ApiResult`, `VoucherViewModel.kt`, `VoucherFormViewModel.kt`, `WalletViewModel.kt`, `TrainingPhotoWorker.kt`, `CommunityViewModel.kt`, `KaucDatabase`, `udostepnienia.rs`, `AddSharedViewModel.kt`, `ShareRepository`, `StatsViewModel.kt`, `TrainingPhotoPreferences`?**
  _High betweenness centrality (0.074) - this node is a cross-community bridge._
- **Are the 97 inferred relationships involving `Zadanie` (e.g. with `blokada_uzytkownika()` and `czy_secure()`) actually correct?**
  _`Zadanie` has 97 INFERRED edges - model-reasoned connections that need verification._
- **What connects `NETWORK`, `AMOUNT`, `ISSUE_DATE` to the rest of the system?**
  _129 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `AuthRepository` be split into smaller, more focused modules?**
  _Cohesion score 0.06262626262626263 - nodes in this community are weakly interconnected._
- **Why does `ApiResult` connect `ApiResult` to `AuthRepository`, `VoucherRepository`, `AddSharedViewModel.kt`, `TrainingPhotoWorker.kt`, `ShareRepository`, `NotificationCenterRepository`, `CommunityViewModel.kt`, `ReportRepository.kt`, `ApiErrorType`, `ReceivedViewModel.kt`, `UpdateRepository.kt`, `PackageCounts`, `CommunityViewModel`, `FriendsViewModel`, `VoucherViewModel.kt`, `ReportAttachmentsTest.kt`, `PersistedNotificationState`?**
  _High betweenness centrality (0.043) - this node is a cross-community bridge._
- **Are the 90 inferred relationships involving `Wynik` (e.g. with `blokada_uzytkownika()` and `do_prob()`) actually correct?**
  _`Wynik` has 90 INFERRED edges - model-reasoned connections that need verification._
- **Should `WalletScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.10716365754222482 - nodes in this community are weakly interconnected._