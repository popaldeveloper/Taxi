package com.example.data.i18n

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.RouteCode
import com.example.data.model.VehicleClass

object AppStrings {
    fun pick(lang: AppLanguage, en: String, ur: String): String =
        if (lang == AppLanguage.UR) ur else en

    @Composable
    fun routeTitle(code: RouteCode): String = when (code) {
        RouteCode.QUETTA_TO_KARACHI -> stringResource(R.string.route_quetta_to_karachi)
        RouteCode.KARACHI_TO_QUETTA -> stringResource(R.string.route_karachi_to_quetta)
    }

    @Composable
    fun vehicleClassLabel(vc: VehicleClass): String = when (vc) {
        VehicleClass.STANDARD -> stringResource(R.string.vehicle_class_standard)
        VehicleClass.EXECUTIVE -> stringResource(R.string.vehicle_class_executive)
        VehicleClass.SUV -> stringResource(R.string.vehicle_class_suv)
    }

    @Composable
    fun vehicleClassDesc(vc: VehicleClass): String = when (vc) {
        VehicleClass.STANDARD -> stringResource(R.string.vehicle_class_standard_desc)
        VehicleClass.EXECUTIVE -> stringResource(R.string.vehicle_class_executive_desc)
        VehicleClass.SUV -> stringResource(R.string.vehicle_class_suv_desc)
    }

    @Composable
    fun bookingStatusLabel(status: BookingStatus): String = when (status) {
        BookingStatus.PENDING -> stringResource(R.string.booking_status_pending)
        BookingStatus.ASSIGNED -> stringResource(R.string.booking_status_assigned)
        BookingStatus.IN_PROGRESS -> stringResource(R.string.booking_status_in_progress)
        BookingStatus.COMPLETED -> stringResource(R.string.booking_status_completed)
        BookingStatus.CANCELLED -> stringResource(R.string.booking_status_cancelled)
    }

    @Composable
    fun verificationLabel(status: DriverVerificationStatus): String = when (status) {
        DriverVerificationStatus.PENDING -> stringResource(R.string.verification_pending)
        DriverVerificationStatus.APPROVED -> stringResource(R.string.verification_approved)
        DriverVerificationStatus.REJECTED -> stringResource(R.string.verification_rejected)
    }

    @Composable
    fun appTitle(): String = stringResource(R.string.app_name)

    @Composable
    fun passengerApp(): String = stringResource(R.string.role_passenger)

    @Composable
    fun driverApp(): String = stringResource(R.string.role_driver)

    @Composable
    fun adminPanel(): String = stringResource(R.string.role_admin)

    @Composable
    fun navBookRide(): String = stringResource(R.string.nav_book)

    @Composable
    fun navMyTrips(): String = stringResource(R.string.nav_trips)

    @Composable
    fun navHistory(): String = stringResource(R.string.nav_history)

    @Composable
    fun navProfile(): String = stringResource(R.string.nav_profile)

    @Composable
    fun navDriverJobs(): String = stringResource(R.string.nav_driver_requests)

    @Composable
    fun navDriverEarnings(): String = stringResource(R.string.nav_driver_earnings)

    @Composable
    fun navDriverDocs(): String = stringResource(R.string.nav_driver_docs)

    @Composable
    fun navAdminOverview(): String = stringResource(R.string.nav_admin_overview)

    @Composable
    fun navAdminBookings(): String = stringResource(R.string.nav_admin_bookings)

    @Composable
    fun navAdminFleet(): String = stringResource(R.string.nav_admin_fleet)

    @Composable
    fun navAdminFinance(): String = stringResource(R.string.nav_admin_finance)

    @Composable
    fun highwayNote(): String = stringResource(R.string.highway_note)

    @Composable
    fun cashOnlyNote(): String = stringResource(R.string.cash_only_note)
}
