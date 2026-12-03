# Graph Report - KaucjuszAPP  (2026-12-03)

## Corpus Check
- 225 files · ~252,251 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 89 file(s) not represented in the graph (top: .xml 29, .typ 20, .ttf 12)

## Summary
- 3205 nodes · 8658 edges · 171 communities (113 shown, 58 thin omitted)
- Extraction: 97% EXTRACTED · 3% INFERRED · 0% AMBIGUOUS · INFERRED: 217 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `495426c1`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- KaucApi
- LoginScreen.kt
- server/admin.js
- utworzAdmin
- ScanScreen.kt
- smoke-admin.js
- demo.js
- transakcja
- VoucherScreen.kt
- server.js
- background
- ReportViewModel.kt
- SessionStore
- ReportRepository.kt
- ReportScreen.kt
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
- Invites05Test.kt
- with
- AuthRepository
- TrainingPhotoQueue
- KJ
- VoucherFormViewModel.kt
- NetworkModule.kt
- VoucherRepository
- SettingsScreen.kt
- WalletViewModel.kt
- TrainingPhotoWorker.kt
- Friend
- ArchiveAndUpdateTest
- VoucherStatus
- NetworkDao
- MainViewModel.kt
- 4. Zmiana AI: własna sieć zamiast LLM
- UpdateRepository.kt
- VoucherRepository.kt
- VoucherFormScreen.kt
- ProfileViewModel.kt
- ShareDao
- InviteQr.kt
- 3. Milestone'y
- AppNavHost.kt
- SettingsViewModel.kt
- VersionViewModel.kt
- admin-regulamin.js
- ShareRepository
- KaucDatabase
- NotificationCenterRepository.kt
- SharedVouchersViewModel.kt
- main.js
- FriendRepository.kt
- Inject
- smoke-0.4.5.js
- AppHaptics
- AddSharedViewModel.kt
- BarcodeGenerator.kt
- environment
- environment
- JsBarcode.all.min.js
- bladApi
- SyncScheduler
- BottomTab
- krypto.js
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
- utworzZnajomych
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
- AvatarStore.kt
- smoke-0.3.js
- smoke-0.4.js
- KaucApi.kt
- 2. Komponenty (components/)
- json
- Theme.kt
- KaucJuż – strona WWW i mały serwer
- NotificationsTest.kt
- 1. Tokeny (theme/)
- utworzZip
- admin_wydania.js
- formatGrosze
- KaucJuż – kontrakt API, zmiany w wersji 0.3
- KaucDatabase
- smoke-0.5.js
- Wspólny brief dla agentów rysujących w Figmie
- ShareDtos.kt
- zgloszenia.js
- FriendDtos.kt
- ReceivedViewModel.kt
- .format
- Group
- utworzZalaczniki
- NotificationStore
- Voucher
- VoucherEntity
- Test
- NotificationCenterRepository
- WalletScreen
- PersistedNotificationKind
- scanBarcodes
- API 0.5 (zmiany względem 0.4.5)

## God Nodes (most connected - your core abstractions)
1. `bladApi()` - 95 edges
2. `json()` - 85 edges
3. `ApiResult` - 78 edges
4. `KaucApi` - 62 edges
5. `VoucherRepository` - 50 edges
6. `utworzAdmin()` - 47 edges
7. `FakeKaucApi` - 47 edges
8. `safeApiCall()` - 47 edges
9. `SessionStore` - 42 edges
10. `Voucher` - 41 edges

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

## Communities (171 total, 58 thin omitted)

### Community 0 - "KaucApi"
Cohesion: 0.13
Nodes (3): NetworkDto, NetworksResponseDto, KaucApi

### Community 1 - "LoginScreen.kt"
Cohesion: 0.08
Nodes (8): PlaceholderScreen(), rememberAppHaptics(), LoginScreen(), ProfileMode, COMPLETE, EDIT, ProfileScreen(), RegisterScreen()

### Community 2 - "server/admin.js"
Cohesion: 0.07
Nodes (43): crypto, fs, fsp, path, czyLiczba01(), fs, fsp, parsujJson() (+35 more)

### Community 3 - "utworzAdmin"
Cohesion: 0.11
Nodes (37): budujCiastko(), czySecure(), pobierzCiastko(), uciekajCsv(), utworzAdmin(), blokadaUzytkownika(), celDzialania(), listaZdjec() (+29 more)

