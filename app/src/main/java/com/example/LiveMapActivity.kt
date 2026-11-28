package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.i18n.findActivity
import com.example.data.location.LiveTripLocation
import com.example.data.model.AppLanguage
import com.example.data.model.RouteCode
import com.example.data.model.safeEnum
import com.example.data.remote.LiveTrackingRepository
import com.example.ui.components.LiveCorridorMapCard
import com.example.ui.theme.AppBackgroundWhite
import com.example.ui.theme.AppCharcoal
import com.example.ui.theme.QuettaKarachiTaxiTheme
import com.example.ui.theme.TaxiYellow
import kotlinx.coroutines.flow.flowOf

class LiveMapActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

        val bookingId = intent.getStringExtra(EXTRA_BOOKING_ID).orEmpty()
        val routeCode = safeEnum(
            intent.getStringExtra(EXTRA_ROUTE_CODE),
            RouteCode.QUETTA_TO_KARACHI
        )
        val hasSosPin = intent.getBooleanExtra(EXTRA_HAS_SOS_PIN, false)
        val sosPin = if (hasSosPin) {
            intent.getDoubleExtra(EXTRA_SOS_LAT, 0.0) to intent.getDoubleExtra(EXTRA_SOS_LNG, 0.0)
        } else {
            null
        }
        val sosLabel = intent.getStringExtra(EXTRA_SOS_LABEL).orEmpty().ifBlank { "SOS Alert" }

        setContent {
            QuettaKarachiTaxiTheme {
                val liveRepo = remember { LiveTrackingRepository() }
                val liveLocationFlow = remember(bookingId) {
                    if (bookingId.isNotBlank()) {
                        liveRepo.observeTripLocation(bookingId)
                    } else {
                        flowOf<LiveTripLocation?>(null)
                    }
                }
                val liveLocation by liveLocationFlow.collectAsStateWithLifecycle(initialValue = null)
                val allLocations by remember {
                    if (bookingId.isBlank()) liveRepo.observeAllActiveTripLocations() else flowOf(emptyMap())
                }.collectAsStateWithLifecycle(initialValue = emptyMap())

                Scaffold(
                    containerColor = AppBackgroundWhite,
                    topBar = {
                        TopAppBar(
                            modifier = Modifier.statusBarsPadding(),
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = AppBackgroundWhite,
                                titleContentColor = AppCharcoal
                            ),
                            navigationIcon = {
                                IconButton(
                                    onClick = { finish() },
                                    modifier = Modifier.testTag("live_map_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.action_close),
                                        tint = AppCharcoal
                                    )
                                }
                            },
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                                        color = TaxiYellow,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocalTaxi,
                                            contentDescription = null,
                                            tint = AppCharcoal,
                                            modifier = Modifier.padding(6.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.live_map_title),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = AppCharcoal
                                    )
                                }
                            }
                        )
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiveCorridorMapCard(
                            language = AppLanguage.EN,
                            routeCode = routeCode,
                            liveLocation = liveLocation ?: allLocations.values.firstOrNull(),
                            extraMarkers = allLocations.values.toList(),
                            sosPin = sosPin,
                            sosLabel = sosLabel,
                            testTagPrefix = "fullscreen_live_map",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_BOOKING_ID = "extra_booking_id"
        const val EXTRA_ROUTE_CODE = "extra_route_code"
        const val EXTRA_HAS_SOS_PIN = "extra_has_sos_pin"
        const val EXTRA_SOS_LAT = "extra_sos_lat"
        const val EXTRA_SOS_LNG = "extra_sos_lng"
        const val EXTRA_SOS_LABEL = "extra_sos_label"

        fun launch(
            context: Context,
            bookingId: String,
            routeCode: RouteCode,
            sosPin: Pair<Double, Double>? = null,
            sosLabel: String = "SOS Alert"
        ) {
            val intent = Intent(context, LiveMapActivity::class.java).apply {
                putExtra(EXTRA_BOOKING_ID, bookingId)
                putExtra(EXTRA_ROUTE_CODE, routeCode.name)
                if (sosPin != null) {
                    putExtra(EXTRA_HAS_SOS_PIN, true)
                    putExtra(EXTRA_SOS_LAT, sosPin.first)
                    putExtra(EXTRA_SOS_LNG, sosPin.second)
                    putExtra(EXTRA_SOS_LABEL, sosLabel)
                }
            }
            val targetContext: Context = context.findActivity() ?: context
            if (targetContext !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { targetContext.startActivity(intent) }
        }
    }
}
