package pl.kaucjuz.app.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import pl.kaucjuz.app.ui.components.ScanShutter
import androidx.compose.ui.Alignment
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.MainViewModel
import pl.kaucjuz.app.ui.components.BottomTab
import pl.kaucjuz.app.ui.components.KaucBottomBar
import pl.kaucjuz.app.ui.components.KaucToastHost
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.screens.addshared.AddSharedScreen
import pl.kaucjuz.app.ui.screens.login.LoginScreen
import pl.kaucjuz.app.ui.screens.notifications.NotificationsScreen
import pl.kaucjuz.app.ui.screens.shared.ReceivedScreen
import pl.kaucjuz.app.ui.screens.profile.ProfileMode
import pl.kaucjuz.app.ui.screens.profile.ProfileScreen
import pl.kaucjuz.app.ui.screens.register.RegisterScreen
import pl.kaucjuz.app.ui.screens.scan.ScanScreen
import pl.kaucjuz.app.ui.screens.settings.SettingsScreen
import pl.kaucjuz.app.ui.screens.settings.TrainingConsentDialog
import pl.kaucjuz.app.ui.screens.share.ShareScreen
import pl.kaucjuz.app.ui.screens.shared.FriendsScreen
import pl.kaucjuz.app.ui.screens.shared.GroupScreen
import pl.kaucjuz.app.ui.screens.shared.SharedScreen
import pl.kaucjuz.app.ui.screens.shared.SharedVouchersScreen
import pl.kaucjuz.app.ui.screens.archive.ArchiveScreen
import pl.kaucjuz.app.ui.screens.update.VersionScreen
import pl.kaucjuz.app.ui.screens.report.ReportScreen
import pl.kaucjuz.app.ui.screens.stats.StatsScreen
import pl.kaucjuz.app.ui.screens.voucher.VoucherScreen
import pl.kaucjuz.app.ui.screens.voucherform.VoucherFormScreen
import pl.kaucjuz.app.ui.screens.wallet.ARG_WALLET_FILTER
import pl.kaucjuz.app.ui.screens.wallet.WalletScreen

private fun BottomTab.route() = when (this) {
    BottomTab.WALLET -> Routes.WALLET
    BottomTab.STATS -> Routes.STATS
    BottomTab.SHARED -> Routes.SHARED
    BottomTab.SETTINGS -> Routes.SETTINGS
}

private const val TRANSITION_MS = 300
private val NavEasing = FastOutSlowInEasing

/** Rozpoznaje zakladke takze dla tras z argumentami (np. "shared?join=KOD"). */
private fun routeTab(route: String?): BottomTab? {
    val base = route?.substringBefore('?')
    return BottomTab.entries.firstOrNull { it.route() == base }
}

private typealias Scope = AnimatedContentTransitionScope<NavBackStackEntry>

private val Left = AnimatedContentTransitionScope.SlideDirection.Left
private val Right = AnimatedContentTransitionScope.SlideDirection.Right

private fun <T> navTween() = tween<T>(TRANSITION_MS, easing = NavEasing)

/** Kierunek przejścia między zakładkami: >0 = na wyższą (treść wjeżdża z prawej), <0 = na niższą, null = nie zakładki. */
private fun Scope.tabDirection(): Int? {
    val from = routeTab(initialState.destination.route) ?: return null
    val to = routeTab(targetState.destination.route) ?: return null
    return to.ordinal.compareTo(from.ordinal)
}

private fun Scope.navEnter(): EnterTransition {
    val dir = tabDirection()
    val side = if (dir != null && dir < 0) Right else Left
    return slideIntoContainer(side, navTween()) + fadeIn(navTween())
}

private fun Scope.navExit(): ExitTransition {
    val dir = tabDirection()
    return if (dir != null) {
        slideOutOfContainer(if (dir < 0) Right else Left, navTween()) + fadeOut(navTween())
    } else {
        slideOutOfContainer(Left, navTween(), targetOffset = { it / 4 }) + fadeOut(navTween())
    }
}

private fun Scope.navPopEnter(): EnterTransition {
    val dir = tabDirection()
    return if (dir != null) {
        slideIntoContainer(if (dir < 0) Right else Left, navTween()) + fadeIn(navTween())
    } else {
        slideIntoContainer(Right, navTween(), initialOffset = { it / 4 }) + fadeIn(navTween())
    }
}

private fun Scope.navPopExit(): ExitTransition {
    val dir = tabDirection()
    val side = if (dir != null && dir > 0) Left else Right
    return slideOutOfContainer(side, navTween()) + fadeOut(navTween())
}