### Community 4 - "ScanScreen.kt"
Cohesion: 0.03
Nodes (12): GeometriaLogo, KaucJuzLoader(), rysujStrzalke(), zawin(), findActivity(), ScanScreen(), VoucherSlider(), GeometriaLogo (+4 more)

### Community 5 - "smoke-admin.js"
Cohesion: 0.16
Nodes (20): assert, crypto, czekajNaSerwer(), dane64(), DATA_DIR, { DatabaseSync }, fs, krok() (+12 more)

### Community 6 - "demo.js"
Cohesion: 0.10
Nodes (43): anulujPowrot(), anulujSkan(), anulujSuwak(), arkuszBonu(), cofnijSuwak(), cyfry(), dopasuj(), idz() (+35 more)

### Community 7 - "transakcja"
Cohesion: 0.11
Nodes (30): DOZWOLONE_TYPY_KODU, utworzBony(), obsluz(), pobierzBony(), synchronizujBony(), walidujBon(), nazwaSkrocona(), utworzCzlonkostwo() (+22 more)

### Community 8 - "VoucherScreen.kt"
Cohesion: 0.08
Nodes (8): ButtonVariant, Ghost, Primary, Soft, NotificationVisual, KaucShapes, Dates, Money

### Community 9 - "server.js"
Cohesion: 0.08
Nodes (44): ADRES_PUBLICZNY, APK_DIR, apkInfo(), crypto, czyAdminWlaczony(), daneZNaglowka(), DATA_DIR, dodajBajty() (+36 more)

### Community 10 - "background"
Cohesion: 0.08
Nodes (16): NetworkAvatar(), AddSharedScreen(), SharedVoucherCard(), ArchiveScreen(), DetailRow(), formatUsedAt(), MultiVoucherRevokeDialog(), RevokeTarget (+8 more)

### Community 11 - "ReportViewModel.kt"
Cohesion: 0.12
Nodes (17): formatAttachmentSize(), AttachmentFeedbackBanner(), AttachmentRow(), AttachmentsSection(), AttachmentFeedbackUi, AttachmentUploadState, Failed, Pending (+9 more)

### Community 13 - "ReportRepository.kt"
Cohesion: 0.08
Nodes (24): AndroidAttachmentSource, asciiAt(), AttachmentInspectionBatch, AttachmentInspectResult, Accepted, Rejected, AttachmentSource, AttachmentValidationError (+16 more)

### Community 14 - "ReportScreen.kt"
Cohesion: 0.07
Nodes (17): KaucCard(), KaucTopBar(), ErrorText(), ReportCard(), ReportScreen(), StatusPill(), typeLabel(), FriendsRow() (+9 more)

### Community 15 - "ApiErrorType"
Cohesion: 0.08
Nodes (19): ApiErrorType, ACCOUNT_BLOCKED, ALREADY_ADDED, ALREADY_IN_GROUP, BAD_CREDENTIALS, EMAIL_TAKEN, GROUP_FULL, INVALID_DATA (+11 more)

### Community 16 - "CommunityViewModel"
Cohesion: 0.08
Nodes (14): CommunityEvent, Message, Text, CommunityUiState, CommunityViewModel, Local, InviteDialogError, Message (+6 more)

### Community 17 - "launch"
Cohesion: 0.10
Nodes (6): AuthEvent, Error, Success, AuthUiState, AuthViewModel, ProfileFormState

### Community 19 - "ApiResult"
Cohesion: 0.10
Nodes (7): ApiResult, NetworkError, Success, safeApiCall(), GroupRepository, InviteRepository, toDomain()

### Community 20 - "VoucherViewModel.kt"
Cohesion: 0.17
Nodes (3): UsedResult, VoucherDetailsUiState, VoucherViewModel

### Community 21 - "FriendsViewModel.kt"
Cohesion: 0.07
Nodes (22): EmptyNotificationsCard(), formatNotificationTime(), MarkAllReadButton(), NotificationCard(), NotificationsScreen(), NotificationsEvent, Message, Text (+14 more)

### Community 23 - "admin_wydania.js"
Cohesion: 0.43
Nodes (8): utworzWydania(), lista(), odrzuc(), opisz(), pobierz(), sciezkaPliku(), usun(), wgraj()

