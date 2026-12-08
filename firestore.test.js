const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("wallets").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      localId: 1,
      amount: 50000,
      type: "EXPENSE",
      walletLocalId: 1,
      note: "Pho",
      transactionDate: Date.now(),
      source: "MANUAL",
      status: "CONFIRMED",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, update, and delete valid wallets and transactions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("wallet_1").set({
      userId: ALICE_UID,
      localId: 1,
      name: "Vietcombank",
      type: "BANK",
      balance: 15000000,
      initialBalance: 15000000,
      linkedPackageName: "com.VCB",
      accountSuffix: "1234",
      iconName: "account_balance",
      colorHex: "#006A4E",
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("wallet_1").update({
      balance: 14950000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      localId: 1,
      amount: 50000,
      type: "EXPENSE",
      walletLocalId: 1,
      categoryLocalId: 1,
      note: "Bún bò Huế",
      transactionDate: Date.now(),
      source: "NOTIFICATION",
      rawNotificationHash: "abc123",
      status: "CONFIRMED",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").delete());
});

test("Reject invalid amounts, ghost fields, extra @DocumentId field, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  // Zero amount rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_bad").set({
      userId: ALICE_UID,
      localId: 2,
      amount: 0,
      type: "EXPENSE",
      walletLocalId: 1,
      note: "Zero",
      transactionDate: Date.now(),
      source: "MANUAL",
      status: "CONFIRMED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Ghost field / @DocumentId id rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallets").doc("wallet_bad").set({
      id: "wallet_bad",
      userId: ALICE_UID,
      localId: 2,
      name: "Cash",
      type: "CASH",
      balance: 0,
      initialBalance: 0,
      iconName: "payments",
      colorHex: "#0F6B5E",
      archived: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Tampered future createdAt rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("budgets").doc("budget_bad").set({
      userId: ALICE_UID,
      localId: 1,
      amountLimit: 5000000,
      monthYear: "2026-12",
      alertPercent: 80,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(ALICE_UID).collection("wallets").doc("wallet_1").set({
      userId: ALICE_UID,
      localId: 1,
      name: "Tiền mặt",
      type: "CASH",
      balance: 500000,
      initialBalance: 500000,
      iconName: "payments",
      colorHex: "#0F6B5E",
      archived: false,
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("wallets").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("wallets").doc("wallet_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("wallets").doc("wallet_1").update({
      balance: 0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("wallets").doc("wallet_1").delete());
});
