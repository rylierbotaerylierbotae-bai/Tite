const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_123";
const BOB_UID = "bob_other_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProductPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Keychron Q1 Pro Wireless Keyboard",
    brand: "Keychron",
    description: "Custom CNC aluminum mechanical keyboard with QMK/VIA support.",
    category: "TECH",
    imageKey: "tech",
    affiliateUrl: "https://partner.keychron.com/q1-pro?ref=sponsorcart",
    affiliateTag: "sponsorcart-20",
    priceCents: 19900,
    commissionBps: 1200,
    active: true,
    clicks: 0,
    conversions: 0,
    totalSalesCents: 0,
    totalProfitCents: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validTransactionPayload(uid, productId, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    productId,
    productTitle: "Keychron Q1 Pro Wireless Keyboard",
    brand: "Keychron",
    quantity: 2,
    unitPriceCents: 19900,
    grossAmountCents: 39800,
    commissionBps: 1200,
    profitCents: 4776,
    status: "COMPLETED",
    buyerLabel: "Storefront Checkout",
    createdAt: now,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write products or transactions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(
    unauthDb.doc(`users/${ALICE_UID}/products/prod_1`).set(validProductPayload(ALICE_UID))
  );
});

test("Owner can create, list, edit, increment clicks, and delete products", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const prodRef = aliceDb.doc(`users/${ALICE_UID}/products/prod_1`);

  await assertSucceeds(prodRef.set(validProductPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/products`).get());

  // Catalog edit preserving immutable userId & createdAt
  await assertSucceeds(
    prodRef.update({
      title: "Keychron Q1 Pro SE",
      commissionBps: 1500,
      active: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Click increment action
  await assertSucceeds(
    prodRef.update({
      clicks: 1,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertSucceeds(prodRef.delete());
});

test("Rejects @DocumentId id key, ghost fields, future timestamps, and invalid URLs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Extra @DocumentId `id` field
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/products/prod_bad_id`).set(
      validProductPayload(ALICE_UID, { id: "prod_bad_id" })
    )
  );

  // Shadow/ghost field
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/products/prod_ghost`).set(
      validProductPayload(ALICE_UID, { isVerifiedAdmin: true })
    )
  );

  // Future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/products/prod_future`).set(
      validProductPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Non-http URL
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/products/prod_js`).set(
      validProductPayload(ALICE_UID, { affiliateUrl: "javascript:alert(1)" })
    )
  );
});

test("Atomic transaction creation + product conversion increment succeeds for existing product", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const prodRef = aliceDb.doc(`users/${ALICE_UID}/products/prod_1`);
  await assertSucceeds(prodRef.set(validProductPayload(ALICE_UID)));

  const txRef = aliceDb.doc(`users/${ALICE_UID}/transactions/tx_1`);
  const batch = aliceDb.batch();
  batch.set(txRef, validTransactionPayload(ALICE_UID, "prod_1"));
  batch.update(prodRef, {
    conversions: 2,
    totalSalesCents: 39800,
    totalProfitCents: 4776,
    updatedAt: new Date(Date.now() - 300),
  });
  await assertSucceeds(batch.commit());

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/transactions`).get());

  // Transactions are immutable (updates rejected)
  await assertFails(txRef.update({ profitCents: 99999 }));
});

test("Rejects orphaned transaction for non-existent product or tampered math", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const prodRef = aliceDb.doc(`users/${ALICE_UID}/products/prod_1`);
  await assertSucceeds(prodRef.set(validProductPayload(ALICE_UID)));

  // Orphaned productId
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_orphan`).set(
      validTransactionPayload(ALICE_UID, "missing_prod")
    )
  );

  // Tampered grossAmountCents != unitPriceCents * quantity
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_math`).set(
      validTransactionPayload(ALICE_UID, "prod_1", { grossAmountCents: 100 })
    )
  );
});

test("Cross-user isolation: Bob cannot read or mutate Alice's products or transactions", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.doc(`users/${ALICE_UID}/products/prod_1`).set(validProductPayload(ALICE_UID));
    await db.doc(`users/${ALICE_UID}/transactions/tx_1`).set(validTransactionPayload(ALICE_UID, "prod_1"));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/products`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/products/prod_1`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/products/prod_1`).update({ clicks: 99 }));
  await assertFails(bobDb.doc(`users/${ALICE_UID}/products/prod_1`).delete());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/transactions`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/transactions/tx_1`).get());
});
