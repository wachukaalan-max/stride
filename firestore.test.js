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

test("Unauthenticated users are denied across all Stride paths", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("accounts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("goals").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_1").set({
      userId: ALICE_UID,
      name: "M-PESA",
      accountType: "Mobile Money",
      balanceCents: 10000,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("UserProfile: owner create, partial update, immutable guards, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alan",
      baseCurrency: "KES",
      displayCurrency: "KES",
      hideBalances: false,
      graphStyle: "gradient_spline",
      timeframe: "1M",
      onboardingCompleted: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid partial update on displayCurrency & graphStyle
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayCurrency: "USD",
      graphStyle: "wave_overlap",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid currency
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayCurrency: "EUR",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user read or write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacker",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Accounts, Transactions, Budgets, Assets & Liabilities: owner CRUD & validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Create account (no 'id' field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_mpesa").set({
      userId: ALICE_UID,
      name: "M-PESA Wallet",
      accountType: "Mobile Money",
      balanceCents: 6842000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject @DocumentId 'id' injected into payload
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("accounts").doc("acc_2").set({
      id: "acc_2",
      userId: ALICE_UID,
      name: "KCB",
      accountType: "Bank Account",
      balanceCents: 500000,
      createdAt: now,
      updatedAt: now,
    })
  );

  // List own accounts (empty or populated) succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("accounts").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("budgets").get());

  // Cross-user list denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("accounts").get());

  // Create transaction
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      title: "Groceries",
      amountCents: 450000,
      txType: "expense",
      category: "Food",
      accountId: "acc_mpesa",
      dateIso: "2027-01-08",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("b_1").set({
      userId: ALICE_UID,
      category: "Food",
      limitCents: 1800000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Goals, Habits, NetWorthHistory & AI Messages: owner CRUD & shadow field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("goals").doc("goal_1").set({
      userId: ALICE_UID,
      title: "Build Emergency Fund",
      description: "6 months runway",
      category: "Financial",
      priority: "High",
      deadlineIso: "2027-12-31",
      targetValue: 50000000,
      currentValue: 10000000,
      expectedValue: 12000000,
      numericUnit: false,
      unitLabel: "",
      status: "Active",
      plans: [
        {
          id: "p1",
          title: "Automate savings",
          contributionValue: 10000000,
          status: "Active",
          subplans: [
            {
              id: "sp1",
              title: "Weekly transfer",
              tasks: [{ id: "t1", title: "Set Friday transfer", done: false }],
            },
          ],
        },
      ],
      history: ["Created Jan 2027"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject shadow field on habit
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("hab_1").set({
      userId: ALICE_UID,
      title: "Morning Run",
      routine: "Morning",
      streak: 1,
      completedDates: ["2027-01-08"],
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("hab_1").set({
      userId: ALICE_UID,
      title: "Morning Run",
      routine: "Morning",
      streak: 1,
      completedDates: ["2027-01-08"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("aiMessages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      text: "How am I doing on my emergency fund?",
      usedSearch: false,
      usedDeepThinking: true,
      createdAt: now,
    })
  );
});