### Community 24 - "admin-proby.js"
Cohesion: 0.18
Nodes (27): idz(), kwotaTekst(), montuj(), nazwaSieci(), odswiezPrzyciski(), odswiezRamki(), odswiezStatus(), otworz() (+19 more)

### Community 25 - "u.js"
Cohesion: 0.18
Nodes (28): formatujKwote(), formatujTermin(), formatujWaznoscLinku(), inicjalizujFullscreen(), czyFullscreen(), zmienStanPrzyciskFullscreen(), mapujFormatJsBarcode(), obliczStatus() (+20 more)

### Community 26 - "Invites05Test.kt"
Cohesion: 0.14
Nodes (7): ShareAction, FRIEND, LINK, shareActionFor(), canInviteMemberAsFriend(), sentInvitesByRecipient(), Invites05Test

### Community 27 - "with"
Cohesion: 0.07
Nodes (27): jobs, obraz, name, runs-on, steps, on, push, workflow_dispatch (+19 more)

### Community 28 - "AuthRepository"
Cohesion: 0.11
Nodes (11): toDomain(), toDto(), AuthRepository, SyncLock, Gender, FEMALE, MALE, OTHER (+3 more)

### Community 31 - "VoucherFormViewModel.kt"
Cohesion: 0.10
Nodes (8): CodeKind, BARCODE, QR, stripSymbologyPrefix(), calculateExpiryFromDays(), VoucherFormUiState, VoucherFormViewModel, CodeTextTest

### Community 33 - "VoucherRepository"
Cohesion: 0.11
Nodes (3): shouldResetForGroupChange(), VoucherRepository, minuteTicker()

### Community 34 - "SettingsScreen.kt"
Cohesion: 0.13
Nodes (4): SettingsRow(), SettingsScreen(), SettingsSwitchRow(), TrainingConsentDialog()

### Community 35 - "WalletViewModel.kt"
Cohesion: 0.17
Nodes (6): last30DaysSums(), VoucherItemUi, WalletSums, WalletUiState, WalletViewModel, SelectionState

### Community 37 - "Friend"
Cohesion: 0.21
Nodes (15): applyNotificationDiff(), NotificationDiffInput, toSnapshot(), FriendSnapshot, GroupMemberSnapshot, GroupSnapshot, PersistedNotification, PersistedNotificationState (+7 more)

### Community 38 - "ArchiveAndUpdateTest"
Cohesion: 0.20
Nodes (3): TrainingMetadata, VoucherArchive, ArchiveAndUpdateTest

### Community 39 - "VoucherStatus"
Cohesion: 0.15
Nodes (9): isArchived(), VoucherStatus, ACTIVE, EXPIRED, EXPIRING, USED, calculateVoucherStatus(), daysUntil() (+1 more)

### Community 40 - "NetworkDao"
Cohesion: 0.19
Nodes (4): NetworkDao, NetworkEntity, toDomain(), toEntity()

### Community 41 - "MainViewModel.kt"
Cohesion: 0.11
Nodes (10): MainViewModel, UpdateBanner, isAcceptedHost(), parseDeepLink(), parseDeepLinkParts(), PendingLink, AddFriend, AddShared (+2 more)

### Community 42 - "4. Zmiana AI: własna sieć zamiast LLM"
Cohesion: 0.04
Nodes (46): 1. W skrócie, 2. Gdzie jesteśmy, 3.1 Wynik wymagany, 3.2 Zasada: najpierw klient, 3.3 Warstwy (MVVM), 3.4 Moduły, 3.5 Model danych (encje z `plan_projektu.md`), 3.6 Diagramy UML do przygotowania (3–4) (+38 more)

### Community 43 - "UpdateRepository.kt"
Cohesion: 0.14
Nodes (11): AppRelease, DownloadResult, Done, Failed, HashMismatch, toRelease(), UpdateCheck, Available (+3 more)

### Community 44 - "VoucherRepository.kt"
Cohesion: 0.25
Nodes (10): isOwnedBy(), toDomain(), toEntity(), toSyncDto(), OwnerDto, SyncVoucherItemDto, SyncVouchersRequest, SyncVouchersResponseDto (+2 more)

