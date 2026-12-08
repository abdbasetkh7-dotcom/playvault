package com.example.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.ApkDownloadManager
import com.example.data.GameRepository
import com.example.data.isAdminUser
import com.example.data.signOut
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.GameDetailsScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.StoreScreen
import com.example.viewmodel.StoreViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_STORE = "store"
const val ROUTE_GAME_DETAILS = "game_details/{gameId}"
const val ROUTE_ADMIN = "admin"

@Composable
fun PlayVaultApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        LoginScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = signedInUser.uid
        val email = signedInUser.email
        val isAdmin = isAdminUser(signedInUser)

        key(uid) {
            AuthenticatedStoreFlow(
                currentUserId = uid,
                currentUserEmail = email,
                isAdmin = isAdmin
            )
        }
    }
}

@Composable
private fun AuthenticatedStoreFlow(
    currentUserId: String,
    currentUserEmail: String?,
    isAdmin: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()

    val storeViewModel: StoreViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StoreViewModel(
                    repository = GameRepository(db),
                    downloadManager = ApkDownloadManager(app),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    isAdmin = isAdmin
                )
            }
        }
    )

    NavHost(
        navController = navController,
        startDestination = ROUTE_STORE
    ) {
        composable(ROUTE_STORE) {
            StoreScreen(
                viewModel = storeViewModel,
                onGameClick = { game ->
                    navController.navigate("game_details/${Uri.encode(game.id)}")
                },
                onAdminDashboardClick = {
                    if (isAdmin) {
                        navController.navigate(ROUTE_ADMIN)
                    }
                },
                onSignOutClick = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }

        composable(
            route = ROUTE_GAME_DETAILS,
            arguments = listOf(navArgument("gameId") { type = NavType.StringType })
        ) { backStackEntry ->
            val gameId = backStackEntry.arguments?.getString("gameId").orEmpty()
            GameDetailsScreen(
                gameId = gameId,
                viewModel = storeViewModel,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(ROUTE_ADMIN) {
            AdminDashboardScreen(
                viewModel = storeViewModel,
                onBackClick = { navController.popBackStack() }
            )
        }
    }
}
