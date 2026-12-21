package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.AuthManager
import com.example.data.FirebaseManager
import com.example.ui.AppViewModel
import com.example.ui.DashboardScreen
import com.example.ui.FloorPlanScreen
import com.example.ui.KojeDetailScreen
import com.example.ui.LoginScreen
import com.example.ui.RezervaceDetailScreen
import com.example.ui.RezervaceScreen
import com.example.ui.SkladDetailScreen
import com.example.ui.SkladyScreen
import com.example.ui.SmlouvyScreen
import com.example.ui.UdalostiScreen
import com.example.ui.ZakazkaDetailScreen
import com.example.ui.ZakazkyScreen
import com.example.ui.theme.AppTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseManager.ensureInitialized(this)
        enableEdgeToEdge()
        setContent {
            AppTheme {
                MiniskladyAppRoot(application = application)
            }
        }
    }
}

@Composable
private fun MiniskladyAppRoot(application: Application) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            firebaseUser = auth.currentUser
            AuthManager.syncFromFirebaseUser(context, auth.currentUser)
        }
        Firebase.auth.addAuthStateListener(listener)
        AuthManager.syncFromFirebaseUser(context, Firebase.auth.currentUser)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val signedInUser = firebaseUser
    if (signedInUser == null) {
        LoginScreen(
            onLoginSuccess = {
                firebaseUser = Firebase.auth.currentUser
                AuthManager.syncFromFirebaseUser(context, firebaseUser)
            }
        )
    } else {
        val uid = signedInUser.uid
        key(uid) {
            val viewModel: AppViewModel = viewModel(
                key = uid,
                factory = AppViewModel.provideFactory(application, uid)
            )
            AuthenticatedAppNavigation(
                viewModel = viewModel,
                onSignOut = {
                    AuthManager.signOut(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedAppNavigation(
    viewModel: AppViewModel,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()

    val navigateToAgenda: (com.example.ui.MainAgendaTab) -> Unit = { tab ->
        val targetRoute = when (tab) {
            com.example.ui.MainAgendaTab.ZAKAZNICI -> "rezervace"
            com.example.ui.MainAgendaTab.KOJE -> "dashboard"
            com.example.ui.MainAgendaTab.ZAKAZKY -> "zakazky"
            com.example.ui.MainAgendaTab.MAPA -> "floor_plan"
            com.example.ui.MainAgendaTab.SMLOUVY -> "smlouvy"
        }
        val currentRoute = navController.currentDestination?.route
        if (currentRoute != targetRoute) {
            navController.navigate(targetRoute) {
                popUpTo("dashboard") { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    NavHost(navController = navController, startDestination = "dashboard") {
        composable("dashboard") {
            DashboardScreen(
                viewModel = viewModel,
                onNavigateToDetail = { kojeId ->
                    if (kojeId != null) {
                        navController.navigate("detail/$kojeId")
                    } else {
                        navController.navigate("detail/-1")
                    }
                },
                onNavigateToUdalosti = {
                    navController.navigate("udalosti")
                },
                onNavigateToRezervace = {
                    navigateToAgenda(com.example.ui.MainAgendaTab.ZAKAZNICI)
                },
                onNavigateToSklady = {
                    navController.navigate("sklady")
                },
                onNavigateToFloorPlan = {
                    navigateToAgenda(com.example.ui.MainAgendaTab.MAPA)
                },
                onNavigateToSmlouvy = { kojeId ->
                    if (kojeId.isNullOrBlank()) {
                        navigateToAgenda(com.example.ui.MainAgendaTab.SMLOUVY)
                    } else {
                        navController.navigate("smlouvy/$kojeId")
                    }
                },
                onNavigateToZakazky = {
                    navigateToAgenda(com.example.ui.MainAgendaTab.ZAKAZKY)
                },
                onSelectAgenda = navigateToAgenda,
                onLogout = onSignOut
            )
        }

        composable("floor_plan") {
            FloorPlanScreen(
                viewModel = viewModel,
                onNavigateToDetail = { kojeId ->
                    if (kojeId != null) {
                        navController.navigate("detail/$kojeId")
                    } else {
                        navController.navigate("detail/-1")
                    }
                },
                onSelectAgenda = navigateToAgenda,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("sklady") {
            SkladyScreen(
                viewModel = viewModel,
                onNavigateToDetail = { skladId ->
                    if (skladId != null) {
                        navController.navigate("sklad_detail/$skladId")
                    } else {
                        navController.navigate("sklad_detail/-1")
                    }
                },
                onNavigateToKoje = {
                    navController.navigate("dashboard") {
                        popUpTo("dashboard") { inclusive = true }
                    }
                },
                onNavigateToRezervace = {
                    navController.navigate("rezervace")
                },
                onNavigateToUdalosti = {
                    navController.navigate("udalosti")
                }
            )
        }

        composable(
            "sklad_detail/{skladId}",
            arguments = listOf(navArgument("skladId") { type = NavType.StringType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("skladId")
            val cleanId = if (id == null || id == "-1" || id == "new" || id.isBlank()) null else id
            SkladDetailScreen(
                skladId = cleanId,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            "detail/{kojeId}",
            arguments = listOf(navArgument("kojeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("kojeId")
            val cleanId = if (id == null || id == "-1" || id == "new" || id.isBlank()) null else id
            KojeDetailScreen(
                kojeId = cleanId,
                viewModel = viewModel,
                onNavigateToCreateZakazka = { kId, rId ->
                    val kParam = kId.orEmpty()
                    val rParam = rId.orEmpty()
                    navController.navigate("zakazka_new?kojeId=$kParam&rezervaceId=$rParam")
                },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("smlouvy") {
            SmlouvyScreen(
                viewModel = viewModel,
                initialKojeId = null,
                onSelectAgenda = navigateToAgenda,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            "smlouvy/{kojeId}",
            arguments = listOf(navArgument("kojeId") { type = NavType.StringType })
        ) { backStackEntry ->
            val kId = backStackEntry.arguments?.getString("kojeId")
            SmlouvyScreen(
                viewModel = viewModel,
                initialKojeId = kId,
                onSelectAgenda = navigateToAgenda,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("udalosti") {
            UdalostiScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("rezervace") {
            RezervaceScreen(
                viewModel = viewModel,
                onNavigateToDetail = { rezervaceId ->
                    navController.navigate("rezervace_detail/$rezervaceId")
                },
                onSelectAgenda = navigateToAgenda,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            "rezervace_detail/{rezervaceId}",
            arguments = listOf(navArgument("rezervaceId") { type = NavType.StringType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("rezervaceId")
            RezervaceDetailScreen(
                rezervaceId = id,
                viewModel = viewModel,
                onNavigateToKojeDetail = { kojeId ->
                    navController.navigate("detail/$kojeId")
                },
                onNavigateToCreateZakazka = { kId, rId ->
                    val kParam = kId.orEmpty()
                    val rParam = rId.orEmpty()
                    navController.navigate("zakazka_new?kojeId=$kParam&rezervaceId=$rParam")
                },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable("zakazky") {
            ZakazkyScreen(
                viewModel = viewModel,
                onNavigateToDetail = { zakId ->
                    navController.navigate("zakazka_detail/$zakId")
                },
                onNavigateToNewZakazka = { kId, rId ->
                    val kParam = kId.orEmpty()
                    val rParam = rId.orEmpty()
                    navController.navigate("zakazka_new?kojeId=$kParam&rezervaceId=$rParam")
                },
                onSelectAgenda = navigateToAgenda,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            "zakazka_detail/{zakazkaId}",
            arguments = listOf(navArgument("zakazkaId") { type = NavType.StringType })
        ) { backStackEntry ->
            val zId = backStackEntry.arguments?.getString("zakazkaId")
            ZakazkaDetailScreen(
                zakazkaId = zId,
                viewModel = viewModel,
                onNavigateToMap = { navController.navigate("floor_plan") },
                onNavigateToSmlouvy = { navController.navigate("smlouvy") },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            "zakazka_new?kojeId={kojeId}&rezervaceId={rezervaceId}",
            arguments = listOf(
                navArgument("kojeId") { type = NavType.StringType; defaultValue = "" },
                navArgument("rezervaceId") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStackEntry ->
            val kId = backStackEntry.arguments?.getString("kojeId")?.takeIf { it.isNotBlank() }
            val rId = backStackEntry.arguments?.getString("rezervaceId")?.takeIf { it.isNotBlank() }
            ZakazkaDetailScreen(
                zakazkaId = null,
                initialKojeId = kId,
                initialRezervaceId = rId,
                viewModel = viewModel,
                onNavigateToMap = { navController.navigate("floor_plan") },
                onNavigateToSmlouvy = { navController.navigate("smlouvy") },
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
