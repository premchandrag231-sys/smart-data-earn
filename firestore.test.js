const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "premchandrag231@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function makeUserPayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Alice User",
    email: "alice@example.com",
    phoneNumber: "+919876543210",
    phoneVerified: false,
    referralCode: "SDEALICE",
    referredByCode: "",
    preferredLanguage: "en",
    consentAccepted: true,
    consentVersion: "1.0",
    sharingActive: false,
    networkLimitMb: 2048,
    totalMonitoredBytes: 0,
    verifiedSharedBytes: 0,
    totalEarningsInr: 0,
    availableBalanceInr: 0,
    pendingBalanceInr: 0,
    referralCount: 0,
    accountStatus: "ACTIVE",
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID)));
  await assertFails(db.collection("withdrawals").get());
  await assertFails(db.collection("platform_config").doc("global").get());
});

test("User profile: valid create succeeds; self-assigned earnings or admin status rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  // Valid create
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID)));

  // Reject self-granted balance
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set(makeUserPayload(BOB_UID, { availableBalanceInr: 500 }))
  );

  // Reject user mutating own balance or verified bytes
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      availableBalanceInr: 250,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject user mutating phoneVerified
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      phoneVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Safe profile + monitoring bytes update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "hi",
      sharingActive: true,
      totalMonitoredBytes: 102400,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: Alice cannot read Bob profile or list all users", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(makeUserPayload(BOB_UID, { email: "bob@example.com" }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("Bandwidth session: valid create & monotonic update succeed; fake earnings rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bandwidth_sessions").doc("sess_1").set({
      userId: ALICE_UID,
      networkType: "WIFI",
      measuredBytes: 51200,
      durationSeconds: 30,
      dateKey: "2026-12-29",
      monthKey: "2026-12",
      verificationStatus: "UNVERIFIED_PROVIDER_PENDING",
      estimatedRatePerGbInr: 25,
      verifiedEarningsInr: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bandwidth_sessions").doc("sess_1").update({
      measuredBytes: 102400,
      durationSeconds: 60,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject fake verified earnings
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bandwidth_sessions").doc("sess_2").set({
      userId: ALICE_UID,
      networkType: "WIFI",
      measuredBytes: 51200,
      durationSeconds: 30,
      dateKey: "2026-12-29",
      monthKey: "2026-12",
      verificationStatus: "VERIFIED",
      estimatedRatePerGbInr: 25,
      verifiedEarningsInr: 25,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Withdrawals: blocked when availableBalanceInr < amount; succeeds when real balance exists", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID, { availableBalanceInr: 0 }));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  // Blocked with 0 real balance
  await assertFails(
    aliceDb.collection("withdrawals").doc("wd_1").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      amountInr: 25,
      method: "UPI",
      destinationMasked: "alice@upi",
      bankIfsc: "",
      accountHolderName: "Alice User",
      transactionId: "",
      status: "PENDING_VERIFICATION",
      receiptNote: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin credits real verified balance
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      verifiedSharedBytes: 1073741824,
      totalEarningsInr: 25,
      availableBalanceInr: 25,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Now withdrawal request of ₹25 succeeds
  await assertSucceeds(
    aliceDb.collection("withdrawals").doc("wd_2").set({
      userId: ALICE_UID,
      userEmail: "alice@example.com",
      amountInr: 25,
      method: "UPI",
      destinationMasked: "alice@upi",
      bankIfsc: "",
      accountHolderName: "Alice User",
      transactionId: "",
      status: "PENDING_VERIFICATION",
      receiptNote: "",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Scoped user query succeeds; unfiltered query fails
  await assertSucceeds(aliceDb.collection("withdrawals").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("withdrawals").get());

  // Owner cannot mark own withdrawal PAID
  await assertFails(
    aliceDb.collection("withdrawals").doc("wd_2").update({
      status: "PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Email spoofing: unverified admin email is strictly rejected", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).set(makeUserPayload(ALICE_UID));
  });
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("users").get());
  await assertFails(
    spoofDb.collection("platform_config").doc("global").set({
      proposedRatePerGbInr: 25,
      minWithdrawalInr: 25,
      marketplaceConnected: false,
      marketplaceProviderName: "Pending",
      paymentGatewayConnected: false,
      paymentGatewayName: "Pending",
      smsOtpConnected: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
