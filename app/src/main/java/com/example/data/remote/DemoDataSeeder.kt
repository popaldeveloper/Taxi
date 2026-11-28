package com.example.data.remote

import com.example.data.model.BookingStatus
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintStatus
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.FareRule
import com.example.data.model.RouteCode
import com.example.data.model.RouteInfo
import com.example.data.model.UserRole
import com.example.data.model.VehicleClass
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

object DefaultTaxiCatalog {
    val defaultRoutes = listOf(
        RouteInfo(
            id = "quetta_to_karachi",
            routeCode = RouteCode.QUETTA_TO_KARACHI.name,
            originEn = "Quetta",
            originUr = "کوئٹہ",
            destinationEn = "Karachi",
            destinationUr = "کراچی",
            distanceKm = 690L,
            estimatedHours = 9.5,
            active = true
        ),
        RouteInfo(
            id = "karachi_to_quetta",
            routeCode = RouteCode.KARACHI_TO_QUETTA.name,
            originEn = "Karachi",
            originUr = "کراچی",
            destinationEn = "Quetta",
            destinationUr = "کوئٹہ",
            distanceKm = 690L,
            estimatedHours = 9.5,
            active = true
        )
    )

    val defaultFares = listOf(
        FareRule(id = "quetta_to_karachi_standard", routeCode = RouteCode.QUETTA_TO_KARACHI.name, vehicleClass = VehicleClass.STANDARD.name, baseFarePkr = 18500L, commissionRate = 0.05),
        FareRule(id = "quetta_to_karachi_executive", routeCode = RouteCode.QUETTA_TO_KARACHI.name, vehicleClass = VehicleClass.EXECUTIVE.name, baseFarePkr = 24000L, commissionRate = 0.05),
        FareRule(id = "quetta_to_karachi_suv", routeCode = RouteCode.QUETTA_TO_KARACHI.name, vehicleClass = VehicleClass.SUV.name, baseFarePkr = 32000L, commissionRate = 0.05),
        FareRule(id = "karachi_to_quetta_standard", routeCode = RouteCode.KARACHI_TO_QUETTA.name, vehicleClass = VehicleClass.STANDARD.name, baseFarePkr = 18500L, commissionRate = 0.05),
        FareRule(id = "karachi_to_quetta_executive", routeCode = RouteCode.KARACHI_TO_QUETTA.name, vehicleClass = VehicleClass.EXECUTIVE.name, baseFarePkr = 24000L, commissionRate = 0.05),
        FareRule(id = "karachi_to_quetta_suv", routeCode = RouteCode.KARACHI_TO_QUETTA.name, vehicleClass = VehicleClass.SUV.name, baseFarePkr = 32000L, commissionRate = 0.05)
    )
}

class DemoDataSeeder(private val db: FirebaseFirestore) {

    suspend fun seedCatalogIfEmpty(): Result<Unit> = try {
        val currentUser = Firebase.auth.currentUser
            ?: throw IllegalStateException("Admin must be signed in.")
        val routesEmpty = db.collection("routes").limit(1).get().await().isEmpty
        val adminMissing = !db.collection("admins").document(currentUser.uid).get().await().exists()
        if (routesEmpty || adminMissing) {
            seedAdminCatalogAndDemoData()
        } else {
            Result.success(Unit)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "seedDemoData")
        Result.failure(e)
    }

