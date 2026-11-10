package pl.kaucjuz.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import pl.kaucjuz.app.R
import pl.kaucjuz.app.ui.MainViewModel
import pl.kaucjuz.app.ui.components.BottomTab
import pl.kaucjuz.app.ui.components.KaucToastHost
import pl.kaucjuz.app.ui.components.LocalToastHostState
import pl.kaucjuz.app.ui.screens.login.LoginScreen
import pl.kaucjuz.app.ui.screens.register.RegisterScreen
import pl.kaucjuz.app.ui.screens.scan.ScanScreen
import pl.kaucjuz.app.ui.screens.settings.SettingsScreen
import pl.kaucjuz.app.ui.screens.share.ShareScreen
import pl.kaucjuz.app.ui.screens.shared.SharedScreen
import pl.kaucjuz.app.ui.screens.stats.StatsScreen
import pl.kaucjuz.app.ui.screens.voucher.VoucherScreen
import pl.kaucjuz.app.ui.screens.voucherform.VoucherFormScreen
import pl.kaucjuz.app.ui.screens.wallet.WalletScreen

private fun BottomTab.route() = when (this) {
    BottomTab.WALLET -> Routes.WALLET
    BottomTab.STATS -> Routes.STATS
    BottomTab.SHARED -> Routes.SHARED
    BottomTab.SETTINGS -> Routes.SETTINGS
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
    val snackbarHostState = remember { SnackbarHostState() }
    val expiredMessage = stringResource(R.string.session_expired_message)

    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    val hasBottomBar = currentRoute in setOf(Routes.WALLET, Routes.STATS, Routes.SHARED, Routes.SETTINGS)

    // Reakcja na wygaśnięcie sesji (401 z backendu) - toast informacyjny
    LaunchedEffect(Unit) {
        mainViewModel.sessionExpired.collect {
            snackbarHostState.showSnackbar(expiredMessage)
        }
    }

    // Bramka sesji: gdy sesja stanie się null (wylogowanie lub 401), powrót do logowania z wyczyszczonym stosem
    LaunchedEffect(session) {
        if (session == null) {
            val destination = navController.currentDestination?.route
            if (destination != null && destination != Routes.LOGIN && destination != Routes.REGISTER) {
                navController.navigate(Routes.LOGIN) {
                    popUpTo(0) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    val onTab: (BottomTab) -> Unit = { navController.switchTab(it) }
    val onScan: () -> Unit = { navController.navigate(Routes.SCAN) { launchSingleTop = true } }

    CompositionLocalProvider(LocalToastHostState provides snackbarHostState) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = mainViewModel.startDestination,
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
                composable(Routes.WALLET) {
                    WalletScreen(
                        onTabSelected = onTab,
                        onScan = onScan,
                        onOpenVoucher = { navController.navigate(Routes.voucher(it)) },
                        onOpenSettings = { navController.switchTab(BottomTab.SETTINGS) },
                    )
                }
                composable(Routes.STATS) { StatsScreen(onTabSelected = onTab, onScan = onScan) }
                composable(Routes.SHARED) { SharedScreen(onTabSelected = onTab, onScan = onScan) }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onTabSelected = onTab,
                        onScan = onScan,
                        onLoggedOut = {
                            navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                        },
                    )
                }
                composable(Routes.SCAN) {
                    ScanScreen(
                        onBack = { navController.popBackStack() },
                        onManualEntry = {
                            navController.navigate(Routes.voucherForm(scanAttempted = false))
                        },
                        onScanned = { code, codeType, success ->
                            navController.navigate(
                                Routes.voucherForm(
                                    code = code,
                                    codeType = codeType,
                                    scanSuccess = success,
                                    scanAttempted = true,
                                )
                            )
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
                    ),
                ) {
                    VoucherFormScreen(
                        onBack = { navController.popBackStack() },
                        onSaved = { navController.popBackStack(Routes.WALLET, inclusive = false) },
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
                    )
                }
                composable(
                    route = Routes.SHARE,
                    arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.StringType }),
                ) { entry ->
                    ShareScreen(
                        voucherId = entry.arguments?.getString(Routes.ARG_ID).orEmpty(),
                        onBack = { navController.popBackStack() },
                    )
                }
            }

            KaucToastHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding(),
                bottomPadding = if (hasBottomBar) 92.dp else 16.dp,
            )
        }
    }
}
