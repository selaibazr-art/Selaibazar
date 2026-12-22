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

test("Unauthenticated users cannot read or write any SelaiBazar documents", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("wishlist").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Unauthorized",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, update, and read own profile; ghost fields and immutable mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Tailor",
      email: "alice@example.com",
      phone: "9876543210",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Boutique",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost/role escalation field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future Alice",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation blocks reading or mutating another customer's profile, wishlist, or cart", async () => {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(BOB_UID).collection("wishlist").doc("prod_1").set({
      userId: BOB_UID,
      productId: "prod_1",
      title: "Silk Thread",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(BOB_UID).collection("cart").doc("prod_1_red_m").set({
      userId: BOB_UID,
      productId: "prod_1",
      title: "Silk Thread",
      quantity: 2,
      unitPrice: 120,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("wishlist").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("cart").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("wishlist").doc("prod_1").delete());
});

test("Owner can manage wishlist and cart subcollections matching Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").doc("item_101").set({
      userId: ALICE_UID,
      productId: "item_101",
      title: "Gold Lace Roll",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").doc("item_101_gold_5m").set({
      userId: ALICE_UID,
      productId: "item_101",
      title: "Gold Lace Roll",
      color: "Gold",
      size: "5m",
      quantity: 2,
      unitPrice: 199,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").doc("item_101_gold_5m").update({
      quantity: 3,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative price or zero quantity
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("cart").doc("item_bad").set({
      userId: ALICE_UID,
      productId: "item_bad",
      title: "Bad Item",
      quantity: 0,
      unitPrice: -50,
      createdAt: now,
      updatedAt: now,
    })
  );
  // Reject @DocumentId 'id' field leakage
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wishlist").doc("item_102").set({
      id: "item_102",
      userId: ALICE_UID,
      productId: "item_102",
      title: "Extra ID",
      createdAt: now,
      updatedAt: now,
    })
  );
});
