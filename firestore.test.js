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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are denied on all user collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("staff").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("invoices").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("staff").doc("st1").set({
      userId: ALICE_UID,
      ownerId: "own",
      name: "Unauth",
      rate: 500,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Company profile create, partial update, and cross-user isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("profile").doc("company").set({
      userId: ALICE_UID,
      companyName: "Metro Fiber Works",
      phone: "9876543210",
      address: "Barasat, Kolkata",
      gstNo: "19ABCDE1234F1Z5",
      panNo: "ABCDE1234F",
      description: "Fiber & Civil Contractor",
      pcModeEnabled: false,
      voiceEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("profile").doc("company").update({
      companyName: "Metro Fiber Works Pvt Ltd",
      pcModeEnabled: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt violation fails
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("profile").doc("company").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("profile").doc("company").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("profile").doc("company").update({
      companyName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Staff & Supplier CRUD with strict keyset and rate validation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("suppliers").doc("sup_1").set({
      userId: ALICE_UID,
      name: "Rahman Labour Supply",
      item: "OFC Trenching",
      defaultRate: 600,
      phone: "9000011111",
      address: "Habra",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("staff").doc("staff_1").set({
      userId: ALICE_UID,
      ownerId: "sup_1",
      name: "Karim Sheikh",
      role: "Mason",
      rate: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ghost field / @DocumentId id leakage
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("staff").doc("staff_bad").set({
      id: "staff_bad",
      userId: ALICE_UID,
      ownerId: "own",
      name: "Bad",
      rate: 500,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject negative rate
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("staff").doc("staff_neg").set({
      userId: ALICE_UID,
      ownerId: "own",
      name: "Neg Rate",
      rate: -10,
      createdAt: now,
      updatedAt: now,
    })
  );

  // List query succeeds for owner
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("staff").get());

  // Cross-user list fails
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("staff").get());
});

test("Payments, Invoices, Stock, Dispatches, and Attendance rules", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 4000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").set({
      userId: ALICE_UID,
      date: "2026-12-29",
      staffId: "staff_1",
      staffName: "Karim Sheikh",
      ownerId: "sup_1",
      amount: 2000,
      type: "debit",
      payMode: "UPI",
      managerName: "Rousan Ali",
      note: "Advance",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("payments").doc("pay_credit").set({
      userId: ALICE_UID,
      date: "2026-12-29",
      staffId: "staff_1",
      staffName: "Karim Sheikh",
      ownerId: "sup_1",
      amount: 500,
      type: "credit",
      managerName: "Rousan Ali",
      note: "Overtime Bonus",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid payment type
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("payments").doc("pay_bad_type").set({
      userId: ALICE_UID,
      date: "2026-12-29",
      staffId: "staff_1",
      staffName: "Karim Sheikh",
      ownerId: "sup_1",
      amount: 500,
      type: "invalid",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject zero or negative payment
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("payments").doc("pay_bad").set({
      userId: ALICE_UID,
      date: "2026-12-29",
      staffId: "staff_1",
      staffName: "Karim Sheikh",
      ownerId: "sup_1",
      amount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid invoice create + GST filing toggle update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").set({
      userId: ALICE_UID,
      no: "INV-1",
      date: "2026-12-29",
      party: "East Telecom",
      partyAddress: "Salt Lake Sector V, Kolkata",
      project: "Barasat Fiber Line",
      poNo: "PO-2026-091",
      description: "Underground OFC trenching and duct laying",
      items: [{ desc: "OFC Laying", qty: 2.5, unit: "km", rate: 10000 }],
      gstPct: 18,
      tdsPct: 2,
      retPct: 5,
      subtotal: 25000,
      gstAmount: 4500,
      tdsAmount: 500,
      retentionAmount: 1250,
      netTotal: 27750,
      gstStatus: "pending",
      gstFiledDate: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("invoices").doc("inv_1").update({
      gstStatus: "filed",
      gstFiledDate: "2026-12-29",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Stock item and dispatch
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("stockItems").doc("stk_1").set({
      userId: ALICE_UID,
      name: "OFC Cable",
      unit: "km",
      qty: 50,
      mainLoc: "Main Store",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("dispatches").doc("dsp_1").set({
      userId: ALICE_UID,
      date: "2026-12-29",
      itemId: "stk_1",
      itemName: "OFC Cable",
      qty: 12.5,
      fromLoc: "Main Store",
      toLoc: "Barasat Site",
      project: "Barasat Fiber Line",
      note: "WB-01-1234",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Attendance deterministic key YYYY-MM-DD_staffId
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("attendance").doc("2026-12-29_staff_1").set({
      userId: ALICE_UID,
      date: "2026-12-29",
      staffId: "staff_1",
      status: "P",
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("attendance").doc("2026-12-29_staff_1").update({
      status: "A",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Invalid attendance status fails
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("attendance").doc("2026-12-29_staff_1").update({
      status: "INVALID",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamp fails
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("stockItems").doc("stk_future").set({
      userId: ALICE_UID,
      name: "Future Pipe",
      unit: "mtr",
      qty: 10,
      mainLoc: "Main Store",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
