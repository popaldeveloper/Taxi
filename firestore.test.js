const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PASSENGER_UID = "passenger_101";
const DRIVER_UID = "driver_202";
const OTHER_UID = "other_303";
const ADMIN_EMAIL = "popaldeveloper@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function adminContext() {
  return testEnv.authenticatedContext("admin_uid_001", {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("routes").get());
  await assertFails(unauth.collection("fareSettings").get());
  await assertFails(unauth.collection("bookings").get());
  await assertFails(unauth.collection("complaints").get());
  await assertFails(
    unauth.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      fullName: "Test User",
      email: "a@b.com",
      phone: "03001234567",
      role: "PASSENGER",
      preferredLanguage: "en",
      city: "Quetta",
      blocked: false,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("Email spoofing with unverified admin email is rejected", async () => {
  const spoofAdmin = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(
    spoofAdmin.collection("routes").doc("quetta_to_karachi").set({
      routeCode: "QUETTA_TO_KARACHI",
      originEn: "Quetta",
      originUr: "کوئٹہ",
      destinationEn: "Karachi",
      destinationUr: "کراچی",
      distanceKm: 690,
      estimatedHours: 9.5,
      active: true,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("Users collection: self-registration works, admin escalation & ghost fields fail, PII isolated", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      fullName: "Ahmad Khan",
      email: "ahmad@example.com",
      phone: "03001112233",
      role: "PASSENGER",
      preferredLanguage: "en",
      city: "Quetta",
      blocked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Other user cannot read PII or list users
  await assertFails(otherDb.collection("users").doc(PASSENGER_UID).get());
  await assertFails(otherDb.collection("users").get());

  // User cannot escalate role to ADMIN or inject ghost field
  await assertFails(
    passengerDb.collection("users").doc(PASSENGER_UID).update({
      role: "ADMIN",
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    otherDb.collection("users").doc(OTHER_UID).set({
      userId: OTHER_UID,
      fullName: "Spoof",
      email: "spoof@example.com",
      phone: "03001112233",
      role: "PASSENGER",
      preferredLanguage: "en",
      city: "Quetta",
      blocked: false,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Drivers & Vehicles: driver cannot self-approve or go online while PENDING; admin can approve", async () => {
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const adminDb = adminContext().firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    driverDb.collection("drivers").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      fullName: "Bilal Baloch",
      phone: "03129998877",
      city: "Quetta",
      cnicNumber: "54400-1234567-1",
      licenseNumber: "QTA-98211",
      verificationStatus: "PENDING",
      online: false,
      blocked: false,
      totalTrips: 0,
      totalEarningsPkr: 0,
      rating: 5.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cannot self-approve or go online before approval
  await assertFails(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: pastTime(1000),
    })
  );
  await assertFails(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      online: true,
      updatedAt: pastTime(1000),
    })
  );

  // Driver can register vehicle as unapproved
  await assertSucceeds(
    driverDb.collection("vehicles").doc("veh_1").set({
      userId: DRIVER_UID,
      driverId: DRIVER_UID,
      makeModel: "Toyota Corolla GLi",
      plateNumber: "QTA-4821",
      color: "White",
      year: 2022,
      vehicleClass: "STANDARD",
      seats: 4,
      acAvailable: true,
      approved: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin approves driver and vehicle
  await assertSucceeds(
    adminDb.collection("drivers").doc(DRIVER_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    adminDb.collection("vehicles").doc("veh_1").update({
      approved: true,
      updatedAt: pastTime(1000),
    })
  );

  // Now approved driver can toggle online
  await assertSucceeds(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      online: true,
      updatedAt: pastTime(500),
    })
  );
});

test("Routes & Fares: admin-controlled writes only; signed-in users can read", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const adminDb = adminContext().firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    adminDb.collection("routes").doc("quetta_to_karachi").set({
      routeCode: "QUETTA_TO_KARACHI",
      originEn: "Quetta",
      originUr: "کوئٹہ",
      destinationEn: "Karachi",
      destinationUr: "کراچی",
      distanceKm: 690,
      estimatedHours: 9.5,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("fareSettings").doc("quetta_to_karachi_standard").set({
      routeCode: "QUETTA_TO_KARACHI",
      vehicleClass: "STANDARD",
      baseFarePkr: 18500,
      commissionRate: 0.05,
      currency: "PKR",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(passengerDb.collection("routes").get());
  await assertSucceeds(passengerDb.collection("fareSettings").get());

  // Passenger cannot tamper with admin fares
  await assertFails(
    passengerDb.collection("fareSettings").doc("quetta_to_karachi_standard").update({
      baseFarePkr: 1000,
      updatedAt: pastTime(500),
    })
  );
});

test("Bookings, Payments, Earnings & Terminal Locking lifecycle", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = adminContext().firestore();
  const created = pastTime(20000);

  // Setup approved driver
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("drivers").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      fullName: "Bilal Baloch",
      phone: "03129998877",
      city: "Quetta",
      cnicNumber: "54400-1234567-1",
      licenseNumber: "QTA-98211",
      verificationStatus: "APPROVED",
      online: true,
      blocked: false,
      totalTrips: 0,
      totalEarningsPkr: 0,
      rating: 5.0,
      createdAt: created,
      updatedAt: created,
    });
  });

  // Passenger creates PENDING booking
  await assertSucceeds(
    passengerDb.collection("bookings").doc("bk_1").set({
      passengerId: PASSENGER_UID,
      passengerName: "Ahmad Khan",
      passengerPhone: "03001112233",
      driverId: "",
      routeCode: "QUETTA_TO_KARACHI",
      pickupAddress: "Serena Hotel, Quetta",
      dropoffAddress: "Clifton Block 5, Karachi",
      travelDate: "2026-11-26",
      travelTime: "07:00 AM",
      vehicleClass: "STANDARD",
      passengerCount: 2,
      farePkr: 18500,
      commissionPkr: 925,
      driverEarningPkr: 17575,
      status: "PENDING",
      paymentMethod: "CASH",
      paymentStatus: "UNPAID",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Scoped queries align with rules; unfiltered bookings list fails for non-admin
  await assertSucceeds(
    passengerDb.collection("bookings").where("passengerId", "==", PASSENGER_UID).get()
  );
  await assertSucceeds(
    driverDb.collection("bookings").where("status", "==", "PENDING").get()
  );
  await assertFails(otherDb.collection("bookings").get());

  // Unapproved other user cannot accept booking
  await assertFails(
    otherDb.collection("bookings").doc("bk_1").update({
      driverId: OTHER_UID,
      status: "ASSIGNED",
      updatedAt: pastTime(5000),
    })
  );

  // Approved driver accepts, starts, and completes trip with CASH_PAID
  await assertSucceeds(
    driverDb.collection("bookings").doc("bk_1").update({
      driverId: DRIVER_UID,
      driverName: "Bilal Baloch",
      driverPhone: "03129998877",
      vehicleSummary: "Toyota Corolla GLi • QTA-4821",
      status: "ASSIGNED",
      updatedAt: pastTime(4000),
    })
  );

  await assertSucceeds(
    driverDb.collection("bookings").doc("bk_1").update({
      status: "IN_PROGRESS",
      updatedAt: pastTime(3000),
    })
  );

  await assertSucceeds(
    driverDb.collection("bookings").doc("bk_1").update({
      status: "COMPLETED",
      paymentStatus: "CASH_PAID",
      updatedAt: pastTime(2000),
    })
  );

  // Terminal state lock: driver and passenger cannot modify COMPLETED booking
  await assertFails(
    passengerDb.collection("bookings").doc("bk_1").update({
      status: "CANCELLED",
      cancellationReason: "Late",
      updatedAt: pastTime(1000),
    })
  );

  // Approved driver records cash payment & 5% commission earning
  await assertSucceeds(
    driverDb.collection("payments").doc("pay_1").set({
      bookingId: "bk_1",
      passengerId: PASSENGER_UID,
      driverId: DRIVER_UID,
      amountPkr: 18500,
      commissionPkr: 925,
      driverNetPkr: 17575,
      method: "CASH",
      status: "CASH_COLLECTED",
      createdAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    driverDb.collection("driverEarnings").doc("earn_1").set({
      driverId: DRIVER_UID,
      bookingId: "bk_1",
      grossFarePkr: 18500,
      commissionRate: 0.05,
      commissionPkr: 925,
      netEarningPkr: 17575,
      settled: false,
      createdAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // Admin can view all & settle commission
  await assertSucceeds(adminDb.collection("payments").get());
  await assertSucceeds(adminDb.collection("driverEarnings").get());
  await assertSucceeds(
    adminDb.collection("driverEarnings").doc("earn_1").update({
      settled: true,
      updatedAt: pastTime(500),
    })
  );
});

test("Future timestamp tampering is rejected", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const future = new Date(Date.now() + 60000);

  await assertFails(
    passengerDb.collection("passengers").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      fullName: "Future User",
      phone: "03001112233",
      defaultCity: "Quetta",
      totalTrips: 0,
      blocked: false,
      createdAt: future,
      updatedAt: future,
    })
  );
});

test("Reviews: passenger can rate driver once for COMPLETED booking; uncompleted & spoofed fail", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const created = pastTime(10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("bookings").doc("bk_done").set({
      passengerId: PASSENGER_UID,
      passengerName: "Ahmad Khan",
      passengerPhone: "03001112233",
      driverId: DRIVER_UID,
      routeCode: "QUETTA_TO_KARACHI",
      pickupAddress: "Serena Hotel, Quetta",
      dropoffAddress: "Clifton, Karachi",
      travelDate: "2026-11-22",
      travelTime: "07:00 AM",
      vehicleClass: "STANDARD",
      passengerCount: 2,
      farePkr: 18500,
      commissionPkr: 925,
      driverEarningPkr: 17575,
      status: "COMPLETED",
      paymentMethod: "CASH",
      paymentStatus: "CASH_PAID",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("bookings").doc("bk_pending").set({
      passengerId: PASSENGER_UID,
      passengerName: "Ahmad Khan",
      passengerPhone: "03001112233",
      driverId: DRIVER_UID,
      routeCode: "QUETTA_TO_KARACHI",
      pickupAddress: "Serena Hotel, Quetta",
      dropoffAddress: "Clifton, Karachi",
      travelDate: "2026-11-26",
      travelTime: "07:00 AM",
      vehicleClass: "STANDARD",
      passengerCount: 2,
      farePkr: 18500,
      commissionPkr: 925,
      driverEarningPkr: 17575,
      status: "IN_PROGRESS",
      paymentMethod: "CASH",
      paymentStatus: "UNPAID",
      createdAt: created,
      updatedAt: created,
    });
  });

  // Cannot rate IN_PROGRESS trip
  await assertFails(
    passengerDb.collection("reviews").doc("bk_pending").set({
      bookingId: "bk_pending",
      passengerId: PASSENGER_UID,
      passengerName: "Ahmad Khan",
      driverId: DRIVER_UID,
      routeCode: "QUETTA_TO_KARACHI",
      rating: 5,
      comment: "Early",
      createdAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // Other user cannot rate Ahmad's trip
  await assertFails(
    otherDb.collection("reviews").doc("bk_done").set({
      bookingId: "bk_done",
      passengerId: OTHER_UID,
      passengerName: "Other",
      driverId: DRIVER_UID,
      routeCode: "QUETTA_TO_KARACHI",
      rating: 1,
      createdAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // Out-of-bounds rating rejected
  await assertFails(
    passengerDb.collection("reviews").doc("bk_done").set({
      bookingId: "bk_done",
      passengerId: PASSENGER_UID,
      passengerName: "Ahmad Khan",
      driverId: DRIVER_UID,
      routeCode: "QUETTA_TO_KARACHI",
      rating: 6,
      createdAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // Valid rating for COMPLETED trip succeeds
  await assertSucceeds(
    passengerDb.collection("reviews").doc("bk_done").set({
      bookingId: "bk_done",
      passengerId: PASSENGER_UID,
      passengerName: "Ahmad Khan",
      driverId: DRIVER_UID,
      routeCode: "QUETTA_TO_KARACHI",
      rating: 5,
      comment: "Very safe and smooth drive from Quetta to Karachi.",
      createdAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // Driver and passenger scoped list queries succeed; unfiltered list fails
  await assertSucceeds(driverDb.collection("reviews").where("driverId", "==", DRIVER_UID).get());
  await assertSucceeds(passengerDb.collection("reviews").where("passengerId", "==", PASSENGER_UID).get());
  await assertFails(otherDb.collection("reviews").get());
});

test("Complaints: users create OPEN complaints for themselves; only admin can resolve", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = adminContext().firestore();
  const created = pastTime(5000);

  // Non-admin cannot create pre-resolved complaint or spoof userId
  await assertFails(
    passengerDb.collection("complaints").doc("cmp_bad").set({
      userId: PASSENGER_UID,
      reporterName: "Ahmad Khan",
      reporterRole: "PASSENGER",
      category: "FARE",
      subject: "Overcharge question",
      description: "Need clarification on toll receipt.",
      status: "RESOLVED",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    passengerDb.collection("complaints").doc("cmp_1").set({
      userId: PASSENGER_UID,
      reporterName: "Ahmad Khan",
      reporterRole: "PASSENGER",
      bookingId: "bk_done",
      category: "SERVICE",
      subject: "AC cooling issue near Khuzdar",
      description: "Air conditioning slowed down briefly during steep climb.",
      status: "OPEN",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Passenger scoped list succeeds; other user cannot read or update
  await assertSucceeds(passengerDb.collection("complaints").where("userId", "==", PASSENGER_UID).get());
  await assertFails(otherDb.collection("complaints").doc("cmp_1").get());
  await assertFails(otherDb.collection("complaints").get());
  await assertFails(
    passengerDb.collection("complaints").doc("cmp_1").update({
      status: "RESOLVED",
      updatedAt: pastTime(1000),
    })
  );

  // Admin can list all complaints and resolve with note
  await assertSucceeds(adminDb.collection("complaints").get());
  await assertSucceeds(
    adminDb.collection("complaints").doc("cmp_1").update({
      status: "RESOLVED",
      adminNote: "Driver AC compressor serviced before next Quetta departure.",
      updatedAt: pastTime(500),
    })
  );
});

test("Passenger registration & profile isolation: create, update own profile, deny cross-user & driver access", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const adminDb = adminContext().firestore();
  const created = pastTime(10000);

  // Passenger registers user + passenger docs
  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      fullName: "Zainab Tareen",
      email: "zainab@example.com",
      phone: "+923001112233",
      role: "PASSENGER",
      preferredLanguage: "en",
      city: "Quetta",
      blocked: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    passengerDb.collection("passengers").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      fullName: "Zainab Tareen",
      phone: "+923001112233",
      defaultCity: "Quetta",
      totalTrips: 0,
      blocked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Passenger can update own profile & language preference
  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).update({
      fullName: "Zainab M. Tareen",
      phone: "+923009998877",
      city: "Karachi",
      preferredLanguage: "ur",
      updatedAt: pastTime(2000),
    })
  );
  await assertSucceeds(
    passengerDb.collection("passengers").doc(PASSENGER_UID).update({
      fullName: "Zainab M. Tareen",
      phone: "+923009998877",
      defaultCity: "Karachi",
      updatedAt: pastTime(2000),
    })
  );

  // Verify persisted values
  const storedPax = await assertSucceeds(
    passengerDb.collection("passengers").doc(PASSENGER_UID).get()
  );
  if (storedPax.data().defaultCity !== "Karachi" || storedPax.data().fullName !== "Zainab M. Tareen") {
    throw new Error("Updated passenger profile did not persist as expected");
  }

  // Driver / other user cannot read, list, or tamper with passenger PII
  await assertFails(driverDb.collection("passengers").doc(PASSENGER_UID).get());
  await assertFails(driverDb.collection("passengers").get());
  await assertFails(
    driverDb.collection("passengers").doc(PASSENGER_UID).update({
      blocked: true,
      updatedAt: pastTime(500),
    })
  );

  // Admin can list and read all users & passengers
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("passengers").get());
});

test("Both-route bookings (Quetta -> Karachi & Karachi -> Quetta) persist with admin fares & 5% commission", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const adminDb = adminContext().firestore();
  const created = pastTime(15000);

  // Admin configures route catalog & fares for both corridors
  await assertSucceeds(
    adminDb.collection("routes").doc("quetta_to_karachi").set({
      routeCode: "QUETTA_TO_KARACHI",
      originEn: "Quetta",
      originUr: "کوئٹہ",
      destinationEn: "Karachi",
      destinationUr: "کراچی",
      distanceKm: 690,
      estimatedHours: 9.5,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("routes").doc("karachi_to_quetta").set({
      routeCode: "KARACHI_TO_QUETTA",
      originEn: "Karachi",
      originUr: "کراچی",
      destinationEn: "Quetta",
      destinationUr: "کوئٹہ",
      distanceKm: 690,
      estimatedHours: 9.5,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("fareSettings").doc("quetta_to_karachi_standard").set({
      routeCode: "QUETTA_TO_KARACHI",
      vehicleClass: "STANDARD",
      baseFarePkr: 18500,
      commissionRate: 0.05,
      currency: "PKR",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    adminDb.collection("fareSettings").doc("karachi_to_quetta_executive").set({
      routeCode: "KARACHI_TO_QUETTA",
      vehicleClass: "EXECUTIVE",
      baseFarePkr: 24000,
      commissionRate: 0.05,
      currency: "PKR",
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Passenger creates booking 1: Quetta -> Karachi (Standard, 18500 PKR, 5% = 925 PKR)
  await assertSucceeds(
    passengerDb.collection("bookings").doc("bk_qta_khi").set({
      passengerId: PASSENGER_UID,
      passengerName: "Zainab Tareen",
      passengerPhone: "+923001112233",
      driverId: "",
      routeCode: "QUETTA_TO_KARACHI",
      pickupAddress: "Serena Hotel, Zarghoon Road, Quetta",
      dropoffAddress: "Clifton Block 5, Karachi",
      travelDate: "2026-11-28",
      travelTime: "08:00 AM",
      vehicleClass: "STANDARD",
      passengerCount: 2,
      farePkr: 18500,
      commissionPkr: 925,
      driverEarningPkr: 17575,
      status: "PENDING",
      paymentMethod: "CASH",
      paymentStatus: "UNPAID",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Passenger creates booking 2: Karachi -> Quetta (Executive, 24000 PKR, 5% = 1200 PKR)
  await assertSucceeds(
    passengerDb.collection("bookings").doc("bk_khi_qta").set({
      passengerId: PASSENGER_UID,
      passengerName: "Zainab Tareen",
      passengerPhone: "+923001112233",
      driverId: "",
      routeCode: "KARACHI_TO_QUETTA",
      pickupAddress: "Jinnah International Airport, Karachi",
      dropoffAddress: "Jinnah Town, Quetta",
      travelDate: "2026-11-30",
      travelTime: "06:30 AM",
      vehicleClass: "EXECUTIVE",
      passengerCount: 3,
      farePkr: 24000,
      commissionPkr: 1200,
      driverEarningPkr: 22800,
      status: "PENDING",
      paymentMethod: "CASH",
      paymentStatus: "UNPAID",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Verify permanent storage on both routes
  const bk1 = (await assertSucceeds(passengerDb.collection("bookings").doc("bk_qta_khi").get())).data();
  const bk2 = (await assertSucceeds(passengerDb.collection("bookings").doc("bk_khi_qta").get())).data();
  if (bk1.routeCode !== "QUETTA_TO_KARACHI" || bk1.commissionPkr !== 925 || bk1.driverEarningPkr !== 17575) {
    throw new Error("Quetta->Karachi booking storage mismatch");
  }
  if (bk2.routeCode !== "KARACHI_TO_QUETTA" || bk2.farePkr !== 24000 || bk2.commissionPkr !== 1200) {
    throw new Error("Karachi->Quetta booking storage mismatch");
  }

  // Register PENDING driver and verify they CANNOT accept either booking or modify fares/routes/admins
  await assertSucceeds(
    driverDb.collection("drivers").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      fullName: "Bilal Baloch",
      phone: "+923128844101",
      city: "Quetta",
      cnicNumber: "54400-1234567-1",
      licenseNumber: "QTA-44910",
      verificationStatus: "PENDING",
      online: false,
      blocked: false,
      totalTrips: 0,
      totalEarningsPkr: 0,
      rating: 5.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    driverDb.collection("bookings").doc("bk_qta_khi").update({
      driverId: DRIVER_UID,
      driverName: "Bilal Baloch",
      driverPhone: "+923128844101",
      vehicleSummary: "Corolla",
      status: "ASSIGNED",
      updatedAt: pastTime(2000),
    })
  );
  await assertFails(driverDb.collection("admins").doc("adm_1").set({ userId: DRIVER_UID }));
  await assertFails(driverDb.collection("drivers").get());
  await assertFails(driverDb.collection("payments").get());
  await assertFails(driverDb.collection("driverEarnings").get());
  await assertFails(otherDb.collection("bookings").doc("bk_khi_qta").update({ status: "CANCELLED", updatedAt: pastTime(2000) }));

  // Verified admin sees all bookings and manually assigns an approved driver
  const allAdminBookings = await assertSucceeds(adminDb.collection("bookings").get());
  if (allAdminBookings.size !== 2) {
    throw new Error(`Expected 2 persisted bookings for admin, found ${allAdminBookings.size}`);
  }
  await assertSucceeds(
    adminDb.collection("drivers").doc(DRIVER_UID).update({
      verificationStatus: "APPROVED",
      updatedAt: pastTime(1500),
    })
  );
  await assertSucceeds(
    adminDb.collection("bookings").doc("bk_khi_qta").update({
      driverId: DRIVER_UID,
      driverName: "Bilal Baloch",
      driverPhone: "+923128844101",
      vehicleSummary: "Toyota Corolla Altis • QTA-4821",
      status: "ASSIGNED",
      updatedAt: pastTime(1000),
    })
  );
});

test("Drivers collection star ratings: passenger atomically stores rating in drivers/{driverId}/ratings and updates driver aggregate", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const created = pastTime(20000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("drivers").doc(DRIVER_UID).set({
      userId: DRIVER_UID,
      fullName: "Bilal Baloch",
      phone: "+923128844101",
      city: "Quetta",
      cnicNumber: "54400-1234567-1",
      licenseNumber: "QTA-44910",
      verificationStatus: "APPROVED",
      online: true,
      blocked: false,
      totalTrips: 2,
      totalEarningsPkr: 35150,
      rating: 5.0,
      ratingCount: 0,
      ratingSum: 0,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("bookings").doc("bk_rate_1").set({
      passengerId: PASSENGER_UID,
      passengerName: "Zainab Tareen",
      passengerPhone: "+923001112233",
      driverId: DRIVER_UID,
      routeCode: "QUETTA_TO_KARACHI",
      pickupAddress: "Serena Hotel, Quetta",
      dropoffAddress: "Clifton, Karachi",
      travelDate: "2026-11-24",
      travelTime: "07:00 AM",
      vehicleClass: "STANDARD",
      passengerCount: 2,
      farePkr: 18500,
      commissionPkr: 925,
      driverEarningPkr: 17575,
      status: "COMPLETED",
      paymentMethod: "CASH",
      paymentStatus: "CASH_PAID",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("bookings").doc("bk_rate_inprog").set({
      passengerId: PASSENGER_UID,
      passengerName: "Zainab Tareen",
      passengerPhone: "+923001112233",
      driverId: DRIVER_UID,
      routeCode: "KARACHI_TO_QUETTA",
      pickupAddress: "Clifton, Karachi",
      dropoffAddress: "Jinnah Town, Quetta",
      travelDate: "2026-11-27",
      travelTime: "08:00 AM",
      vehicleClass: "STANDARD",
      passengerCount: 2,
      farePkr: 18500,
      commissionPkr: 925,
      driverEarningPkr: 17575,
      status: "IN_PROGRESS",
      paymentMethod: "CASH",
      paymentStatus: "UNPAID",
      createdAt: created,
      updatedAt: created,
    });
  });

  // Unpaired driver rating update without atomic subcollection rating doc MUST fail
  await assertFails(
    passengerDb.collection("drivers").doc(DRIVER_UID).update({
      rating: 4.0,
      ratingCount: 1,
      ratingSum: 4,
      lastRatedBookingId: "bk_rate_1",
      updatedAt: pastTime(1000),
    })
  );

  // Atomic batch/transaction creating drivers/{driverId}/ratings/{bookingId} + updating drivers/{driverId} succeeds
  const batch = passengerDb.batch();
  const ts = pastTime(1000);
  const driverRef = passengerDb.collection("drivers").doc(DRIVER_UID);
  const subRatingRef = driverRef.collection("ratings").doc("bk_rate_1");
  batch.set(subRatingRef, {
    bookingId: "bk_rate_1",
    passengerId: PASSENGER_UID,
    passengerName: "Zainab Tareen",
    driverId: DRIVER_UID,
    routeCode: "QUETTA_TO_KARACHI",
    rating: 4,
    comment: "Smooth driving through Khuzdar",
    createdAt: ts,
    updatedAt: ts,
  });
  batch.update(driverRef, {
    rating: 4.0,
    ratingCount: 1,
    ratingSum: 4,
    lastRatedBookingId: "bk_rate_1",
    updatedAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Duplicate rating for the same booking MUST fail
  const dupBatch = passengerDb.batch();
  dupBatch.set(subRatingRef, {
    bookingId: "bk_rate_1",
    passengerId: PASSENGER_UID,
    passengerName: "Zainab Tareen",
    driverId: DRIVER_UID,
    routeCode: "QUETTA_TO_KARACHI",
    rating: 5,
    createdAt: pastTime(500),
    updatedAt: pastTime(500),
  });
  dupBatch.update(driverRef, {
    rating: 4.5,
    ratingCount: 2,
    ratingSum: 9,
    lastRatedBookingId: "bk_rate_1",
    updatedAt: pastTime(500),
  });
  await assertFails(dupBatch.commit());

  // Incomplete trip cannot be rated into drivers collection
  const badTripBatch = passengerDb.batch();
  badTripBatch.set(driverRef.collection("ratings").doc("bk_rate_inprog"), {
    bookingId: "bk_rate_inprog",
    passengerId: PASSENGER_UID,
    passengerName: "Zainab Tareen",
    driverId: DRIVER_UID,
    routeCode: "KARACHI_TO_QUETTA",
    rating: 5,
    createdAt: pastTime(500),
    updatedAt: pastTime(500),
  });
  badTripBatch.update(driverRef, {
    rating: 4.5,
    ratingCount: 2,
    ratingSum: 9,
    lastRatedBookingId: "bk_rate_inprog",
    updatedAt: pastTime(500),
  });
  await assertFails(badTripBatch.commit());

  // Other user cannot read or tamper with driver's ratings subcollection
  await assertFails(otherDb.collection("drivers").doc(DRIVER_UID).collection("ratings").get());

  // Driver can read their own ratings subcollection directly from drivers/{driverId}/ratings
  const driverRatings = await assertSucceeds(
    driverDb.collection("drivers").doc(DRIVER_UID).collection("ratings").get()
  );
  if (driverRatings.size !== 1 || driverRatings.docs[0].data().rating !== 4) {
    throw new Error("Expected 1 rating of 4 stars in drivers/{driverId}/ratings");
  }
});

test("Admin DemoDataSeeder batch payloads succeed on initial create and enforce createdAt immutability", async () => {
  const adminDb = adminContext().firestore();
  const ts = pastTime(5000);
  const batch = adminDb.batch();

  batch.set(adminDb.collection("admins").doc("admin_uid_001"), {
    uid: "admin_uid_001",
    email: ADMIN_EMAIL,
    updatedAt: ts,
  });
  batch.set(adminDb.collection("routes").doc("quetta_to_karachi"), {
    routeCode: "QUETTA_TO_KARACHI",
    originEn: "Quetta",
    originUr: "کوئٹہ",
    destinationEn: "Karachi",
    destinationUr: "کراچی",
    distanceKm: 690,
    estimatedHours: 9.5,
    active: true,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(adminDb.collection("fareSettings").doc("quetta_to_karachi_standard"), {
    routeCode: "QUETTA_TO_KARACHI",
    vehicleClass: "STANDARD",
    baseFarePkr: 18500,
    commissionRate: 0.05,
    currency: "PKR",
    active: true,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(adminDb.collection("drivers").doc("demo_driver_1"), {
    userId: "demo_driver_1",
    fullName: "Bilal Ahmed Baloch",
    phone: "+923128844101",
    city: "Quetta",
    cnicNumber: "54400-8834120-1",
    licenseNumber: "QTA-44910",
    vehicleId: "demo_veh_1",
    vehicleSummary: "Toyota Corolla GLi • QTA-4821",
    verificationStatus: "APPROVED",
    online: true,
    blocked: false,
    totalTrips: 24,
    totalEarningsPkr: 421800,
    rating: 4.9,
    ratingCount: 10,
    ratingSum: 49,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(adminDb.collection("vehicles").doc("demo_veh_1"), {
    userId: "demo_driver_1",
    driverId: "demo_driver_1",
    makeModel: "Toyota Corolla GLi",
    plateNumber: "QTA-4821",
    color: "Pearl White",
    year: 2022,
    vehicleClass: "STANDARD",
    seats: 4,
    acAvailable: true,
    approved: true,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(adminDb.collection("bookings").doc("demo_bk_1"), {
    passengerId: "admin_uid_001",
    passengerName: "Zainab Tareen",
    passengerPhone: "+923008112244",
    driverId: "",
    routeCode: "QUETTA_TO_KARACHI",
    pickupAddress: "Serena Hotel, Zarghoon Road, Quetta",
    dropoffAddress: "Clifton Block 5, Karachi",
    travelDate: "2026-11-26",
    travelTime: "06:30 AM",
    vehicleClass: "STANDARD",
    passengerCount: 2,
    notes: "2 medium suitcases, early morning departure",
    farePkr: 18500,
    commissionPkr: 925,
    driverEarningPkr: 17575,
    status: "PENDING",
    paymentMethod: "CASH",
    paymentStatus: "UNPAID",
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(adminDb.collection("payments").doc("demo_pay_1"), {
    bookingId: "demo_bk_3",
    passengerId: "admin_uid_001",
    driverId: "demo_driver_1",
    amountPkr: 18500,
    commissionPkr: 925,
    driverNetPkr: 17575,
    method: "CASH",
    status: "CASH_COLLECTED",
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(adminDb.collection("driverEarnings").doc("demo_earn_1"), {
    driverId: "demo_driver_1",
    bookingId: "demo_bk_3",
    grossFarePkr: 18500,
    commissionRate: 0.05,
    commissionPkr: 925,
    netEarningPkr: 17575,
    settled: false,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(adminDb.collection("notifications").doc("demo_notif_welcome"), {
    recipientId: "ALL",
    titleEn: "Quetta ↔ Karachi Private Taxi Live",
    titleUr: "کوئٹہ تا کراچی پرائیویٹ ٹیکسی سروس",
    bodyEn: "Admin-verified chauffeurs and transparent cash fares along the N-25 RCD Highway.",
    bodyUr: "این-25 آر سی ڈی ہائی وے پر تصدیق شدہ ڈرائیورز اور مقررہ نقد کرایہ دستیاب ہے۔",
    type: "SYSTEM",
    read: false,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(adminDb.collection("complaints").doc("demo_cmp_1"), {
    userId: "admin_uid_001",
    reporterName: "Zainab Tareen",
    reporterRole: "PASSENGER",
    bookingId: "demo_bk_3",
    category: "SERVICE",
    subject: "Luggage rack confirmation for family trip",
    description: "Requesting confirmation that standard sedans support 3 medium suitcases for Quetta to Karachi departures.",
    status: "OPEN",
    createdAt: ts,
    updatedAt: ts,
  });

  await assertSucceeds(batch.commit());

  // Re-overwriting createdAt with a new timestamp is rejected (which is why DemoDataSeeder must skip existing docs)
  const newerTs = pastTime(1000);
  await assertFails(
    adminDb.collection("drivers").doc("demo_driver_1").set({
      userId: "demo_driver_1",
      fullName: "Bilal Ahmed Baloch",
      phone: "+923128844101",
      city: "Quetta",
      cnicNumber: "54400-8834120-1",
      licenseNumber: "QTA-44910",
      vehicleId: "demo_veh_1",
      vehicleSummary: "Toyota Corolla GLi • QTA-4821",
      verificationStatus: "APPROVED",
      online: true,
      blocked: false,
      totalTrips: 24,
      totalEarningsPkr: 421800,
      rating: 4.9,
      ratingCount: 10,
      ratingSum: 49,
      createdAt: newerTs,
      updatedAt: newerTs,
    })
  );
});

test("SOS Alerts: passenger triggers SOS during active trip with live status & location; non-active/other fail; admin reads & resolves", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = adminContext().firestore();
  const created = pastTime(20000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("bookings").doc("bk_sos_active").set({
      passengerId: PASSENGER_UID,
      passengerName: "Zainab Tareen",
      passengerPhone: "+923001112233",
      driverId: DRIVER_UID,
      driverName: "Bilal Baloch",
      driverPhone: "+923128844101",
      vehicleSummary: "Toyota Corolla GLi • QTA-4821",
      routeCode: "QUETTA_TO_KARACHI",
      pickupAddress: "Serena Hotel, Quetta",
      dropoffAddress: "Clifton Block 5, Karachi",
      travelDate: "2026-11-27",
      travelTime: "08:00 AM",
      vehicleClass: "STANDARD",
      passengerCount: 2,
      farePkr: 18500,
      commissionPkr: 925,
      driverEarningPkr: 17575,
      status: "IN_PROGRESS",
      paymentMethod: "CASH",
      paymentStatus: "UNPAID",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("bookings").doc("bk_sos_done").set({
      passengerId: PASSENGER_UID,
      passengerName: "Zainab Tareen",
      passengerPhone: "+923001112233",
      driverId: DRIVER_UID,
      routeCode: "QUETTA_TO_KARACHI",
      pickupAddress: "Serena Hotel, Quetta",
      dropoffAddress: "Clifton Block 5, Karachi",
      travelDate: "2026-11-20",
      travelTime: "08:00 AM",
      vehicleClass: "STANDARD",
      passengerCount: 2,
      farePkr: 18500,
      commissionPkr: 925,
      driverEarningPkr: 17575,
      status: "COMPLETED",
      paymentMethod: "CASH",
      paymentStatus: "CASH_PAID",
      createdAt: created,
      updatedAt: created,
    });
  });

  const ts = pastTime(2000);

  // Cannot trigger SOS on a COMPLETED trip
  await assertFails(
    passengerDb.collection("sosAlerts").doc("sos_bad_done").set({
      bookingId: "bk_sos_done",
      passengerId: PASSENGER_UID,
      passengerName: "Zainab Tareen",
      passengerPhone: "+923001112233",
      driverId: DRIVER_UID,
      routeCode: "QUETTA_TO_KARACHI",
      tripStatus: "IN_PROGRESS",
      pickupAddress: "Serena Hotel, Quetta",
      dropoffAddress: "Clifton Block 5, Karachi",
      hasLiveGps: false,
      locationLabel: "Quetta -> Karachi",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Other user cannot spoof SOS for passenger's active trip
  await assertFails(
    otherDb.collection("sosAlerts").doc("sos_bad_other").set({
      bookingId: "bk_sos_active",
      passengerId: OTHER_UID,
      passengerName: "Other User",
      passengerPhone: "+923009999999",
      driverId: DRIVER_UID,
      routeCode: "QUETTA_TO_KARACHI",
      tripStatus: "IN_PROGRESS",
      pickupAddress: "Serena Hotel, Quetta",
      dropoffAddress: "Clifton Block 5, Karachi",
      hasLiveGps: false,
      locationLabel: "Quetta -> Karachi",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Passenger triggers SOS during active IN_PROGRESS trip with live GPS coordinates
  await assertSucceeds(
    passengerDb.collection("sosAlerts").doc("sos_1").set({
      bookingId: "bk_sos_active",
      passengerId: PASSENGER_UID,
      passengerName: "Zainab Tareen",
      passengerPhone: "+923001112233",
      driverId: DRIVER_UID,
      driverName: "Bilal Baloch",
      driverPhone: "+923128844101",
      vehicleSummary: "Toyota Corolla GLi • QTA-4821",
      routeCode: "QUETTA_TO_KARACHI",
      tripStatus: "IN_PROGRESS",
      pickupAddress: "Serena Hotel, Quetta",
      dropoffAddress: "Clifton Block 5, Karachi",
      latitude: 27.8105,
      longitude: 66.6122,
      accuracyMeters: 12.0,
      hasLiveGps: true,
      locationLabel: "27.81050, 66.61220 (±12m)",
      message: "Car stopped near Khuzdar, need immediate admin callback",
      status: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Scoped reads succeed for passenger; unfiltered list or driver read fails; passenger cannot self-resolve
  await assertSucceeds(passengerDb.collection("sosAlerts").where("passengerId", "==", PASSENGER_UID).get());
  await assertFails(driverDb.collection("sosAlerts").doc("sos_1").get());
  await assertFails(otherDb.collection("sosAlerts").get());
  await assertFails(
    passengerDb.collection("sosAlerts").doc("sos_1").update({
      status: "RESOLVED",
      updatedAt: pastTime(500),
    })
  );

  // Verified Admin lists, acknowledges, and resolves SOS alert
  const adminAlerts = await assertSucceeds(adminDb.collection("sosAlerts").get());
  if (adminAlerts.size !== 1) {
    throw new Error(`Expected 1 SOS alert for admin, found ${adminAlerts.size}`);
  }
  await assertSucceeds(
    adminDb.collection("sosAlerts").doc("sos_1").update({
      status: "ACKNOWLEDGED",
      updatedAt: pastTime(400),
    })
  );
  await assertSucceeds(
    adminDb.collection("sosAlerts").doc("sos_1").update({
      status: "RESOLVED",
      adminNote: "Contacted passenger and dispatched relief car from Khuzdar.",
      updatedAt: pastTime(200),
    })
  );
});

test("FCM tokens & trip notifications: user updates own fcmToken, cannot alter others or spoof notifications", async () => {
  const passengerDb = testEnv.authenticatedContext(PASSENGER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const created = pastTime(10000);

  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).set({
      userId: PASSENGER_UID,
      fullName: "Zainab Tareen",
      email: "zainab@example.com",
      phone: "+923001112233",
      role: "PASSENGER",
      preferredLanguage: "en",
      city: "Quetta",
      blocked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // User can store and refresh their own FCM registration token
  await assertSucceeds(
    passengerDb.collection("users").doc(PASSENGER_UID).update({
      fcmToken: "fcm_token_device_abc123",
      updatedAt: pastTime(2000),
    })
  );

  // Another user cannot overwrite passenger's FCM token
  await assertFails(
    otherDb.collection("users").doc(PASSENGER_UID).update({
      fcmToken: "hijacked_token",
      updatedAt: pastTime(1000),
    })
  );

  // Passenger can persist their own real-time trip alert notification
  await assertSucceeds(
    passengerDb.collection("notifications").doc("trip_bk_1_ASSIGNED").set({
      recipientId: PASSENGER_UID,
      titleEn: "Driver Assigned • Bilal Baloch",
      titleUr: "ڈرائیور مقرر ہو گیا",
      bodyEn: "Bilal Baloch (Toyota Corolla GLi) is on the way.",
      bodyUr: "بلال بلوچ آپ کے سفر کے لیے روانہ ہو رہے ہیں۔",
      type: "BOOKING",
      read: false,
      createdAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );

  // Other user cannot forge notifications targeted at passenger
  await assertFails(
    otherDb.collection("notifications").doc("trip_bk_1_FAKE").set({
      recipientId: PASSENGER_UID,
      titleEn: "Fake Alert",
      titleUr: "جعلی اطلاع",
      bodyEn: "Unauthorized message",
      bodyUr: "غیر مجاز پیغام",
      type: "BOOKING",
      read: false,
      createdAt: pastTime(1000),
      updatedAt: pastTime(1000),
    })
  );
});