### Community 45 - "VoucherFormScreen.kt"
Cohesion: 0.09
Nodes (11): CircleIconButton(), GradientButton(), KaucToastHost(), StatusBadge(), FamilyChip(), ToggleSegment(), TwoOptionToggle(), KaucDatePickerDialog() (+3 more)

### Community 46 - "ProfileViewModel.kt"
Cohesion: 0.12
Nodes (8): ProfileEvent, FormInvalid, NetworkError, Saved, ServerError, TooYoung, ProfileUiState, ProfileViewModel

### Community 47 - "ShareDao"
Cohesion: 0.19
Nodes (3): ShareDao, ShareEntity, toEntity()

### Community 48 - "InviteQr.kt"
Cohesion: 0.15
Nodes (9): normalizeFriendCode(), InviteMethodsPanel(), InviteQrCode(), AddFriendDialog(), friendInitial(), FriendRow(), FriendsScreen(), InviteCard() (+1 more)

### Community 49 - "3. Milestone'y"
Cohesion: 0.06
Nodes (29): Funkcje aplikacji, Grupa docelowa, KaucJuż, Logo i wygląd, Problem, Zasada „najpierw klient”, 1. Role w zespole, 2. Wymagania techniczne z założeń projektu – jak je spełniamy (+21 more)

### Community 50 - "AppNavHost.kt"
Cohesion: 0.07
Nodes (3): Scope, ErrorText(), VersionScreen()

### Community 52 - "VersionViewModel.kt"
Cohesion: 0.15
Nodes (12): CheckStatus, CHECKING, FAILED, IDLE, UP_TO_DATE, DownloadError, FAILED, HASH (+4 more)

### Community 53 - "admin-regulamin.js"
Cohesion: 0.20
Nodes (14): bajty(), montuj(), odswiezPodglad(), podgladStarej(), pokaz(), publikuj(), renderHistorii(), zaladuj() (+6 more)

### Community 54 - "ShareRepository"
Cohesion: 0.13
Nodes (13): toDomain(), recipientsOf(), ShareRepository, ReceivedShare, ReceivedVoucher, ShareRecipient, Share, countUniqueActiveSharedVouchers() (+5 more)

### Community 57 - "NotificationCenterRepository.kt"
Cohesion: 0.08
Nodes (5): NotificationRefreshResult, NetworkRepository, Network, ShareViewModel, Local

### Community 58 - "SharedVouchersViewModel.kt"
Cohesion: 0.20
Nodes (6): SharedVouchersEvent, Message, Text, SharedVouchersUiState, SharedVouchersViewModel, Local

### Community 59 - "main.js"
Cohesion: 0.13
Nodes (9): dodajPliki(), komunikat(), listaMin, msgZdjecia, odswiezPrzycisk(), pasek, przyciskZdjecia, rysujMiniatury() (+1 more)

### Community 60 - "FriendRepository.kt"
Cohesion: 0.25
Nodes (4): sortFriends(), toFriendInvite(), FriendRepository, FriendInvite

### Community 62 - "smoke-0.4.5.js"
Cohesion: 0.17
Nodes (14): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+6 more)

### Community 64 - "AddSharedViewModel.kt"
Cohesion: 0.12
Nodes (11): toDomain(), SharedLinkVoucher, SharePreview, AddSharedError, ALREADY_ADDED, INACTIVE, NOT_FOUND, OFFLINE (+3 more)

### Community 65 - "BarcodeGenerator.kt"
Cohesion: 0.17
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

### Community 69 - "bladApi"
Cohesion: 0.20
Nodes (21): podgladZaproszenia(), crypto, PLCIE, utworzKonta(), daneLogowania(), daneProfilu(), ja(), logowanie() (+13 more)

### Community 71 - "BottomTab"
Cohesion: 0.15
Nodes (14): BottomTab, SETTINGS, SHARED, STATS, WALLET, navEnter(), navExit(), navPopEnter() (+6 more)

### Community 72 - "krypto.js"
Cohesion: 0.20
Nodes (14): crypto, fs, hashujHaslo(), losowyToken(), path, scryptAsync(), skrot(), sprawdzHaslo() (+6 more)

### Community 74 - "ApkInstaller.kt"
Cohesion: 0.22
Nodes (5): ApkInstaller, InstallStart, FAILED, NEEDS_PERMISSION, STARTED

