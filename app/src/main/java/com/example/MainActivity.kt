package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.data.i18n.ProvideAppLocale
import com.example.data.local.LanguagePreferences
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.data.remote.AdminRepository
import com.example.data.remote.LiveTrackingRepository
import com.example.data.remote.TaxiRepository
import com.example.notifications.TripNotificationHelper
import com.example.notifications.TripStatusTransitionTracker
import com.example.ui.admin.AdminShell
import com.example.ui.auth.AuthScreen
import com.example.ui.components.BrandTopHeader
import com.example.ui.driver.DriverShell
import com.example.ui.passenger.PassengerShell
import com.example.ui.theme.QuettaKarachiTaxiTheme
import com.example.ui.viewmodel.TaxiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TripNotificationHelper.ensureNotificationChannel(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        val launchBookingId = intent?.getStringExtra(TripNotificationHelper.EXTRA_BOOKING_ID)
            ?: intent?.getStringExtra("bookingId")
        setContent {
            QuettaKarachiTaxiTheme {
                AppContent(initialNotificationBookingId = launchBookingId)
            }
        }
    }
}

@Composable
fun AppContent(initialNotificationBookingId: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val languagePrefs = remember(context) { LanguagePreferences(context.applicationContext) }
    val language by languagePrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.EN)

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(200)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = { currentUser = Firebase.auth.currentUser },
            scope = scope
        )
    }

    ProvideAppLocale(language = language) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                language = language,
                onToggleLanguage = {
                    val next = if (language == AppLanguage.EN) AppLanguage.UR else AppLanguage.EN
                    scope.launch { languagePrefs.setLanguage(next) }
                },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            val email = user.email ?: ""
            val isVerifiedAdmin = email == "popaldeveloper@gmail.com" && user.isEmailVerified
            key(uid) {
                val viewModel: TaxiViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            TaxiViewModel(
                                taxiRepository = TaxiRepository(db),
                                adminRepository = AdminRepository(db),
                                languagePreferences = LanguagePreferences(app),
                                currentUserId = uid,
                                userEmail = email,
                                displayName = user.displayName ?: "Quetta Karachi User",
                                photoUrl = user.photoUrl?.toString(),
                                isVerifiedAdmin = isVerifiedAdmin,
                                liveTrackingRepository = LiveTrackingRepository()
                            )
                        }
                    }
                )
                AuthenticatedWorkspace(
                    viewModel = viewModel,
                    initialNotificationBookingId = initialNotificationBookingId,
                    onSignOut = {
                        signOutUser(credentialManager, scope) {
                            currentUser = null
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    viewModel: TaxiViewModel,
    initialNotificationBookingId: String?,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val language by viewModel.language.collectAsStateWithLifecycle()
    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val passengerBookingsState by viewModel.passengerBookings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var previousBookingStatuses by remember(viewModel.currentUserId) {
        mutableStateOf<Map<String, BookingStatus>?>(null)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled gracefully via TripNotificationHelper */ }

    LaunchedEffect(viewModel.currentUserId) {
        TripNotificationHelper.ensureNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !TripNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        runCatching {
            val messaging = FirebaseMessaging.getInstance()
            messaging.token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    viewModel.syncFcmToken(token)
                }
            }
            messaging.subscribeToTopic("all_users")
            messaging.subscribeToTopic("all_passengers")
        }
    }

    LaunchedEffect(passengerBookingsState, language) {
        val currentBookings = (passengerBookingsState as? UiState.Success)?.data ?: return@LaunchedEffect
        val (updatedMap, alerts) = TripStatusTransitionTracker.detectTripAlerts(
            previousById = previousBookingStatuses,
            currentBookings = currentBookings
        )
        previousBookingStatuses = updatedMap
        alerts.forEach { alert ->
            TripNotificationHelper.showTripAlert(
                context = context,
                alert = alert,
                language = language
            )
            viewModel.recordPassengerTripAlert(alert)
        }
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    ProvideAppLocale(language = language) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                BrandTopHeader(
                    language = language,
                    activeRole = activeRole,
                    onSelectRole = { viewModel.selectRole(it) },
                    onToggleLanguage = { viewModel.toggleLanguage() },
                    modifier = Modifier.statusBarsPadding()
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when (activeRole) {
                        UserRole.PASSENGER -> PassengerShell(
                            viewModel = viewModel,
                            language = language,
                            openTripsInitially = !initialNotificationBookingId.isNullOrBlank(),
                            onSignOut = onSignOut
                        )

                        UserRole.DRIVER -> DriverShell(
                            viewModel = viewModel,
                            language = language,
                            onSignOut = onSignOut
                        )

                        UserRole.ADMIN -> AdminShell(
                            viewModel = viewModel,
                            language = language,
                            onSwitchRole = { viewModel.selectRole(it) },
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }
}
