const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_carepulse_1";
const BOB_UID = "bob_carepulse_2";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validAppointmentPayload(uid) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    appointmentId: "APT-1798354830347-3482",
    sessionId: "cell-0de8bb0807",
    patientName: "Rahul",
    patientAge: 28,
    phoneNumber: "7010623482",
    phoneDigitStyle: "en",
    thirdParty: false,
    hospital: "Ragul Multi Speciality Hospital",
    reasonForConsultation: "fever",
    status: "booked",
    bookingSource: "voice_ai",
    appointmentDate: "2026-12-27",
    requestedAt: now,
    createdAt: now,
    updatedAt: now,
  };
}

function validLogPayload(uid) {
  return {
    userId: uid,
    sessionId: "cell-0de8bb0807",
    sender: "ai",
    stateTag: "SPEAKING",
    message: "Vanakkam! Ragul Multi Speciality Hospital. Appointment book pannanuma?",
    timestampLabel: "12:29:41",
    createdAt: new Date(Date.now() - 1000),
  };
}

function validBridgeConfigPayload(uid) {
  return {
    userId: uid,
    hospitalName: "Ragul Multi Speciality Hospital",
    persona: "RECEPTIONIST",
    languageMode: "tanglish",
    sipPort: 5060,
    bluetoothHfpEnabled: true,
    speakerFallbackEnabled: false,
    autoAnswerEnabled: true,
    hospitalHours: "8:00 AM - 9:00 PM",
    updatedAt: new Date(Date.now() - 1000),
  };
}

test("Unauthenticated users are denied all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection(`users/${ALICE_UID}/appointments`).get());
  await assertFails(
    unauth.doc(`users/${ALICE_UID}/appointments/apt_1`).set(validAppointmentPayload(ALICE_UID))
  );
  await assertFails(unauth.collection(`users/${ALICE_UID}/callLogs`).get());
  await assertFails(unauth.doc(`users/${ALICE_UID}/bridgeConfig/default`).get());
});

test("Cross-user isolation: Bob cannot read or mutate Alice's records", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.doc(`users/${ALICE_UID}/appointments/apt_1`).set(validAppointmentPayload(ALICE_UID));
    await adminDb.doc(`users/${ALICE_UID}/callLogs/log_1`).set(validLogPayload(ALICE_UID));
    await adminDb.doc(`users/${ALICE_UID}/bridgeConfig/default`).set(validBridgeConfigPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/appointments`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/appointments/apt_1`).get());
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/appointments/apt_1`).update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/callLogs`).get());
  await assertFails(bobDb.doc(`users/${ALICE_UID}/bridgeConfig/default`).get());
});

test("Appointments: create, reschedule, cancel, and terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.doc(`users/${ALICE_UID}/appointments/apt_1`);

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(ref.set(validAppointmentPayload(ALICE_UID)));

  // Reject extra `id` field / shadow field
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/appointments/apt_bad`).set({
      ...validAppointmentPayload(ALICE_UID),
      id: "apt_bad",
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/appointments/apt_future`).set({
      ...validAppointmentPayload(ALICE_UID),
      createdAt: new Date(Date.now() + 60000),
    })
  );

  // Valid reschedule partial update
  await assertSucceeds(
    ref.update({
      status: "rescheduled",
      previousAppointmentDate: "2026-12-27",
      appointmentDate: "2026-12-28",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating immutable createdAt
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Valid cancel
  await assertSucceeds(
    ref.update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Terminal state lock: cancelled appointment cannot be edited
  await assertFails(
    ref.update({
      status: "rescheduled",
      previousAppointmentDate: "2026-12-28",
      appointmentDate: "2026-12-29",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // List query succeeds on owner subcollection
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/appointments`).get());
});

test("CallLogs: create and delete allowed; update forbidden", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.doc(`users/${ALICE_UID}/callLogs/log_1`);

  await assertSucceeds(ref.set(validLogPayload(ALICE_UID)));
  await assertFails(ref.update({ message: "tampered" }));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/callLogs`).get());
  await assertSucceeds(ref.delete());
});

test("BridgeConfig: create, update, and SIP port bounds enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.doc(`users/${ALICE_UID}/bridgeConfig/default`);

  await assertSucceeds(ref.set(validBridgeConfigPayload(ALICE_UID)));
  await assertSucceeds(
    ref.update({
      sipPort: 5070,
      languageMode: "tamil",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    ref.update({
      sipPort: 80, // Below 1024 minimum
      updatedAt: new Date(Date.now() - 400),
    })
  );
});