### Community 75 - "KaucBottomBar.kt"
Cohesion: 0.07
Nodes (7): DissolvingContent(), bottomBarContentPadding(), KaucBottomBar(), NavItem(), ScanShutter, CommunityTile(), SharedScreen()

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
Cohesion: 0.09
Nodes (3): SyncPreferences, TrainingPhotoPreferences, UpdatePreferences

### Community 82 - "admin-pulpit.js"
Cohesion: 0.33
Nodes (9): kafel(), montuj(), obliczSkaleY(), pokaz(), renderujKafle(), renderujSieci(), renderujWykres(), svgEl() (+1 more)

### Community 83 - "utworzZnajomych"
Cohesion: 0.35
Nodes (12): utworzZnajomych(), dodaj(), dodajZnajomosc(), lista(), noweZaproszenie(), nowyKod(), obsluz(), opisZnajomego() (+4 more)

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
Cohesion: 0.11
Nodes (4): BasicResponseDto, InviteResponseDto, RequestBody, FakeKaucApi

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

### Community 93 - "ProfileFields.kt"
Cohesion: 0.08
Nodes (7): KaucTextField(), valueStyle(), BirthDateField(), SelectableDates, GenderChoice(), labelRes(), ProfileFields()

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
Cohesion: 0.21
Nodes (4): ReportRepository, ReportAttachmentsTest, FakeAttachmentSource, UploadedCall

### Community 117 - "GroupResponseDto"
Cohesion: 0.20
Nodes (8): GroupDto, GroupInviteDto, GroupMemberDto, GroupNameRequest, GroupPreviewResponseDto, GroupResponseDto, JoinGroupRequest, TransferAdminRequest

### Community 122 - "3. Ekrany (screens/)"
Cohesion: 0.10
Nodes (20): 3.10 Grupa rodzinna (screens/shared/GroupScreen.kt), 3.11 Znajomi (screens/shared/FriendsScreen.kt), 3.12 Udostępnione bony – lista linków (screens/shared/SharedVouchersScreen.kt), 3.13 Dodanie bonu od znajomego z linku (screens/addshared/AddSharedScreen.kt), 3.14 Archiwum (screens/archive/ArchiveScreen.kt), 3.15 Statystyki (screens/stats/StatsScreen.kt), 3.16 Profil – uzupełnienie i edycja (screens/profile/ProfileScreen.kt, ProfileFields.kt), 3.17 Ustawienia (screens/settings/SettingsScreen.kt) (+12 more)

### Community 124 - "smoke-0.3.js"
Cohesion: 0.17
Nodes (15): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+7 more)

### Community 125 - "smoke-0.4.js"
Cohesion: 0.16
Nodes (14): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, krok(), main() (+6 more)

### Community 126 - "KaucApi.kt"
Cohesion: 0.20
Nodes (7): AuthResponseDto, DeleteAccountRequest, LoginRequest, MeResponseDto, ProfileDto, RegisterRequest, UserDto

### Community 127 - "2. Komponenty (components/)"
Cohesion: 0.13
Nodes (15): 2.10 StartupGate (StartupGate.kt) – ekran startowy, 2.11 KaucToastHost (KaucToastHost.kt) – komunikat (toast/snackbar), 2.12 StatBar (w screens/stats/StatsScreen.kt) – pasek kwoty (używany tylko na Statystykach), 2.13 Pozostałe elementy wspólne, 2.14 PlaceholderScreen (components/PlaceholderScreen.kt), 2.1 CircleIconButton (CircleIconButton.kt), 2.2 GradientButton (GradientButton.kt) – trzy warianty + stan wyłączony/ładowania, 2.3 KaucCard (KaucCard.kt) (+7 more)

### Community 128 - "json"
Cohesion: 0.12
Nodes (45): bladPolSieci(), dodajSiec(), edytujSiec(), podbijWersjeSieci(), publikujRegulamin(), usunZgloszenie(), migruj(), otworz() (+37 more)

### Community 130 - "KaucJuż – strona WWW i mały serwer"
Cohesion: 0.15
Nodes (12): Budowanie lokalne, Cloudflare Tunnel (cloudflared), Dane, Jak powstaje obraz, Jednorazowa konfiguracja GHCR, KaucJuż – strona WWW i mały serwer, Migracja ze starego wolumenu, Podgląd lokalny bez Dockera (+4 more)