/** Przełączanie zakładek dolnego paska ze zachowaniem stanu. */
private fun NavHostController.switchTab(tab: BottomTab) {
    navigate(tab.route()) {
        popUpTo(Routes.WALLET) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun AppNavHost(
    navController: NavHostController = rememberNavController(),
    mainViewModel: MainViewModel = hiltViewModel(),
) {
    val session by mainViewModel.session.collectAsStateWithLifecycle()
    val profileComplete by mainViewModel.profileComplete.collectAsStateWithLifecycle()
    val profileKnown by mainViewModel.profileKnown.collectAsStateWithLifecycle()
    val pendingLink by mainViewModel.pendingLink.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pendingWalletFilter by remember { mutableStateOf<String?>(null) }
    val addedMessage = stringResource(R.string.add_shared_toast_added)
    val expiredMessage = stringResource(R.string.session_expired_message)

    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    val activeTab = routeTab(currentRoute ?: mainViewModel.startDestination)
    val hasBottomBar = activeTab != null
    // Skaner to warstwa nad ekranami (nie trasa): zawsze zwija się w dół, a pod spodem czeka już ekran docelowy.
    var scanOpen by rememberSaveable { mutableStateOf(false) }
    var scanBase by rememberSaveable { mutableStateOf<String?>(null) }
    // Formularz otwarty ze skanera chowa warstwę; po „wstecz” skaner wraca.
    val scanVisible = scanOpen && currentRoute == scanBase
    val shutter = remember { ScanShutter() }
    // Zmiana zakładki spod skanera odbywa się bez animacji.
    var instantNav by remember { mutableStateOf(false) }
    LaunchedEffect(currentRoute) {
        delay(TRANSITION_MS.toLong())
        instantNav = false
    }
    // Ostatnia zakładka - żeby pasek podczas chowania nie zmieniał zaznaczenia.
    var lastTab by remember { mutableStateOf(BottomTab.WALLET) }
    if (activeTab != null) lastTab = activeTab

    // Reakcja na wygaśnięcie sesji (401 z backendu) - toast informacyjny
    LaunchedEffect(Unit) {
        mainViewModel.sessionExpired.collect {
            snackbarHostState.showSnackbar(expiredMessage)
        }
    }

    // Bony wysłane przez znajomych: sprawdzenie przy wejściu do portfela/społeczności + dyskretny toast.
    val receivedText = stringResource(R.string.friends_toast_received)
    LaunchedEffect(Unit) {
        mainViewModel.receivedFrom.collect { name ->
            snackbarHostState.showSnackbar(receivedText.format(name))
        }
    }
    LaunchedEffect(activeTab, session != null) {
        if (session != null && (activeTab == BottomTab.WALLET || activeTab == BottomTab.SHARED)) {
            mainViewModel.checkReceived()
        }
    }

    // Dyskretny baner o nowej wersji (z akcją przenoszącą do ekranu „Wersja”); niczego nie wymusza.
    val updateNormal = stringResource(R.string.update_banner_text)
    val updateCritical = stringResource(R.string.update_banner_critical)
    val updateAction = stringResource(R.string.update_banner_action)
    LaunchedEffect(Unit) {
        mainViewModel.updateBanners.collect { banner ->
            val message = if (banner.critical) updateCritical else updateNormal.format(banner.versionName)
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = updateAction,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                navController.navigate(Routes.VERSION) { launchSingleTop = true }
            }
        }
    }

    // Bramka sesji: gdy sesja stanie się null (wylogowanie lub 401), powrót do logowania z wyczyszczonym stosem
    LaunchedEffect(session) {
        if (session == null) {
            scanOpen = false
            val destination = navController.currentDestination?.route
            if (destination != null && destination != Routes.LOGIN && destination != Routes.REGISTER) {
                navController.navigate(Routes.LOGIN) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    val onTab: (BottomTab) -> Unit = {
        if (scanVisible) {
            instantNav = it != lastTab
            scanOpen = false
            lastTab = it
        }
        navController.switchTab(it)
    }
    // na otwartym skanerze przycisk nie przechodzi tu - robi zdjęcie (patrz KaucBottomBar)
    val onScan: () -> Unit = {
        scanBase = navController.currentDestination?.route
        scanOpen = true
    }

    CompositionLocalProvider(LocalToastHostState provides snackbarHostState) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = mainViewModel.startDestination,
                enterTransition = { if (instantNav) EnterTransition.None else navEnter() },
                exitTransition = { if (instantNav) ExitTransition.None else navExit() },
                popEnterTransition = { if (instantNav) EnterTransition.None else navPopEnter() },
                popExitTransition = { if (instantNav) ExitTransition.None else navPopExit() },
            ) {
                composable(Routes.LOGIN) {
                    LoginScreen(
                        onLoggedIn = {
                            navController.navigate(Routes.WALLET) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onRegister = { navController.navigate(Routes.REGISTER) },
                    )
                }
                composable(Routes.REGISTER) {
                    RegisterScreen(
                        onBack = { navController.popBackStack() },
                        onRegistered = {
                            navController.navigate(Routes.WALLET) {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                    )
                }
                composable(Routes.WALLET) { entry ->
                    val extFilter by entry.savedStateHandle
                        .getStateFlow<String?>(ARG_WALLET_FILTER, null)
                        .collectAsStateWithLifecycle()
                    WalletScreen(
                        onOpenVoucher = { navController.navigate(Routes.voucher(it)) },
                        onOpenSettings = { navController.switchTab(BottomTab.SETTINGS) },
                        onShareMultiple = { ids -> navController.navigate(Routes.share(ids)) },
                        onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) { launchSingleTop = true } },
                        initialFilter = extFilter ?: pendingWalletFilter,
                        onFilterConsumed = {
                            entry.savedStateHandle[ARG_WALLET_FILTER] = null
                            pendingWalletFilter = null
                        },
                    )
                }
                composable(Routes.STATS) { StatsScreen() }
                composable(Routes.SHARED) {
                    SharedScreen(
                        onOpenGroup = { navController.navigate(Routes.GROUP) { launchSingleTop = true } },
                        onOpenFriends = { navController.navigate(Routes.FRIENDS) { launchSingleTop = true } },
                        onOpenShares = { navController.navigate(Routes.SHARED_LIST) { launchSingleTop = true } },
                        onOpenReceived = { navController.navigate(Routes.RECEIVED) { launchSingleTop = true } },
                    )
                }
                composable(Routes.RECEIVED) {
                    ReceivedScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.NOTIFICATIONS) {
                    fun open(route: String) = navController.navigate(route) { launchSingleTop = true }
                    NotificationsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenReceived = { open(Routes.RECEIVED) },
                        onOpenGroup = { open(Routes.GROUP) },
                        onOpenFriends = { open(Routes.FRIENDS) },
                        onOpenVersion = { open(Routes.VERSION) },
                        onOpenReports = { open(Routes.REPORTS) },
                        onOpenVoucher = { open(Routes.voucher(it)) },
                        onOpenProfile = { open(Routes.PROFILE_EDIT) },
                    )
                }
                composable(
                    route = Routes.GROUP_ROUTE,
                    arguments = listOf(
                        navArgument(Routes.ARG_JOIN) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    // Kod dolaczenia uzywamy tylko raz na wpis (nie po obrocie).
                    val joinCode = remember(entry) {
                        val code = entry.arguments?.getString(Routes.ARG_JOIN)
                        if (code != null && entry.savedStateHandle.get<Boolean>("joinUsed") != true) {
                            entry.savedStateHandle["joinUsed"] = true
                            code
                        } else {
                            null
                        }
                    }
                    GroupScreen(onBack = { navController.popBackStack() }, initialJoinCode = joinCode)
                }
                composable(
                    route = Routes.FRIENDS_ROUTE,
                    arguments = listOf(
                        navArgument(Routes.ARG_INVITE) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    // Kod z deep linku uzywamy tylko raz na wpis (nie po obrocie).
                    val inviteCode = remember(entry) {
                        val code = entry.arguments?.getString(Routes.ARG_INVITE)
                        if (code != null && entry.savedStateHandle.get<Boolean>("inviteUsed") != true) {
                            entry.savedStateHandle["inviteUsed"] = true
                            code
                        } else {
                            null
                        }
                    }
                    FriendsScreen(onBack = { navController.popBackStack() }, initialCode = inviteCode)
                }
                composable(Routes.SHARED_LIST) {
                    SharedVouchersScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.ARCHIVE) {
                    ArchiveScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.VERSION) {
                    VersionScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.REPORTS) {
                    ReportScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onLoggedOut = {
                            navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                        },
                        onEditProfile = { navController.navigate(Routes.PROFILE_EDIT) { launchSingleTop = true } },
                        onOpenArchive = { navController.navigate(Routes.ARCHIVE) { launchSingleTop = true } },
                        onOpenVersion = { navController.navigate(Routes.VERSION) { launchSingleTop = true } },
                        onOpenReports = { navController.navigate(Routes.REPORTS) { launchSingleTop = true } },
                    )
                }
                composable(Routes.PROFILE_EDIT) {
                    ProfileScreen(
                        mode = ProfileMode.EDIT,
                        onDone = { navController.popBackStack() },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(Routes.PROFILE_COMPLETE) {
                    ProfileScreen(
                        mode = ProfileMode.COMPLETE,
                        onDone = {
                            navController.navigate(Routes.WALLET) { popUpTo(0) { inclusive = true } }
                        },
                        onBack = null,
                        onLogout = {
                            // Bramka sesji mogla juz przejsc na logowanie - nie nawiguj dwa razy.
                            if (navController.currentDestination?.route != Routes.LOGIN) {
                                navController.navigate(Routes.LOGIN) {
                                    popUpTo(0) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        },
                    )
                }
                composable(
                    route = Routes.ADD_SHARED,
                    arguments = listOf(
                        navArgument(Routes.ARG_TOKEN) { type = NavType.StringType },
                        navArgument(Routes.ARG_BON_ID) { type = NavType.StringType },
                    ),
                ) {
                    AddSharedScreen(
                        onBack = { navController.popBackStack() },
                        onAdded = { newId ->
                            scope.launch { snackbarHostState.showSnackbar(addedMessage) }
                            navController.navigate(Routes.voucher(newId)) {
                                popUpTo(Routes.WALLET) { inclusive = false }
                            }
                        },
                        onMultiAdded = { count ->
                            val msg = when {
                                count == 1 -> "Dodano 1 bon"
                                count % 10 in 2..4 && (count % 100 !in 12..14) -> "Dodano $count bony"
                                else -> "Dodano $count bonów"
                            }
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                            val popped = navController.popBackStack(Routes.WALLET, inclusive = false)
                            if (!popped) {
                                navController.navigate(Routes.WALLET) { popUpTo(0) { inclusive = true } }
                            }
                        },
                    )
                }
                composable(
                    route = "addShared/{${Routes.ARG_TOKEN}}",
                    arguments = listOf(
                        navArgument(Routes.ARG_TOKEN) { type = NavType.StringType },
                    ),
                ) {
                    AddSharedScreen(
                        onBack = { navController.popBackStack() },
                        onAdded = { newId ->
                            scope.launch { snackbarHostState.showSnackbar(addedMessage) }
                            navController.navigate(Routes.voucher(newId)) {
                                popUpTo(Routes.WALLET) { inclusive = false }
                            }
                        },
                        onMultiAdded = { count ->
                            val msg = when {
                                count == 1 -> "Dodano 1 bon"
                                count % 10 in 2..4 && (count % 100 !in 12..14) -> "Dodano $count bony"
                                else -> "Dodano $count bonów"
                            }
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                            val popped = navController.popBackStack(Routes.WALLET, inclusive = false)
                            if (!popped) {
                                navController.navigate(Routes.WALLET) { popUpTo(0) { inclusive = true } }
                            }
                        },
                    )
                }
                composable(
                    route = Routes.VOUCHER_FORM_ROUTE,
                    arguments = listOf(
                        navArgument(Routes.ARG_CODE) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                        navArgument(Routes.ARG_CODE_TYPE) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                        navArgument(Routes.ARG_SCAN_SUCCESS) {
                            type = NavType.BoolType
                            defaultValue = false
                        },
                        navArgument(Routes.ARG_SCAN_ATTEMPTED) {
                            type = NavType.BoolType
                            defaultValue = false
                        },
                        navArgument(Routes.ARG_VOUCHER_ID) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                        navArgument(Routes.ARG_SCAN_ID) {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    val editVoucherId = entry.arguments?.getString(Routes.ARG_VOUCHER_ID)
                    VoucherFormScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = {
                            scanOpen = false
                            if (!editVoucherId.isNullOrEmpty()) {
                                navController.popBackStack()
                            } else {
                                // filtr innej sieci nie może schować nowego bonu
                                runCatching { navController.getBackStackEntry(Routes.WALLET) }.getOrNull()
                                    ?.savedStateHandle?.set(ARG_WALLET_FILTER, "wszystkie")
                                navController.popBackStack(Routes.WALLET, inclusive = false)
                            }
                        },
                    )
                }
                composable(
                    route = Routes.VOUCHER,
                    arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType }),
                ) { entry ->
                    VoucherScreen(
                        voucherId = entry.arguments?.getString(Routes.ARG_ID).orEmpty(),
                        onBack = { navController.popBackStack() },
                        onShare = { navController.navigate(Routes.share(it)) },
                        onEdit = { navController.navigate(Routes.voucherForm(voucherId = it)) },
                        onUsedNavigate = { filter ->
                            val value = filter ?: "wszystkie"
                            val hasWallet = runCatching { navController.getBackStackEntry(Routes.WALLET) }.getOrNull()
                            if (hasWallet != null) {
                                hasWallet.savedStateHandle[ARG_WALLET_FILTER] = value
                                navController.popBackStack(Routes.WALLET, inclusive = false)
                            } else {
                                // np. bon otwarty z deep linku bez portfela pod spodem
                                pendingWalletFilter = value
                                navController.navigate(Routes.WALLET) { popUpTo(0) { inclusive = true } }
                            }
                        },
                    )
                }
                composable(
                    route = Routes.SHARE,
                    arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType }),
                ) { entry ->
                    val idArg = entry.arguments?.getString(Routes.ARG_ID).orEmpty()
                    val ids = idArg.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    ShareScreen(
                        voucherIds = ids,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    route = Routes.SHARE_MULTI,
                    arguments = listOf(navArgument(Routes.ARG_IDS) { type = NavType.StringType }),
                ) { entry ->
                    val idsArg = entry.arguments?.getString(Routes.ARG_IDS).orEmpty()
                    val ids = idsArg.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    ShareScreen(
                        voucherIds = ids,
                        onBack = { navController.popBackStack() },
                    )
                }
            }

            AnimatedVisibility(
                visible = scanVisible,
                enter = slideInVertically(navTween()) { it },
                // pod formularzem znika bez ruchu, przy zamykaniu zwija się w dół
                exit = if (scanOpen) fadeOut(navTween()) else slideOutVertically(navTween()) { it },
            ) {
                ScanScreen(
                    shutter = shutter,
                    onBack = { scanOpen = false },
                    onManualEntry = { navController.navigate(Routes.voucherForm(scanAttempted = false)) },
                    onScanned = { code, codeType, success, scanId ->
                        navController.navigate(
                            Routes.voucherForm(
                                code = code,
                                codeType = codeType,
                                scanSuccess = success,
                                scanAttempted = true,
                                scanId = scanId,
                            ),
                        )
                    },
                    onAppLink = { uri ->
                        scanOpen = false
                        mainViewModel.onLink(uri)
                    },
                )
            }
            BackHandler(enabled = scanVisible) { scanOpen = false }

            AnimatedVisibility(
                visible = hasBottomBar,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(navTween()) { it } + fadeIn(navTween()),
                exit = slideOutVertically(navTween()) { it } + fadeOut(navTween()),
            ) {
                KaucBottomBar(
                    selected = lastTab.takeIf { !scanVisible },
                    shutter = shutter,
                    onTabSelected = onTab,
                    onScan = onScan,
                )
            }

            KaucToastHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding(),
                bottomPadding = if (hasBottomBar) 84.dp else 16.dp,
            )
        }
    }

    val needsNewTrainingConsent by mainViewModel.needsNewTrainingConsent.collectAsStateWithLifecycle()
    if (needsNewTrainingConsent && session != null && activeTab != null && !scanVisible) {
        TrainingConsentDialog(
            onDismiss = { mainViewModel.answerTrainingConsent(false) },
            onConfirm = { mainViewModel.answerTrainingConsent(true) },
            renewed = true,
        )
    }

    // Bramka profilu i deep link. Czeka na zalogowanie (ekrany LOGIN/REGISTER same przejda na WALLET,
    // po czym zmiana currentRoute uruchomi efekt ponownie), potem profil, dopiero potem link.
    LaunchedEffect(session, profileComplete, profileKnown, pendingLink, currentRoute) {
        if (session == null) return@LaunchedEffect
        val route = navController.currentDestination?.route ?: return@LaunchedEffect
        if (route == Routes.LOGIN || route == Routes.REGISTER) return@LaunchedEffect
        if (!profileComplete) {
            if (route != Routes.PROFILE_COMPLETE) {
                navController.navigate(Routes.PROFILE_COMPLETE) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
            return@LaunchedEffect
        }
        if (route == Routes.PROFILE_COMPLETE) return@LaunchedEffect
        // Profil jeszcze nieznany (zimny start, /ja w drodze) - link zostaje w kolejce.
        if (!profileKnown) return@LaunchedEffect
        if (pendingLink != null) scanOpen = false
        when (val link = mainViewModel.consumePendingLink()) {
            is PendingLink.AddShared ->
                navController.navigate(Routes.addShared(link.token, link.bonId)) { launchSingleTop = true }
            is PendingLink.JoinGroup ->
                navController.navigate(Routes.groupJoin(link.code)) {
                    popUpTo(Routes.WALLET)
                    launchSingleTop = true
                }
            is PendingLink.AddFriend ->
                navController.navigate(Routes.friendInvite(link.code)) {
                    popUpTo(Routes.WALLET)
                    launchSingleTop = true
                }
            null -> Unit
        }
    }
}
