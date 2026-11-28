package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.RouteCode
import com.example.data.model.TaxiBooking
import com.example.data.model.safeEnum
import com.example.ui.components.formatPkr

data class TripAlertContent(
    val bookingId: String,
    val statusKey: String,
    val titleEn: String,
    val titleUr: String,
    val bodyEn: String,
    val bodyUr: String
)

object TripStatusTransitionTracker {
    /**
     * Compares previous booking statuses with the latest snapshot and produces
     * real-time passenger alerts only when a booking is newly confirmed or changes status.
     * Returns (updatedStatusMap, alertsToShow). Passing null for previousById seeds
     * the baseline without spamming notifications on initial load.
     */
    fun detectTripAlerts(
        previousById: Map<String, BookingStatus>?,
        currentBookings: List<TaxiBooking>
    ): Pair<Map<String, BookingStatus>, List<TripAlertContent>> {
        val currentMap = currentBookings.associate { booking ->
            booking.id to safeEnum(booking.status, BookingStatus.PENDING)
        }
        if (previousById == null) {
            return currentMap to emptyList()
        }

        val alerts = mutableListOf<TripAlertContent>()
        currentBookings.forEach { booking ->
            if (booking.id.isBlank()) return@forEach
            val prevStatus = previousById[booking.id]
            val currStatus = safeEnum(booking.status, BookingStatus.PENDING)
            val shouldNotify = when {
                prevStatus == null && (currStatus == BookingStatus.PENDING || currStatus == BookingStatus.ASSIGNED) -> true
                prevStatus != null && prevStatus != currStatus -> true
                else -> false
            }
            if (shouldNotify) {
                alerts += TripNotificationHelper.buildAlertForBooking(booking, currStatus)
            }
        }
        return currentMap to alerts
    }
}