### Community 131 - "NotificationsTest.kt"
Cohesion: 0.23
Nodes (9): buildNotificationList(), expiringVoucherNotificationId(), inviteNotificationId(), updateNotificationId(), DirectInvitesResponseDto, InvitePersonDto, ReceivedInviteDto, SendInviteRequest (+1 more)

### Community 132 - "1. Tokeny (theme/)"
Cohesion: 0.17
Nodes (11): 1.2 Cienie (`kaucShadow`, theme/Theme.kt), 1.3 Typografia (theme/Type.kt) – rodzina **Lato**, 1.4 Zaokrąglenia (theme/Shape.kt), 1.5 Odstępy i wymiary typowe, 1. Tokeny (theme/), 4.1 Dolny pasek – zakładki (BottomTab), 4.2 Przejścia ekranów, 4.3 Mapa przepływów (+3 more)

### Community 133 - "utworzZip"
Cohesion: 0.26
Nodes (9): czasDos(), fs, utworzZip(), dodajBufor(), dodajPlik(), naglowekLokalny(), zakoncz(), zapisz() (+1 more)

### Community 134 - "admin_wydania.js"
Cohesion: 0.12
Nodes (15): crypto, fs, fsp, path, TYPY_APK, fs, fsp, path (+7 more)

### Community 135 - "formatGrosze"
Cohesion: 0.31
Nodes (3): formatGrosze(), parseKwotaDoGroszy(), MoneyTest

### Community 136 - "KaucJuż – kontrakt API, zmiany w wersji 0.3"
Cohesion: 0.20
Nodes (9): KaucJuż – kontrakt API, zmiany w wersji 0.3, Panel admina (0.3), Rangi, Regulamin, Wersje aplikacji (aktualizacje), Wysyłanie bonu znajomemu, Zdjęcia do nauki z danymi (opt-in „Pomagam uczyć KaucJuż”), Zgłoszenia od użytkowników (+1 more)

### Community 138 - "smoke-0.5.js"
Cohesion: 0.15
Nodes (18): assert, crypto, czekajNaSerwer(), DATA_DIR, { DatabaseSync }, fs, http, krok() (+10 more)

### Community 139 - "Wspólny brief dla agentów rysujących w Figmie"
Cohesion: 0.40
Nodes (4): Raport końcowy (krótki), Wspólny brief dla agentów rysujących w Figmie, Zasady techniczne (obowiązkowe), Źródła prawdy (czytaj, nie zmieniaj)

### Community 142 - "ShareDtos.kt"
Cohesion: 0.24
Nodes (9): AddSharedVoucherRequest, AddSharedVoucherResponseDto, CreateShareRequest, CreateShareResponseDto, PublicNetworkDto, PublicShareResponseDto, PublicVoucherDto, ShareDto (+1 more)

### Community 143 - "zgloszenia.js"
Cohesion: 0.12
Nodes (20): crypto, fs, fsp, MIN_ROZMIAR_SYGNATURY, path, PNG_SYGNATURA, sprawdzPoczatek(), sprawdzSygnature() (+12 more)

### Community 145 - "FriendDtos.kt"
Cohesion: 0.26
Nodes (9): AddFriendRequest, AddFriendResponseDto, FriendDto, FriendPreviewResponseDto, FriendsResponseDto, PersonDto, ReceivedShareDto, ReceivedSharesResponseDto (+1 more)

### Community 146 - "ReceivedViewModel.kt"
Cohesion: 0.22
Nodes (6): ReceivedEvent, Message, Text, ReceivedUiState, ReceivedViewModel, Local

### Community 150 - ".format"
Cohesion: 0.23
Nodes (8): ChartWithScale(), cleanBarLabel(), DetailCard(), formatScaleZl(), SectionTitle(), StatsScreen(), timeBarDimensions(), VBar()

### Community 151 - "Group"
Cohesion: 0.27
Nodes (11): toDomain(), Group, GroupInvite, GroupInvitePreview, GroupMember, invitableFriendsForGroup(), GroupCard(), GroupScreen() (+3 more)

