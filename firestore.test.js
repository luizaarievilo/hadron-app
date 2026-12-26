const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_hadron_1";
const BOB_UID = "bob_hadron_2";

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

function validObservationPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    targetId: "sirius",
    targetName: "Sirius",
    targetType: "STAR",
    ra: "06h 45m 09s",
    dec: "−16° 42′ 58″",
    altitudeDeg: 42.5,
    azimuthDeg: 145.2,
    observerLat: -23.5505,
    observerLon: -46.6333,
    instrument: "BINOCULARS",
    skyCondition: "CLEAR",
    notes: "Brilho intenso no quadrante sudeste.",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validAlertPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    eventId: "evt_quadrantids_2027",
    eventTitle: "Chuva de Meteoros Quadrântidas",
    eventDateIso: "2027-01-03T23:00Z",
    enabled: true,
    leadMinutes: 60,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write observations or event alerts", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).collection("observations").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("observations").doc("obs_1").set(
      validObservationPayload(ALICE_UID)
    )
  );
  await assertFails(db.collection("users").doc(ALICE_UID).collection("eventAlerts").get());
});

test("Owner can list empty subcollections, create, partially update, and delete observation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("observations");

  // Empty list must succeed without referencing existing()
  await assertSucceeds(col.get());

  // Create matching HadronRepository.addObservation payload (no `id` key)
  await assertSucceeds(col.doc("obs_1").set(validObservationPayload(ALICE_UID)));

  // Partial update matching HadronRepository.updateObservation
  await assertSucceeds(
    col.doc("obs_1").update({
      targetName: "Sirius A",
      instrument: "TELESCOPE",
      skyCondition: "PARTIAL",
      notes: "Visão limpa com ocular 25mm",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field, `@DocumentId` id field, future timestamp, and immutable createdAt overwrite
  await assertFails(col.doc("obs_2").set(validObservationPayload(ALICE_UID, { id: "obs_2" })));
  await assertFails(col.doc("obs_3").set(validObservationPayload(ALICE_UID, { isVerified: true })));
  await assertFails(
    col.doc("obs_4").set(validObservationPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );
  await assertFails(
    col.doc("obs_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete succeeds
  await assertSucceeds(col.doc("obs_1").delete());
});

test("Cross-user access to observations and eventAlerts is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const bobDb = ctx.firestore();
    await bobDb.collection("users").doc(BOB_UID).collection("observations").doc("obs_b").set(
      validObservationPayload(BOB_UID)
    );
    await bobDb.collection("users").doc(BOB_UID).collection("eventAlerts").doc("evt_quadrantids_2027").set(
      validAlertPayload(BOB_UID)
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("observations").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("observations").doc("obs_b").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("observations").doc("obs_b").update({
      notes: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("eventAlerts").get());
});

test("Owner can create and update event alerts with immutable eventId guard", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("eventAlerts").doc("evt_quadrantids_2027");

  await assertSucceeds(docRef.set(validAlertPayload(ALICE_UID)));
  await assertSucceeds(
    docRef.update({
      enabled: false,
      leadMinutes: 120,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    docRef.update({
      eventId: "tampered_id",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
