const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-scrimvau-bddb03ab-d5b5-4963-bb92-b6f3723f25ff";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DATABASE_ID,
      rules: fs.readFileSync("./firestore.rules", "utf8"),
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

function validProfile(uid, extra = {}) {
  return {
    userId: uid,
    displayName: "Lokesh FF",
    email: "lokesh@example.com",
    photoUrl: "https://example.com/photo.png",
    defaultTeamName: "Blood Bath eSports",
    defaultPlayerNames: ["Player1", "Player2", "Player3", "Player4"],
    createdAt: new Date(Date.now() - 2000),
    updatedAt: new Date(Date.now() - 1000),
    ...extra,
  };
}

function validLobby(uid, extra = {}) {
  return {
    userId: uid,
    dateIso: "2026-12-27",
    lobbyName: "3:00 PM/27 DEC",
    teamName: "Blood Bath eSports",
    playerNames: ["Player1", "Player2"],
    organizer: "Pro Scrims WA",
    slotNumber: "12",
    timeLabel: "3:00 PM",
    plannedMatches: 6,
    lobbyAccentKey: "OCEAN",
    overallStanding: 1,
    clientCreatedAt: 1735300000000,
    clientUpdatedAt: 1735300100000,
    matches: [
      {
        id: "m-1",
        matchNumber: 1,
        mapName: "Bermuda",
        rank: 1,
        kills: 10,
        placementPoints: 12,
        killPoints: 10,
        totalPoints: 22,
        notes: "Booyah rush",
        timestamp: 1735300100000,
      },
    ],
    createdAt: new Date(Date.now() - 2000),
    updatedAt: new Date(Date.now() - 1000),
    ...extra,
  };
}

test("unauthenticated users cannot read or write profiles or lobbies", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("lobbies").doc("l1").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("lobbies").get());
});

test("owner can create, read, update, and delete own profile; non-owner denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);
  await assertSucceeds(aliceRef.set(validProfile(ALICE_UID)));
  await assertSucceeds(aliceRef.get());

  // Cannot list /users collection (prevents PII scraping)
  await assertFails(aliceDb.collection("users").get());

  // Bob cannot read, update, or delete Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).delete());

  // Alice can update allowed fields while keeping createdAt & userId immutable
  await assertSucceeds(
    aliceRef.update({
      displayName: "Lokesh Updated",
      defaultTeamName: "Nova Squad",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice cannot mutate userId or createdAt
  await assertFails(
    aliceRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Future timestamps rejected
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set(
      validProfile(BOB_UID, { createdAt: new Date(Date.now() + 60000), updatedAt: new Date(Date.now() + 60000) })
    )
  );

  await assertSucceeds(aliceRef.delete());
});

test("owner can create, list, update, delete lobbies; cross-user & invalid payloads denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const aliceLobbyRef = aliceDb.collection("users").doc(ALICE_UID).collection("lobbies").doc("lobby-1");
  await assertSucceeds(aliceLobbyRef.set(validLobby(ALICE_UID)));
  await assertSucceeds(aliceLobbyRef.get());

  // Owner list query succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("lobbies").get());

  // Non-owner read, list, write, delete all fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("lobbies").doc("lobby-1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("lobbies").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("lobbies").doc("lobby-2").set(validLobby(BOB_UID))
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("lobbies").doc("lobby-1").delete());

  // Update with updated fields & clientUpdatedAt succeeds
  await assertSucceeds(
    aliceLobbyRef.update({
      lobbyName: "3:00 PM/27 DEC #2",
      lobbyAccentKey: "EMERALD",
      clientUpdatedAt: 1735300200000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cannot inject unknown fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("lobbies").doc("lobby-extra").set(
      validLobby(ALICE_UID, { isAdmin: true })
    )
  );

  // Cannot spoof userId or exceed bounds
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("lobbies").doc("lobby-bad-uid").set(
      validLobby(BOB_UID)
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("lobbies").doc("lobby-bad-stand").set(
      validLobby(ALICE_UID, { overallStanding: 99 })
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("lobbies").doc("lobby-bad-matches").set(
      validLobby(ALICE_UID, { plannedMatches: 50 })
    )
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("lobbies").doc("lobby-bad-future").set(
      validLobby(ALICE_UID, { updatedAt: new Date(Date.now() + 60000) })
    )
  );

  // Immutable userId / createdAt cannot change on update
  await assertFails(
    aliceLobbyRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceLobbyRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete succeeds
  await assertSucceeds(aliceLobbyRef.delete());
});
