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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, createdAt) {
  return {
    userId: uid,
    displayName: "Alice Snake",
    highScore: 0,
    totalApplesCollected: 0,
    bestLength: 4,
    totalRuns: 0,
    selectedSkinId: "mint",
    unlockedBiomes: ["green_plains"],
    redApples: 0,
    goldenApples: 0,
    purpleApples: 0,
    blueApples: 0,
    rainbowApples: 0,
    discoveredSecrets: [],
    completedQuests: [],
    musicEnabled: true,
    sfxEnabled: true,
    musicVolume: 0.55,
    sfxVolume: 0.75,
    showTouchDpad: true,
    createdAt,
    updatedAt: createdAt,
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

test("Unauthenticated user cannot read or write user progress or runs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("runs").get()
  );
});

test("Owner can create and partially update progress, while rejecting ghost fields and immutable mutations", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, created))
  );

  // Action 1: Apple collected update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalApplesCollected: 1,
      redApples: 1,
      highScore: 10,
      bestLength: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action 4: Change skin
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedSkinId: "amber_dune",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Action 5: Update settings
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      musicEnabled: false,
      musicVolume: 0.4,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      selectedSkinId: "prism",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user access to profile and runs is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const created = new Date(Date.now() - 10000);
    await db.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, created));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("runs")
      .doc("run_1")
      .set({
        userId: BOB_UID,
        score: 120,
        length: 12,
        applesCollected: 8,
        biomesVisited: 2,
        secretsFound: 1,
        createdAt: created,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      highScore: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("runs").get()
  );
});

test("Owner can create and list runs subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_1")
      .set({
        userId: ALICE_UID,
        score: 245,
        length: 18,
        applesCollected: 14,
        biomesVisited: 3,
        secretsFound: 1,
        createdAt: now,
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("runs").get()
  );
});
