const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_admin_01";
const OWNER_EMAIL = "aayan54570@gmail.com";
const CUSTOMER_UID = "customer_101";
const TECH_UID = "tech_202";
const OTHER_UID = "other_303";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ownerDb() {
  return testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
}

function spoofedOwnerDb() {
  return testEnv.authenticatedContext("attacker_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
  }).firestore();
}

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function futureMs(days) {
  return Date.now() + days * 24 * 60 * 60 * 1000;
}

function makeTechPayload(uid, overrides = {}) {
  const ts = pastDate(10000);
  return {
    uid,
    fullName: "Rajesh Sharma",
    phone: "+919876543210",
    email: "rajesh@example.com",
    bio: "Certified AC & appliance technician",
    photoUri: "",
    skills: ["AC Repair", "Wiring"],
    categoryIds: ["cat_ac"],
    approvalStatus: "PENDING",
    online: false,
    commissionRate: 0.2,
    subscriptionPlanId: "NONE",
    subscriptionStatus: "INACTIVE",
    subscriptionExpiresAtMs: 0,
    lastSubscriptionId: "",
    ratingAvg: 0.0,
    ratingCount: 0,
    completedJobsCount: 0,
    totalEarnings: 0.0,
    currentLat: 28.6139,
    currentLng: 77.209,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeBookingPayload(customerUid, overrides = {}) {
  const ts = pastDate(10000);
  return {
    customerUid,
    customerName: "Ananya Verma",
    customerPhone: "+919988776655",
    serviceAddress: "B-42, Lajpat Nagar, New Delhi",
    customerLat: 28.5677,
    customerLng: 77.2433,
    serviceId: "svc_ac_service",
    serviceName: "AC Jet Service",
    categoryId: "cat_ac",
    basePrice: 599.0,
    problemDescription: "Low cooling and water dripping",
    problemPhotoUris: [],
    scheduledDate: "2026-12-20",
    scheduledTimeSlot: "10:00 AM - 12:00 PM",
    status: "PENDING_ADMIN",
    technicianUid: "",
    technicianName: "",
    technicianPhone: "",
    technicianLat: 0.0,
    technicianLng: 0.0,
    beforePhotoUris: [],
    afterPhotoUris: [],
    extraServiceCharge: 0.0,
    sparePartsSummary: "",
    sparePartsTotal: 0.0,
    promoCode: "",
    discountAmount: 0.0,
    totalAmount: 599.0,
    commissionRate: 0.2,
    commissionAmount: 0.0,
    technicianNetEarning: 0.0,
    paymentMethod: "UNPAID",
    paymentStatus: "PENDING",
    paymentRef: "",
    rating: 0,
    reviewText: "",
    cancellationReason: "",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("services").get());
  await assertFails(unauth.collection("bookings").get());
  await assertFails(unauth.collection("technicians").get());
  await assertFails(unauth.collection("users").doc(CUSTOMER_UID).get());
});

test("Single Owner Admin enforcement: verified owner succeeds, unverified spoof & regular user fail", async () => {
  const owner = ownerDb();
  const spoof = spoofedOwnerDb();
  const customer = testEnv.authenticatedContext(CUSTOMER_UID, {
    email: "cust@example.com",
    email_verified: true,
  }).firestore();

  const ts = pastDate(5000);
  const servicePayload = {
    categoryId: "cat_ac",
    nameEn: "AC Gas Refill",
    nameHi: "एसी गैस रिफिल",
    descriptionEn: "Full refrigerant refill",
    descriptionHi: "पूर्ण गैस रिफिल",
    basePrice: 1499.0,
    estimatedMinutes: 60,
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };

  await assertFails(spoof.collection("services").doc("svc_1").set(servicePayload));
  await assertFails(customer.collection("services").doc("svc_1").set(servicePayload));
  await assertSucceeds(owner.collection("services").doc("svc_1").set(servicePayload));
});

test("Customer profile isolation & shadow-field rejection", async () => {
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    custDb.collection("users").doc(CUSTOMER_UID).set({
      uid: CUSTOMER_UID,
      fullName: "Ananya Verma",
      email: "ananya@example.com",
      phone: "+919988776655",
      phoneVerified: true,
      address: "B-42 Lajpat Nagar",
      city: "New Delhi",
      pincode: "110024",
      language: "en",
      blocked: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read & write must fail
  await assertFails(otherDb.collection("users").doc(CUSTOMER_UID).get());
  await assertFails(otherDb.collection("users").doc(CUSTOMER_UID).update({ fullName: "Hacked", updatedAt: pastDate(1000) }));

  // Customer cannot unblock self or inject ghost field
  await assertFails(custDb.collection("users").doc(CUSTOMER_UID).update({ blocked: true, updatedAt: pastDate(1000) }));
  await assertFails(custDb.collection("users").doc(CUSTOMER_UID).update({ isAdmin: true, updatedAt: pastDate(1000) }));
});

test("Technician subscription plans (299/999/2500/7500) & automatic job acceptance restriction on expiry", async () => {
  const techDb = testEnv.authenticatedContext(TECH_UID).firestore();
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const adminDb = ownerDb();

  // 1. Tech cannot self-approve or self-activate subscription on registration
  await assertFails(
    techDb.collection("technicians").doc(TECH_UID).set(makeTechPayload(TECH_UID, { approvalStatus: "APPROVED" }))
  );
  await assertSucceeds(
    techDb.collection("technicians").doc(TECH_UID).set(makeTechPayload(TECH_UID))
  );

  // 2. Owner approves technician
  await assertSucceeds(
    adminDb.collection("technicians").doc(TECH_UID).update({
      approvalStatus: "APPROVED",
      updatedAt: pastDate(2000),
    })
  );

  // 3. Tech cannot accept booking or go online without active subscription
  await assertSucceeds(
    custDb.collection("bookings").doc("bk_1").set(makeBookingPayload(CUSTOMER_UID))
  );
  await assertSucceeds(
    adminDb.collection("bookings").doc("bk_1").update({
      status: "ASSIGNED",
      technicianUid: TECH_UID,
      technicianName: "Rajesh Sharma",
      technicianPhone: "+919876543210",
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    techDb.collection("bookings").doc("bk_1").update({
      status: "ACCEPTED",
      technicianLat: 28.61,
      technicianLng: 77.21,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    techDb.collection("technicians").doc(TECH_UID).update({
      online: true,
      updatedAt: pastDate(1000),
    })
  );

  // 4. Tampered plan price (e.g. 1_MONTH for ₹1) must fail
  const nowMs = Date.now();
  await assertFails(
    techDb.collection("subscriptions").doc("sub_bad").set({
      techUid: TECH_UID,
      techName: "Rajesh Sharma",
      planId: "1_MONTH",
      planLabel: "1 Month Pro",
      amountInr: 1.0,
      durationDays: 30,
      paymentMethod: "UPI",
      paymentStatus: "PAID",
      transactionRef: "UPI_BAD",
      startsAtMs: nowMs - 1000,
      expiresAtMs: futureMs(30),
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // 5. Valid atomic batch subscription purchase (1_MONTH = 999) succeeds & unlocks job acceptance + ON_THE_WAY GPS
  const expMs = futureMs(30);
  const batch = techDb.batch();
  batch.set(techDb.collection("subscriptions").doc("sub_valid_1"), {
    techUid: TECH_UID,
    techName: "Rajesh Sharma",
    planId: "1_MONTH",
    planLabel: "1 Month Plan",
    amountInr: 999.0,
    durationDays: 30,
    paymentMethod: "UPI",
    paymentStatus: "PAID",
    transactionRef: "UPI123456",
    startsAtMs: nowMs - 1000,
    expiresAtMs: expMs,
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  batch.update(techDb.collection("technicians").doc(TECH_UID), {
    subscriptionPlanId: "1_MONTH",
    subscriptionStatus: "ACTIVE",
    subscriptionExpiresAtMs: expMs,
    lastSubscriptionId: "sub_valid_1",
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(
    techDb.collection("technicians").doc(TECH_UID).update({
      online: true,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    techDb.collection("bookings").doc("bk_1").update({
      status: "ACCEPTED",
      technicianLat: 28.615,
      technicianLng: 77.212,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    techDb.collection("bookings").doc("bk_1").update({
      status: "ON_THE_WAY",
      technicianLat: 28.601,
      technicianLng: 77.225,
      updatedAt: pastDate(300),
    })
  );

  // 6. When subscription expires (admin sets past expiry), job acceptance on new booking is automatically denied
  await assertSucceeds(
    adminDb.collection("technicians").doc(TECH_UID).update({
      subscriptionExpiresAtMs: Date.now() - 60000,
      subscriptionStatus: "EXPIRED",
      updatedAt: pastDate(200),
    })
  );
  await assertSucceeds(custDb.collection("bookings").doc("bk_2").set(makeBookingPayload(CUSTOMER_UID)));
  await assertSucceeds(
    adminDb.collection("bookings").doc("bk_2").update({
      status: "ASSIGNED",
      technicianUid: TECH_UID,
      technicianName: "Rajesh Sharma",
      technicianPhone: "+919876543210",
      updatedAt: pastDate(150),
    })
  );
  await assertFails(
    techDb.collection("bookings").doc("bk_2").update({
      status: "ACCEPTED",
      technicianLat: 28.6,
      technicianLng: 77.2,
      updatedAt: pastDate(100),
    })
  );
});

test("Booking query alignment: filtered queries succeed, unfiltered non-admin list fails", async () => {
  const custDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const techDb = testEnv.authenticatedContext(TECH_UID).firestore();
  const adminDb = ownerDb();

  await assertSucceeds(custDb.collection("bookings").doc("bk_q").set(makeBookingPayload(CUSTOMER_UID)));
  await assertSucceeds(custDb.collection("bookings").where("customerUid", "==", CUSTOMER_UID).get());
  await assertSucceeds(techDb.collection("bookings").where("technicianUid", "==", TECH_UID).get());
  await assertSucceeds(adminDb.collection("bookings").get());

  // Unfiltered query by non-admin must fail
  await assertFails(custDb.collection("bookings").get());
  await assertFails(techDb.collection("bookings").get());
});
