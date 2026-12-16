const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_alice_uid";
const GUEST_UID = "guest_bob_uid";
const OUTSIDER_UID = "outsider_charlie_uid";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validRoomPayload(hostUid, publicRoom = true) {
  const ts = new Date(Date.now() - 2000);
  return {
    roomCode: "SW48KP",
    roomName: "База Алисы",
    hostUid,
    hostName: "Алиса",
    seed: 12345678,
    publicRoom,
    active: true,
    maxPlayers: 4,
    memberUids: [hostUid],
    rosterJson: "[]",
    worldSnapshotJson: "{}",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLeaderboardPayload(uid, highScore = 450) {
  return {
    uid,
    displayName: "Игрок",
    highScore,
    bestLength: 18,
    totalApples: 35,
    unlockedBiomesCount: 5,
    unlockedSkinsCount: 12,
    selectedSkinId: "mint",
    survivalMaxLevel: 3,
    updatedAt: new Date(Date.now() - 1000),
  };
}

function validCloudSavePayload(uid) {
  return {
    uid,
    highScore: 450,
    totalApplesCollected: 35,
    bestLength: 18,
    totalRuns: 6,
    selectedSkinId: "mint",
    selectedSkinStyle: "segmented",
    unlockedBiomesCsv: "green_plains,desert",
    appleCountsJson: "{\"red\":20}",
    discoveredSecretsCsv: "sec_1",
    completedQuestsCsv: "apples_10",
    unlockedSpecialSkinsCsv: "",
    settingsJson: "{\"musicEnabled\":true}",
    updatedAt: new Date(Date.now() - 1000),
  };
}

function validSurvivalWorldPayload(uid, worldKey = "seed_777") {
  return {
    uid,
    worldKey,
    slotName: "Мой мир",
    seed: 777,
    level: 4,
    updatedAtMs: 1730000000000,
    statePayload: "SWZ1:mockPayload",
    updatedAt: new Date(Date.now() - 1000),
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

test("Unauthenticated user: cannot read, list, or create online rooms", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb
      .collection("online_rooms")
      .where("active", "==", true)
      .where("publicRoom", "==", true)
      .get()
  );
  await assertFails(
    unauthDb.collection("online_rooms").doc("SW48KP").get()
  );
  await assertFails(
    unauthDb.collection("online_rooms").doc("SW48KP").set(validRoomPayload(HOST_UID))
  );
});

test("Host creates room; non-host cannot impersonate hostUid or hijack room", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const guestDb = testEnv.authenticatedContext(GUEST_UID).firestore();

  await assertSucceeds(
    hostDb.collection("online_rooms").doc("SW48KP").set(validRoomPayload(HOST_UID, true))
  );

  // Guest cannot spoof hostUid
  await assertFails(
    guestDb.collection("online_rooms").doc("FAKE99").set(validRoomPayload(HOST_UID, true))
  );

  // Guest cannot overwrite room metadata as host
  await assertFails(
    guestDb.collection("online_rooms").doc("SW48KP").update({
      roomName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Public vs private room queries match Kotlin repository filters", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const guestDb = testEnv.authenticatedContext(GUEST_UID).firestore();

  await assertSucceeds(
    hostDb.collection("online_rooms").doc("PUB123").set(validRoomPayload(HOST_UID, true))
  );
  await assertSucceeds(
    hostDb.collection("online_rooms").doc("PRIV99").set({
      ...validRoomPayload(HOST_UID, false),
      roomCode: "PRIV99",
    })
  );

  // Matches Kotlin query: public active rooms
  await assertSucceeds(
    guestDb
      .collection("online_rooms")
      .where("active", "==", true)
      .where("publicRoom", "==", true)
      .get()
  );

  // Unfiltered list query on online_rooms is denied by rules
  await assertFails(guestDb.collection("online_rooms").get());

  // Direct lookup of private room by code succeeds for authenticated player
  await assertSucceeds(guestDb.collection("online_rooms").doc("PRIV99").get());
});

test("Cross-home player join, player state isolation, and event messaging", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const guestDb = testEnv.authenticatedContext(GUEST_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await assertSucceeds(
    hostDb.collection("online_rooms").doc("SW48KP").set(validRoomPayload(HOST_UID, true))
  );

  // Outsider cannot write player state or events before joining memberUids
  await assertFails(
    outsiderDb
      .collection("online_rooms")
      .doc("SW48KP")
      .collection("players")
      .doc(OUTSIDER_UID)
      .set({
        uid: OUTSIDER_UID,
        playerId: "p_out",
        name: "Злоумышленник",
        colorArgb: -1,
        payloadJson: "{}",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Guest joins by appending ONLY themselves to memberUids
  await assertSucceeds(
    guestDb.collection("online_rooms").doc("SW48KP").update({
      memberUids: [HOST_UID, GUEST_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Guest writes own player doc, cannot overwrite host player doc
  await assertSucceeds(
    guestDb
      .collection("online_rooms")
      .doc("SW48KP")
      .collection("players")
      .doc(GUEST_UID)
      .set({
        uid: GUEST_UID,
        playerId: "p_guest",
        name: "Боб",
        colorArgb: -16711936,
        payloadJson: "{\"pts\":[]}",
        updatedAt: new Date(Date.now() - 400),
      })
  );

  await assertFails(
    guestDb
      .collection("online_rooms")
      .doc("SW48KP")
      .collection("players")
      .doc(HOST_UID)
      .set({
        uid: HOST_UID,
        playerId: "p_host",
        name: "Подмена",
        colorArgb: -1,
        payloadJson: "{}",
        updatedAt: new Date(Date.now() - 400),
      })
  );

  // Guest emits event with own senderUid
  await assertSucceeds(
    guestDb
      .collection("online_rooms")
      .doc("SW48KP")
      .collection("events")
      .add({
        senderUid: GUEST_UID,
        targetUid: "",
        eventType: "NODE_DELTA",
        payloadJson: "{}",
        createdAt: new Date(Date.now() - 400),
      })
  );

  // Guest cannot spoof senderUid on event
  await assertFails(
    guestDb
      .collection("online_rooms")
      .doc("SW48KP")
      .collection("events")
      .add({
        senderUid: HOST_UID,
        targetUid: "",
        eventType: "NODE_DELTA",
        payloadJson: "{}",
        createdAt: new Date(Date.now() - 400),
      })
  );

  // Guest leaves cleanly by removing only themselves
  await assertSucceeds(
    guestDb.collection("online_rooms").doc("SW48KP").update({
      memberUids: [HOST_UID],
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Leaderboard: auth-gated, sorted single-field query allowed, self-write only", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const guestDb = testEnv.authenticatedContext(GUEST_UID).firestore();

  await assertFails(
    unauthDb
      .collection("leaderboard")
      .where("highScore", ">=", 0)
      .orderBy("highScore", "desc")
      .limit(50)
      .get()
  );

  // Host writes own leaderboard entry
  await assertSucceeds(
    hostDb.collection("leaderboard").doc(HOST_UID).set(validLeaderboardPayload(HOST_UID, 620))
  );

  // Guest cannot overwrite host leaderboard entry or spoof uid
  await assertFails(
    guestDb.collection("leaderboard").doc(HOST_UID).set(validLeaderboardPayload(HOST_UID, 99999))
  );
  await assertFails(
    guestDb.collection("leaderboard").doc(GUEST_UID).set(validLeaderboardPayload(HOST_UID, 99999))
  );

  // Invalid negative score denied
  await assertFails(
    guestDb.collection("leaderboard").doc(GUEST_UID).set(validLeaderboardPayload(GUEST_UID, -10))
  );

  // Guest can query leaderboard matching Kotlin query
  await assertSucceeds(
    guestDb
      .collection("leaderboard")
      .where("highScore", ">=", 0)
      .orderBy("highScore", "desc")
      .limit(50)
      .get()
  );
});

test("User cloud saves & survival worlds: strict per-user isolation", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const guestDb = testEnv.authenticatedContext(GUEST_UID).firestore();

  await assertFails(
    unauthDb.collection("users").doc(HOST_UID).collection("cloud_saves").doc("classic_progress").get()
  );

  // Host saves Classic progress and Survival world backup
  await assertSucceeds(
    hostDb
      .collection("users")
      .doc(HOST_UID)
      .collection("cloud_saves")
      .doc("classic_progress")
      .set(validCloudSavePayload(HOST_UID))
  );
  await assertSucceeds(
    hostDb
      .collection("users")
      .doc(HOST_UID)
      .collection("survival_worlds")
      .doc("seed_777")
      .set(validSurvivalWorldPayload(HOST_UID, "seed_777"))
  );

  // Host can list and read own saves
  await assertSucceeds(
    hostDb.collection("users").doc(HOST_UID).collection("cloud_saves").get()
  );
  await assertSucceeds(
    hostDb.collection("users").doc(HOST_UID).collection("survival_worlds").get()
  );

  // Guest cannot read, list, write, or delete host cloud saves or survival worlds
  await assertFails(
    guestDb
      .collection("users")
      .doc(HOST_UID)
      .collection("cloud_saves")
      .doc("classic_progress")
      .get()
  );
  await assertFails(
    guestDb.collection("users").doc(HOST_UID).collection("survival_worlds").get()
  );
  await assertFails(
    guestDb
      .collection("users")
      .doc(HOST_UID)
      .collection("cloud_saves")
      .doc("classic_progress")
      .set(validCloudSavePayload(HOST_UID))
  );
  await assertFails(
    guestDb
      .collection("users")
      .doc(HOST_UID)
      .collection("survival_worlds")
      .doc("seed_777")
      .delete()
  );
});
