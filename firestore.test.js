const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_midc";
const BOB_UID = "bob_midc";
const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated users cannot read or write any SpareRadar collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("lots").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("requests").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("lots").doc("lot_1").set({
      userId: ALICE_UID,
      partName: "Unauthorized",
    })
  );
});

test("Owner can create, update, and list Mode 2 lots; cross-user is denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const validLot = {
    userId: ALICE_UID,
    partName: "Deep Groove Ball Bearing 6205-2RS",
    category: "bearing",
    brand: "SKF",
    modelNumber: "6205-2RS1",
    sizeSpec: "25x52x15 mm",
    equivalents: ["FAG 6205-2RSR", "NBC 6205-2RS"],
    condition: "new",
    quantity: 10,
    priceInr: 460,
    dealerBaselineInr: 490,
    priceRuleLabel: "Cluster dealer rate",
    sellerId: "mem_1",
    sellerName: "Vidarbha Bearings",
    sellerType: "dealer",
    sellerRating: 4.8,
    sellerGstVerified: true,
    zone: "Hingna",
    distanceKm: 1.8,
    deliveryEtaMinutes: 35,
    returnPolicy: "24h return",
    visibility: "public",
    anonymousLabel: "",
    source: "ai_photo",
    aiConfidence: "High",
    imageKey: "bearing",
    lastCheckedEpochMs: Date.now() - 10000,
    active: true,
    createdAt: past,
    updatedAt: past,
  };

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("lots").doc("lot_6205").set(validLot));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("lots").get());
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("lots").doc("lot_6205").update({
      lastCheckedEpochMs: Date.now() - 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field & future timestamp & @DocumentId 'id' leak
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("lots").doc("lot_bad").set({
      ...validLot,
      id: "lot_bad",
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("lots").doc("lot_future").set({
      ...validLot,
      createdAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("lots").doc("lot_6205").update({
      sellerId: "tampered_id",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user denied
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("lots").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("lots").doc("lot_6205").delete());
});

test("Closed order is locked against further updates", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const orderRef = alice.collection("users").doc(ALICE_UID).collection("orders").doc("ord_1");

  await assertSucceeds(
    orderRef.set({
      userId: ALICE_UID,
      sourceMode: "mode1_ai",
      requestId: "req_1",
      lotId: "lot_1",
      partTitle: "Bearing 6205",
      category: "bearing",
      brandModel: "SKF 6205",
      quantity: 2,
      sellerId: "mem_1",
      sellerDisplayName: "Vidarbha Bearings",
      zone: "Hingna",
      distanceKm: 1.8,
      anonymous: false,
      photoConfirmed: true,
      partPriceInr: 920,
      discountInr: 60,
      riderFeeInr: 120,
      platformFeeInr: 40,
      totalInr: 1080,
      riderName: "Suresh",
      riderVehicle: "MH-31",
      riderPhone: "+91 98230",
      pickupOtp: "1234",
      deliveryOtp: "5678",
      upiStatus: "held",
      returnWindowHours: 24,
      status: "delivered",
      buyerRating: 0,
      sellerRating: 0,
      downtimeHoursAvoided: 12.0,
      moneySavedInr: 50000,
      matchMinutes: 11,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    orderRef.update({
      status: "closed",
      upiStatus: "released",
      buyerRating: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state lock prevents mutation after closed
  await assertFails(
    orderRef.update({
      buyerRating: 1,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Adaptive ranking weights and watch alerts enforce ownership and bounds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("rankingWeights").doc("current").set({
      userId: ALICE_UID,
      speedWeight: 0.30,
      distanceWeight: 0.20,
      priceWeight: 0.20,
      reliabilityWeight: 0.15,
      fitWeight: 0.15,
      updateCount: 1,
      lastReason: "Baseline",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("watchAlerts").doc("alert_1").set({
      userId: ALICE_UID,
      query: "6205",
      category: "bearing",
      zone: "All",
      maxPriceInr: 500,
      active: true,
      matchedLotIds: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("rankingWeights").doc("current").update({
      priceWeight: 99,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});
