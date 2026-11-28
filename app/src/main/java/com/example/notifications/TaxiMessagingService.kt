package com.example.notifications

import android.util.Log
import com.example.data.local.LanguagePreferences
import com.example.data.model.AppLanguage
import com.example.data.remote.TaxiRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TaxiMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM registration token refreshed")
        if (token.isBlank() || Firebase.auth.currentUser == null) return
        serviceScope.launch {
            runCatching {
                TaxiRepository(applicationContext).syncFcmToken(token)
            }.onFailure { err ->
                Log.w(TAG, "Failed to sync refreshed FCM token", err)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        serviceScope.launch {
            val language = runCatching {
                LanguagePreferences(applicationContext).languageFlow.first()
            }.getOrDefault(AppLanguage.EN)

            TripNotificationHelper.handleFcmPayload(
                context = applicationContext,
                data = message.data,
                fallbackTitle = message.notification?.title,
                fallbackBody = message.notification?.body,
                language = language
            )
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "TaxiMessagingService"
    }
}
