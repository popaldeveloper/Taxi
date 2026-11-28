package com.example.ui.components

import android.animation.ValueAnimator
import android.view.View
import android.view.animation.LinearInterpolator
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.maps.android.SphericalUtil
import java.util.WeakHashMap

object MarkerAnimator {

    private val runningAnimators = WeakHashMap<Marker, ValueAnimator>()

    /**
     * Smoothly animates [marker] from its current position to [toPosition].
     * Optionally rotates the marker smoothly toward [toBearing] (in degrees, 0..360)
     * and invokes [onPositionStep] each frame so a camera follow controller can track it.
     */
    fun animateMarker(
        marker: Marker,
        toPosition: LatLng,
        durationMs: Long = 1000L,
        toBearing: Float? = null,
        onPositionStep: ((LatLng) -> Unit)? = null
    ) {
        val fromPosition = marker.position
        if (fromPosition == toPosition) {
            if (toBearing != null) {
                marker.rotation = ((toBearing % 360f) + 360f) % 360f
            }
            return
        }

        // Cancel any in-flight animation on this marker to prevent jitter
        runningAnimators[marker]?.cancel()

        val startBearing = marker.rotation
        val shortestBearingDelta = toBearing?.let { shortestAngleDelta(startBearing, it) }

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = durationMs
            interpolator = LinearInterpolator()

            addUpdateListener { animation ->
                // Guard in case the marker was removed from the map mid-animation
                if (marker.tag == "REMOVED") {
                    cancel()
                    return@addUpdateListener
                }

                val fraction = animation.animatedFraction
                val interpolated = SphericalUtil.interpolate(
                    fromPosition,
                    toPosition,
                    fraction.toDouble()
                )
                marker.position = interpolated

                if (shortestBearingDelta != null) {
                    marker.rotation = ((startBearing + shortestBearingDelta * fraction) % 360f + 360f) % 360f
                }

                onPositionStep?.invoke(interpolated)
            }
        }

        runningAnimators[marker] = animator
        animator.start()
    }

    fun cancelAnimation(marker: Marker) {
        marker.tag = "REMOVED"
        runningAnimators.remove(marker)?.cancel()
    }

    // Computes shortest signed turn (-180..+180) so bearings don't spin 350° across 0°/360°
    internal fun shortestAngleDelta(from: Float, to: Float): Float {
        return ((to - from + 540f) % 360f) - 180f
    }
}

class CameraFollowController(
    private val googleMap: GoogleMap,
    private val recenterButton: View? = null,
    private val defaultZoom: Float = 15f,
    private val onFollowStateChanged: ((isFollowing: Boolean, hasFollowedMarker: Boolean) -> Unit)? = null
) {
    private var isFollowing = true
    private var followedMarker: Marker? = null
    private var lastCameraUpdateMs = 0L

    init {
        // Pause auto-follow whenever the user manually pans, zooms, or tilts
        googleMap.setOnCameraMoveStartedListener { reason ->
            if (reason == GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE) {
                setFollowing(false)
            }
        }

        // Re-enable auto-follow when the user clicks the optional View re-center button
        recenterButton?.setOnClickListener {
            recenter()
        }

        recenterButton?.visibility = View.GONE
        notifyState()
    }

    fun hasFollowedMarker(): Boolean = followedMarker != null

    fun isCurrentlyFollowing(): Boolean = isFollowing

    fun isSameFollowedMarker(marker: Marker?): Boolean = followedMarker == marker

    fun recenter() {
        followedMarker?.let { marker ->
            setFollowing(true)
            googleMap.animateCamera(
                CameraUpdateFactory.newLatLngZoom(marker.position, defaultZoom)
            )
        }
    }

    fun followMarker(marker: Marker?, enableFollow: Boolean = true) {
        followedMarker = marker
        setFollowing(enableFollow && marker != null)
        marker?.let {
            googleMap.animateCamera(
                CameraUpdateFactory.newLatLngZoom(it.position, defaultZoom)
            )
        }
    }

    fun clearFollowedMarkerIfMatches(marker: Marker) {
        if (followedMarker == marker) {
            followedMarker = null
            setFollowing(false)
        }
    }

    /**
     * Call inside your marker's animation frame callback or location update.
     * Throttles camera moves (~50-80ms) so high-frequency animator frames stay light.
     */
    fun onMarkerMoved(marker: Marker, position: LatLng, minIntervalMs: Long = 60L) {
        if (!isFollowing || marker != followedMarker) return

        val now = System.currentTimeMillis()
        if (now - lastCameraUpdateMs < minIntervalMs) return
        lastCameraUpdateMs = now

        googleMap.moveCamera(CameraUpdateFactory.newLatLng(position))
    }

    fun setFollowing(follow: Boolean) {
        isFollowing = follow
        recenterButton?.visibility = if (follow || followedMarker == null) View.GONE else View.VISIBLE
        notifyState()
    }

    private fun notifyState() {
        onFollowStateChanged?.invoke(isFollowing, followedMarker != null)
    }
}
