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

test("Owner can create, update, list, and delete valid loans with monthly installment fee, while invalid loans and cross-user access fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 5000);

  // Unauthenticated cannot read or write loans
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("loans").get());

  // Valid loan create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("loans").doc("l_1").set({
      userId: ALICE_UID,
      localId: 1,
      direction: "BORROW",
      sourceType: "QUICK_LOAN_WALLET",
      counterpartyName: "MoMo Ví Trả Sau",
      title: "Mua điện thoại trả góp",
      principalAmount: 12000000,
      monthlyFee: 180000,
      totalInstallments: 12,
      paidInstallments: 0,
      paidAmount: 0,
      monthlyDueDay: 15,
      startDateMillis: Date.now() - 10000,
      nextDueDateMillis: Date.now() + 86400000 * 10,
      walletLocalId: 1,
      reminderEnabled: true,
      reminderDaysBefore: 3,
      status: "ACTIVE",
      note: "Trả góp 12 tháng",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid update (payment + reminder)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("loans").doc("l_1").update({
      paidInstallments: 1,
      paidAmount: 1180000,
      reminderEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid sourceType or negative monthlyFee
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("loans").doc("l_bad").set({
      userId: ALICE_UID,
      localId: 2,
      direction: "BORROW",
      sourceType: "UNKNOWN_TYPE",
      counterpartyName: "Test",
      title: "Bad loan",
      principalAmount: 1000000,
      monthlyFee: -500,
      totalInstallments: 6,
      paidInstallments: 0,
      paidAmount: 0,
      monthlyDueDay: 5,
      startDateMillis: Date.now(),
      nextDueDateMillis: Date.now(),
      reminderEnabled: true,
      reminderDaysBefore: 3,
      status: "ACTIVE",
      note: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("loans").doc("l_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("loans").doc("l_1").delete());

  // Owner can list & delete
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("loans").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("loans").doc("l_1").delete());
});