object TripNotificationHelper {
    const val CHANNEL_ID = "trip_updates_channel"
    const val CHANNEL_ANNOUNCEMENTS_ID = "announcements_channel"
    const val EXTRA_BOOKING_ID = "extra_booking_id"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val tripChannel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_trip_updates_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_trip_updates_desc)
                    enableVibration(true)
                }
                manager.createNotificationChannel(tripChannel)
            }
            if (manager.getNotificationChannel(CHANNEL_ANNOUNCEMENTS_ID) == null) {
                val promoChannel = NotificationChannel(
                    CHANNEL_ANNOUNCEMENTS_ID,
                    context.getString(R.string.notification_channel_announcements_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.notification_channel_announcements_desc)
                }
                manager.createNotificationChannel(promoChannel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildAlertForBooking(
        booking: TaxiBooking,
        status: BookingStatus = safeEnum(booking.status, BookingStatus.PENDING)
    ): TripAlertContent {
        val route = safeEnum(booking.routeCode, RouteCode.QUETTA_TO_KARACHI)
        val routeEn = if (route == RouteCode.QUETTA_TO_KARACHI) "Quetta → Karachi" else "Karachi → Quetta"
        val routeUr = if (route == RouteCode.QUETTA_TO_KARACHI) "کوئٹہ ← کراچی" else "کراچی ← کوئٹہ"
        val pickupShort = booking.pickupAddress.substringBefore(",").ifBlank { routeEn }
        val dropoffShort = booking.dropoffAddress.substringBefore(",").ifBlank { routeEn }
        val driverEn = booking.driverName.ifBlank { "Your verified driver" }
        val driverUr = booking.driverName.ifBlank { "آپ کا تصدیق شدہ ڈرائیور" }
        val carSummary = booking.vehicleSummary.ifBlank { "Private Sedan" }
        val shortCode = booking.id.takeLast(6).ifBlank { "TRIP" }.uppercase()

        return when (status) {
            BookingStatus.PENDING -> TripAlertContent(
                bookingId = booking.id,
                statusKey = "PENDING",
                titleEn = "Booking Confirmed (#$shortCode)",
                titleUr = "بکنگ کی تصدیق ہو گئی (#$shortCode)",
                bodyEn = "Your $routeEn ride ($pickupShort → $dropoffShort) on ${booking.travelDate} ${booking.travelTime} is confirmed. Fare: ${formatPkr(booking.farePkr)}.",
                bodyUr = "آپ کا $routeUr سفر (${booking.travelDate} ${booking.travelTime}) بک ہو گیا ہے۔ کرایہ: ${formatPkr(booking.farePkr)}۔"
            )

            BookingStatus.ASSIGNED -> TripAlertContent(
                bookingId = booking.id,
                statusKey = "ASSIGNED",
                titleEn = "Driver Assigned • $driverEn",
                titleUr = "ڈرائیور مقرر ہو گیا • $driverUr",
                bodyEn = "$driverEn ($carSummary) is assigned for your $routeEn trip on ${booking.travelDate} ${booking.travelTime}.",
                bodyUr = "$driverUr ($carSummary) کو آپ کے $routeUr سفر (${booking.travelDate} ${booking.travelTime}) کے لیے مقرر کر دیا گیا ہے۔"
            )

            BookingStatus.IN_PROGRESS -> TripAlertContent(
                bookingId = booking.id,
                statusKey = "IN_PROGRESS",
                titleEn = "Driver Arrived • Trip Started",
                titleUr = "ڈرائیور پہنچ گیا • سفر شروع",
                bodyEn = "$driverEn has arrived at $pickupShort and started your $routeEn journey.",
                bodyUr = "$driverUr پک اپ مقام پر پہنچ گیا ہے اور آپ کا $routeUr سفر شروع ہو چکا ہے۔"
            )

            BookingStatus.COMPLETED -> TripAlertContent(
                bookingId = booking.id,
                statusKey = "COMPLETED",
                titleEn = "Trip Completed (#$shortCode)",
                titleUr = "سفر مکمل ہو گیا (#$shortCode)",
                bodyEn = "Arrived safely! Cash fare ${formatPkr(booking.farePkr)} settled. Open My Trips to rate $driverEn.",
                bodyUr = "آپ بحفاظت پہنچ گئے! نقد کرایہ ${formatPkr(booking.farePkr)} ادا ہو گیا۔ ڈرائیور کو ریٹنگ دیں۔"
            )

            BookingStatus.CANCELLED -> {
                val reasonSuffix = booking.cancellationReason.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                TripAlertContent(
                    bookingId = booking.id,
                    statusKey = "CANCELLED",
                    titleEn = "Booking Cancelled (#$shortCode)",
                    titleUr = "بکنگ منسوخ ہو گئی (#$shortCode)",
                    bodyEn = "Your $routeEn trip #$shortCode was cancelled$reasonSuffix.",
                    bodyUr = "آپ کا $routeUr سفر #$shortCode منسوخ کر دیا گیا ہے$reasonSuffix۔"
                )
            }
        }
    }

    fun handleFcmPayload(
        context: Context,
        data: Map<String, String>,
        fallbackTitle: String? = null,
        fallbackBody: String? = null,
        language: AppLanguage = AppLanguage.EN
    ) {
        val bookingId = data["bookingId"].orEmpty()
        val rawStatus = (data["tripStatus"] ?: data["status"] ?: data["type"]).orEmpty().uppercase()
        val driverName = data["driverName"].orEmpty()
        val vehicleSummary = data["vehicleSummary"].orEmpty()
        val routeText = data["route"].orEmpty().ifBlank { "Quetta ↔ Karachi" }

        val alertFromStatus: TripAlertContent? = when (rawStatus) {
            "BOOKING_CONFIRMED", "PENDING" -> TripAlertContent(
                bookingId = bookingId,
                statusKey = "PENDING",
                titleEn = data["titleEn"] ?: data["title"] ?: "Booking Confirmed",
                titleUr = data["titleUr"] ?: "بکنگ کی تصدیق ہو گئی",
                bodyEn = data["bodyEn"] ?: data["body"] ?: "Your $routeText ride is confirmed. Matching you with a verified driver.",
                bodyUr = data["bodyUr"] ?: "آپ کا سفر بک ہو گیا ہے۔ تصدیق شدہ ڈرائیور مقرر کیا جا رہا ہے۔"
            )

            "DRIVER_ASSIGNED", "ASSIGNED" -> TripAlertContent(
                bookingId = bookingId,
                statusKey = "ASSIGNED",
                titleEn = data["titleEn"] ?: data["title"] ?: if (driverName.isNotBlank()) "Driver Assigned • $driverName" else "Driver Assigned",
                titleUr = data["titleUr"] ?: "ڈرائیور مقرر ہو گیا",
                bodyEn = data["bodyEn"] ?: data["body"] ?: "${driverName.ifBlank { "Your driver" }} (${vehicleSummary.ifBlank { "Verified Car" }}) confirmed your $routeText booking.",
                bodyUr = data["bodyUr"] ?: "${driverName.ifBlank { "آپ کا ڈرائیور" }} نے آپ کی بکنگ قبول کر لی ہے۔"
            )

            "DRIVER_ARRIVED", "ARRIVED", "IN_PROGRESS" -> TripAlertContent(
                bookingId = bookingId,
                statusKey = "IN_PROGRESS",
                titleEn = data["titleEn"] ?: data["title"] ?: "Driver Arrived • Trip Started",
                titleUr = data["titleUr"] ?: "ڈرائیور پہنچ گیا • سفر شروع",
                bodyEn = data["bodyEn"] ?: data["body"] ?: "${driverName.ifBlank { "Your driver" }} has arrived at pickup and started your $routeText trip.",
                bodyUr = data["bodyUr"] ?: "${driverName.ifBlank { "آپ کا ڈرائیور" }} پک اپ پر پہنچ گیا ہے اور سفر شروع ہو چکا ہے۔"
            )

            "COMPLETED" -> TripAlertContent(
                bookingId = bookingId,
                statusKey = "COMPLETED",
                titleEn = data["titleEn"] ?: data["title"] ?: "Trip Completed",
                titleUr = data["titleUr"] ?: "سفر مکمل ہو گیا",
                bodyEn = data["bodyEn"] ?: data["body"] ?: "Your $routeText trip is complete. Please rate your driver.",
                bodyUr = data["bodyUr"] ?: "آپ کا سفر مکمل ہو گیا ہے۔ براہ کرم ڈرائیور کو ریٹنگ دیں۔"
            )

            "CANCELLED" -> TripAlertContent(
                bookingId = bookingId,
                statusKey = "CANCELLED",
                titleEn = data["titleEn"] ?: data["title"] ?: "Booking Cancelled",
                titleUr = data["titleUr"] ?: "بکنگ منسوخ ہو گئی",
                bodyEn = data["bodyEn"] ?: data["body"] ?: "Your $routeText booking has been cancelled.",
                bodyUr = data["bodyUr"] ?: "آپ کی بکنگ منسوخ کر دی گئی ہے۔"
            )

            else -> null
        }

        val title = when {
            alertFromStatus != null -> if (language == AppLanguage.UR) alertFromStatus.titleUr else alertFromStatus.titleEn
            !data["title"].isNullOrBlank() -> data["title"]!!
            !fallbackTitle.isNullOrBlank() -> fallbackTitle
            else -> "Quetta Karachi Taxi"
        }
        val body = when {
            alertFromStatus != null -> if (language == AppLanguage.UR) alertFromStatus.bodyUr else alertFromStatus.bodyEn
            !data["body"].isNullOrBlank() -> data["body"]!!
            !fallbackBody.isNullOrBlank() -> fallbackBody
            else -> "You have a real-time trip status update."
        }

        val targetChannel = if (alertFromStatus != null) CHANNEL_ID else CHANNEL_ANNOUNCEMENTS_ID
        val notifId = "${bookingId}_${rawStatus}_${System.currentTimeMillis() / 1000L}".hashCode()
        showTripStatusNotification(
            context = context,
            title = title,
            body = body,
            bookingId = bookingId,
            notificationId = notifId,
            channelId = targetChannel
        )
    }

    fun showTripAlert(
        context: Context,
        alert: TripAlertContent,
        language: AppLanguage
    ) {
        val title = if (language == AppLanguage.UR) alert.titleUr else alert.titleEn
        val body = if (language == AppLanguage.UR) alert.bodyUr else alert.bodyEn
        val notificationId = "${alert.bookingId}_${alert.statusKey}".hashCode()
        showTripStatusNotification(
            context = context,
            title = title,
            body = body,
            bookingId = alert.bookingId,
            notificationId = notificationId,
            channelId = CHANNEL_ID
        )
    }

    fun showTripStatusNotification(
        context: Context,
        title: String,
        body: String,
        bookingId: String = "",
        notificationId: Int = System.currentTimeMillis().toInt(),
        channelId: String = CHANNEL_ID
    ) {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (bookingId.isNotBlank()) {
                putExtra(EXTRA_BOOKING_ID, bookingId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = if (channelId == CHANNEL_ID) {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_taxi_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Ignored gracefully when notification permission is revoked at runtime
        }
    }
}