### Community 152 - "utworzZalaczniki"
Cohesion: 0.20
Nodes (9): utworzZalaczniki(), odczytajPlik(), sciezkaPliku(), usunDlaUzytkownika(), usunDlaZgloszenia(), usunPlikiZDysku(), usunWierszeDlaUzytkownika(), usunWierszeDlaZgloszenia() (+1 more)

### Community 158 - "WalletScreen"
Cohesion: 0.44
Nodes (6): FilterPill(), NotificationsBellButton(), StatCard(), VoucherRow(), WalletHero(), WalletScreen()

### Community 159 - "PersistedNotificationKind"
Cohesion: 0.22
Nodes (9): PersistedNotificationKind, GROUP_BECAME_ADMIN, GROUP_MEMBER_JOINED, GROUP_MEMBER_LEFT, GROUP_REMOVED_ME, NEW_FRIEND, RECEIVED_VOUCHER, REPORT_REPLY (+1 more)

### Community 160 - "scanBarcodes"
Cohesion: 0.36
Nodes (6): mapBarcodeFormat(), parseKaucAppLink(), scanBarcodes(), ScanOutcome, AppLink, Voucher

### Community 161 - "API 0.5 (zmiany względem 0.4.5)"
Cohesion: 0.25
Nodes (7): API 0.5 (zmiany względem 0.4.5), Kod grupy: jednorazowy, Kod znajomego: stały, Otrzymane udostępnienia, Usunięcie jednego bonu z udostępnienia, Zaproszenia w aplikacji (nowe), Załączniki do zgłoszeń (nowe)

## Knowledge Gaps
- **118 isolated node(s):** `Unknown`, `Known`, `RECEIVED_VOUCHER`, `NEW_FRIEND`, `GROUP_MEMBER_JOINED` (+113 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 889 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **58 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `KaucApi` connect `KaucApi` to `NetworkModule.kt`, `VoucherRepository`, `UpdateRepository.kt`, `VoucherRepository.kt`, `ReportRepository.kt`, `ShareDtos.kt`, `FriendRepository.kt`, `ReportRepository`, `FriendDtos.kt`, `ApiResult`, `GroupResponseDto`, `ShareRepository`, `FakeKaucApi`, `NotificationCenterRepository.kt`, `AuthRepository`, `KaucApi.kt`, `ReportAttachmentsTest.kt`?**
  _High betweenness centrality (0.060) - this node is a cross-community bridge._
- **What connects `Unknown`, `Known`, `RECEIVED_VOUCHER` to the rest of the system?**
  _118 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `KaucApi` be split into smaller, more focused modules?**
  _Cohesion score 0.13105413105413105 - nodes in this community are weakly interconnected._
- **Why does `VoucherRepository` connect `VoucherRepository` to `KaucApi`, `KaucDatabase`, `SessionStore`, `VoucherDao`, `ApiResult`, `ReceivedViewModel.kt`, `VoucherViewModel.kt`, `Invites05Test.kt`, `AuthRepository`, `NotificationCenterRepository`, `VoucherFormViewModel.kt`, `WalletViewModel.kt`, `TrainingPhotoWorker.kt`, `NotificationCenterRepository.kt`, `SharedVouchersViewModel.kt`, `AddSharedViewModel.kt`, `SyncScheduler`, `ArchiveViewModel.kt`, `Voucher`, `TrainingPhotoPreferences`?**
  _High betweenness centrality (0.041) - this node is a cross-community bridge._
- **Should `LoginScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.0750151240169389 - nodes in this community are weakly interconnected._
- **Why does `Voucher` connect `Voucher` to `VoucherRepository`, `NotificationsTest.kt`, `WalletViewModel.kt`, `Invites05Test.kt`, `ArchiveAndUpdateTest`, `VoucherStatus`, `4. Zmiana AI: własna sieć zamiast LLM`, `VoucherRepository.kt`, `ArchiveViewModel.kt`, `ReportScreen.kt`, `Voucher`, `3. Milestone'y`, `VoucherViewModel.kt`, `ShareRepository`, `NotificationCenterRepository.kt`, `SharedVouchersViewModel.kt`, `VoucherFormViewModel.kt`?**
  _High betweenness centrality (0.034) - this node is a cross-community bridge._
- **Should `server/admin.js` be split into smaller, more focused modules?**
  _Cohesion score 0.07482993197278912 - nodes in this community are weakly interconnected._