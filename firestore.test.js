const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_001";
const BOB = "bob_uid_002";
const CHARLIE = "charlie_uid_003";
const ROOM_CODE = "ICE749";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "SanjayV",
    skaterColor: "#33E8FF",
    sensitivityPreset: "CUSTOM",
    cameraSensitivity: 70,
    joystickSensitivity: 75,
    horizontalSensitivity: 70,
    verticalSensitivity: 60,
    buttonSizePercent: 60,
    cameraFollowSensitivity: 75,
    skatingAccelSensitivity: 70,
    cameraDistance: 6.5,
    cameraHeight: 3.2,
    driftAssistEnabled: true,
    graphicsPreset: "HIGH",
    fpsCap: 60,
    activeHudSlot: 1,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validHudSlot(uid, slotIndex, ts) {
  return {
    userId: uid,
    slotIndex,
    handedness: "RIGHT",
    actionSpacing: 12.0,
    joystickX: 0.16,
    joystickY: 0.72,
    joystickScale: 1.0,
    joystickAlpha: 0.85,
    jumpX: 0.88,
    jumpY: 0.62,
    jumpScale: 0.9,
    jumpAlpha: 0.85,
    downX: 0.75,
    downY: 0.82,
    downScale: 0.85,
    downAlpha: 0.85,
    frontX: 0.86,
    frontY: 0.79,
    frontScale: 0.95,
    frontAlpha: 0.9,
    fastX: 0.74,
    fastY: 0.64,
    fastScale: 0.85,
    fastAlpha: 0.85,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validRoom(ownerId, ts) {
  return {
    ownerId,
    trackId: "GLACIER",
    laps: 3,
    status: "LOBBY",
    fillWithAiBots: true,
    memberUids: [ownerId],
    maxPlayers: 8,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPlayer(uid, ownerId, ts) {
  return {
    userId: uid,
    roomOwnerId: ownerId,
    displayName: "Skater",
    skaterColor: "#33E8FF",
    ready: false,
    progressMeters: 0.0,
    currentLap: 1,
    finished: false,
    finishTimeMs: 0,
    speedKmh: 0.0,
    connectionState: "ONLINE",
    lastHeartbeatMs: Date.now() - 1000,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users are denied everywhere", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("users").doc(ALICE).set(validProfile(ALICE, ts)));
  await assertFails(db.collection("rooms").doc(ROOM_CODE).get());
  await assertFails(db.collection("rooms").get());
});

test("User profile CRUD and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set(validProfile(ALICE, ts)));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").doc(ALICE).get());

  // Valid partial update preserving createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      cameraSensitivity: 82,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject out-of-range sensitivity and future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      cameraSensitivity: 150,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      cameraSensitivity: 60,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  // Reject immutable createdAt tamper
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("HUD slots CRUD and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const ts = new Date(Date.now() - 4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("hudSlots").doc("slot_1").set(validHudSlot(ALICE, 1, ts))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("hudSlots").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("hudSlots").doc("slot_1").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("hudSlots").doc("slot_9").set(validHudSlot(ALICE, 1, ts))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("hudSlots").doc("slot_1").update({
      jumpScale: 3.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Private multiplayer room lifecycle: create, join, ready, race, kick, terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE).firestore();
  const ts = new Date(Date.now() - 5000);

  // Alice creates room & player doc
  await assertSucceeds(aliceDb.collection("rooms").doc(ROOM_CODE).set(validRoom(ALICE, ts)));
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(ALICE).set(validPlayer(ALICE, ALICE, ts))
  );

  // Alice filtered list succeeds; unfiltered list fails
  await assertSucceeds(
    aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE).get()
  );
  await assertFails(aliceDb.collection("rooms").get());

  // Non-member Bob can lookup by exact room code to join, cannot list players before joining
  await assertSucceeds(bobDb.collection("rooms").doc(ROOM_CODE).get());
  await assertFails(bobDb.collection("rooms").doc(ROOM_CODE).collection("players").get());

  // Bob joins room
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [ALICE, BOB],
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(BOB).set(validPlayer(BOB, ALICE, ts))
  );

  // Bob toggles Ready and updates telemetry
  await assertSucceeds(
    bobDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(BOB).update({
      ready: true,
      progressMeters: 125.5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot modify Alice's player doc or change track settings
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(ALICE).update({
      ready: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc(ROOM_CODE).update({
      trackId: "AURORA",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner Alice starts race and updates track
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).update({
      trackId: "AURORA",
      status: "RACING",
      raceStartedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Charlie cannot join once race has started
  await assertFails(
    charlieDb.collection("rooms").doc(ROOM_CODE).update({
      memberUids: [ALICE, BOB, CHARLIE],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner Alice can kick Bob
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).collection("players").doc(BOB).delete()
  );

  // Finish race -> terminal lock rejects subsequent updates
  await assertSucceeds(
    aliceDb.collection("rooms").doc(ROOM_CODE).update({
      status: "FINISHED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc(ROOM_CODE).update({
      trackId: "FROSTPEAK",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});