    suspend fun seedAdminCatalogAndDemoData(): Result<Unit> = try {
        val currentUser = Firebase.auth.currentUser
            ?: throw IllegalStateException("Admin must be signed in.")
        val now = FieldValue.serverTimestamp()
        val safeAdminPassengerName = currentUser.displayName
            ?.trim()
            ?.take(80)
            ?.takeIf { it.length >= 2 }
            ?: "Zainab Tareen"

        val batch = db.batch()
        var writeCount = 0

        suspend fun setIfMissing(collection: String, docId: String, payload: Map<String, Any>) {
            val docRef = db.collection(collection).document(docId)
            if (!docRef.get().await().exists()) {
                batch.set(docRef, payload)
                writeCount++
            }
        }

        // 1. Admin record
        val adminRef = db.collection("admins").document(currentUser.uid)
        val adminSnap = adminRef.get().await()
        if (!adminSnap.exists()) {
            batch.set(
                adminRef,
                mapOf("uid" to currentUser.uid, "email" to (currentUser.email ?: ""), "updatedAt" to now)
            )
            writeCount++
        } else if (adminSnap.getString("email") != (currentUser.email ?: "")) {
            batch.update(
                adminRef,
                mapOf("email" to (currentUser.email ?: ""), "updatedAt" to now)
            )
            writeCount++
        }

        // 2. Routes
        for (route in DefaultTaxiCatalog.defaultRoutes) {
            setIfMissing(
                "routes",
                route.id,
                mapOf(
                    "routeCode" to route.routeCode,
                    "originEn" to route.originEn,
                    "originUr" to route.originUr,
                    "destinationEn" to route.destinationEn,
                    "destinationUr" to route.destinationUr,
                    "distanceKm" to route.distanceKm,
                    "estimatedHours" to route.estimatedHours,
                    "active" to route.active,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
        }

        // 3. Fare Settings (5% commission)
        for (fare in DefaultTaxiCatalog.defaultFares) {
            setIfMissing(
                "fareSettings",
                fare.id,
                mapOf(
                    "routeCode" to fare.routeCode,
                    "vehicleClass" to fare.vehicleClass,
                    "baseFarePkr" to fare.baseFarePkr,
                    "commissionRate" to fare.commissionRate,
                    "currency" to "PKR",
                    "active" to true,
                    "createdAt" to now,
                    "updatedAt" to now
                )
            )
        }

        // 4. Demo Drivers
        val demoDrivers = listOf(
            "demo_driver_1" to mapOf(
                "userId" to "demo_driver_1",
                "fullName" to "Bilal Ahmed Baloch",
                "phone" to "+923128844101",
                "city" to "Quetta",
                "cnicNumber" to "54400-8834120-1",
                "licenseNumber" to "QTA-44910",
                "vehicleId" to "demo_veh_1",
                "vehicleSummary" to "Toyota Corolla GLi • QTA-4821",
                "verificationStatus" to DriverVerificationStatus.APPROVED.name,
                "online" to true,
                "blocked" to false,
                "totalTrips" to 24L,
                "totalEarningsPkr" to 421800L,
                "rating" to 4.9,
                "ratingCount" to 10L,
                "ratingSum" to 49L,
                "createdAt" to now,
                "updatedAt" to now
            ),
            "demo_driver_2" to mapOf(
                "userId" to "demo_driver_2",
                "fullName" to "Tariq Mehmood",
                "phone" to "+923002291145",
                "city" to "Karachi",
                "cnicNumber" to "42201-7712904-3",
                "licenseNumber" to "KHI-88321",
                "vehicleId" to "demo_veh_2",
                "vehicleSummary" to "Honda Civic RS • KHI-9042",
                "verificationStatus" to DriverVerificationStatus.APPROVED.name,
                "online" to true,
                "blocked" to false,
                "totalTrips" to 19L,
                "totalEarningsPkr" to 433200L,
                "rating" to 4.8,
                "ratingCount" to 5L,
                "ratingSum" to 24L,
                "createdAt" to now,
                "updatedAt" to now
            ),
            "demo_driver_3" to mapOf(
                "userId" to "demo_driver_3",
                "fullName" to "Kamran Khan Kakar",
                "phone" to "+923337810293",
                "city" to "Quetta",
                "cnicNumber" to "54401-6642190-5",
                "licenseNumber" to "QTA-61209",
                "vehicleId" to "demo_veh_3",
                "vehicleSummary" to "Toyota Fortuner • QTA-7710",
                "verificationStatus" to DriverVerificationStatus.PENDING.name,
                "online" to false,
                "blocked" to false,
                "totalTrips" to 0L,
                "totalEarningsPkr" to 0L,
                "rating" to 5.0,
                "ratingCount" to 0L,
                "ratingSum" to 0L,
                "createdAt" to now,
                "updatedAt" to now
            )
        )
        for ((id, payload) in demoDrivers) {
            setIfMissing("drivers", id, payload)
        }

        // 5. Demo Vehicles
        val demoVehicles = listOf(
            "demo_veh_1" to mapOf(
                "userId" to "demo_driver_1",
                "driverId" to "demo_driver_1",
                "makeModel" to "Toyota Corolla GLi",
                "plateNumber" to "QTA-4821",
                "color" to "Pearl White",
                "year" to 2022L,
                "vehicleClass" to VehicleClass.STANDARD.name,
                "seats" to 4L,
                "acAvailable" to true,
                "approved" to true,
                "createdAt" to now,
                "updatedAt" to now
            ),
            "demo_veh_2" to mapOf(
                "userId" to "demo_driver_2",
                "driverId" to "demo_driver_2",
                "makeModel" to "Honda Civic RS",
                "plateNumber" to "KHI-9042",
                "color" to "Silver",
                "year" to 2023L,
                "vehicleClass" to VehicleClass.EXECUTIVE.name,
                "seats" to 4L,
                "acAvailable" to true,
                "approved" to true,
                "createdAt" to now,
                "updatedAt" to now
            ),
            "demo_veh_3" to mapOf(
                "userId" to "demo_driver_3",
                "driverId" to "demo_driver_3",
                "makeModel" to "Toyota Fortuner",
                "plateNumber" to "QTA-7710",
                "color" to "Emerald Black",
                "year" to 2024L,
                "vehicleClass" to VehicleClass.SUV.name,
                "seats" to 6L,
                "acAvailable" to true,
                "approved" to false,
                "createdAt" to now,
                "updatedAt" to now
            )
        )
        for ((id, payload) in demoVehicles) {
            setIfMissing("vehicles", id, payload)
        }

        // 6. Demo Bookings
        val demoBookings = listOf(
            "demo_bk_1" to mapOf(
                "passengerId" to currentUser.uid,
                "passengerName" to safeAdminPassengerName,
                "passengerPhone" to "+923008112244",
                "driverId" to "",
                "routeCode" to RouteCode.QUETTA_TO_KARACHI.name,
                "pickupAddress" to "Serena Hotel, Zarghoon Road, Quetta",
                "dropoffAddress" to "Clifton Block 5, Karachi",
                "travelDate" to "2026-11-26",
                "travelTime" to "06:30 AM",
                "vehicleClass" to VehicleClass.STANDARD.name,
                "passengerCount" to 2L,
                "notes" to "2 medium suitcases, early morning departure",
                "farePkr" to 18500L,
                "commissionPkr" to 925L,
                "driverEarningPkr" to 17575L,
                "status" to BookingStatus.PENDING.name,
                "paymentMethod" to "CASH",
                "paymentStatus" to "UNPAID",
                "createdAt" to now,
                "updatedAt" to now
            ),
            "demo_bk_2" to mapOf(
                "passengerId" to currentUser.uid,
                "passengerName" to "Salman Durrani",
                "passengerPhone" to "+923214559011",
                "driverId" to "demo_driver_2",
                "driverName" to "Tariq Mehmood",
                "driverPhone" to "+923002291145",
                "vehicleSummary" to "Honda Civic RS • KHI-9042",
                "routeCode" to RouteCode.KARACHI_TO_QUETTA.name,
                "pickupAddress" to "Jinnah Terminal, Karachi Airport",
                "dropoffAddress" to "Jinnah Town, Quetta",
                "travelDate" to "2026-11-25",
                "travelTime" to "08:00 AM",
                "vehicleClass" to VehicleClass.EXECUTIVE.name,
                "passengerCount" to 3L,
                "farePkr" to 24000L,
                "commissionPkr" to 1200L,
                "driverEarningPkr" to 22800L,
                "status" to BookingStatus.ASSIGNED.name,
                "paymentMethod" to "CASH",
                "paymentStatus" to "UNPAID",
                "createdAt" to now,
                "updatedAt" to now
            ),
            "demo_bk_3" to mapOf(
                "passengerId" to currentUser.uid,
                "passengerName" to "Farhan Mengal",
                "passengerPhone" to "+923458001122",
                "driverId" to "demo_driver_1",
                "driverName" to "Bilal Ahmed Baloch",
                "driverPhone" to "+923128844101",
                "vehicleSummary" to "Toyota Corolla GLi • QTA-4821",
                "routeCode" to RouteCode.QUETTA_TO_KARACHI.name,
                "pickupAddress" to "Model Town, Quetta",
                "dropoffAddress" to "Gulshan-e-Iqbal Block 13D, Karachi",
                "travelDate" to "2026-11-22",
                "travelTime" to "07:00 AM",
                "vehicleClass" to VehicleClass.STANDARD.name,
                "passengerCount" to 2L,
                "farePkr" to 18500L,
                "commissionPkr" to 925L,
                "driverEarningPkr" to 17575L,
                "status" to BookingStatus.COMPLETED.name,
                "paymentMethod" to "CASH",
                "paymentStatus" to "CASH_PAID",
                "createdAt" to now,
                "updatedAt" to now
            )
        )
        for ((id, payload) in demoBookings) {
            setIfMissing("bookings", id, payload)
        }

        // 7. Demo Payment & Earning
        setIfMissing(
            "payments",
            "demo_pay_1",
            mapOf(
                "bookingId" to "demo_bk_3",
                "passengerId" to currentUser.uid,
                "driverId" to "demo_driver_1",
                "amountPkr" to 18500L,
                "commissionPkr" to 925L,
                "driverNetPkr" to 17575L,
                "method" to "CASH",
                "status" to "CASH_COLLECTED",
                "createdAt" to now,
                "updatedAt" to now
            )
        )
        setIfMissing(
            "driverEarnings",
            "demo_earn_1",
            mapOf(
                "driverId" to "demo_driver_1",
                "bookingId" to "demo_bk_3",
                "grossFarePkr" to 18500L,
                "commissionRate" to 0.05,
                "commissionPkr" to 925L,
                "netEarningPkr" to 17575L,
                "settled" to false,
                "createdAt" to now,
                "updatedAt" to now
            )
        )

        // 8. Broadcast Notification
        setIfMissing(
            "notifications",
            "demo_notif_welcome",
            mapOf(
                "recipientId" to "ALL",
                "titleEn" to "Quetta ↔ Karachi Private Taxi Live",
                "titleUr" to "کوئٹہ تا کراچی پرائیویٹ ٹیکسی سروس",
                "bodyEn" to "Admin-verified chauffeurs and transparent cash fares along the N-25 RCD Highway.",
                "bodyUr" to "این-25 آر سی ڈی ہائی وے پر تصدیق شدہ ڈرائیورز اور مقررہ نقد کرایہ دستیاب ہے۔",
                "type" to "SYSTEM",
                "read" to false,
                "createdAt" to now,
                "updatedAt" to now
            )
        )

        // 9. Demo Complaint
        setIfMissing(
            "complaints",
            "demo_cmp_1",
            mapOf(
                "userId" to currentUser.uid,
                "reporterName" to safeAdminPassengerName,
                "reporterRole" to UserRole.PASSENGER.name,
                "bookingId" to "demo_bk_3",
                "category" to ComplaintCategory.SERVICE.name,
                "subject" to "Luggage rack confirmation for family trip",
                "description" to "Requesting confirmation that standard sedans support 3 medium suitcases for Quetta to Karachi departures.",
                "status" to ComplaintStatus.OPEN.name,
                "createdAt" to now,
                "updatedAt" to now
            )
        )

        if (writeCount > 0) {
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "seedDemoData")
        Result.failure(e)
    }
}
