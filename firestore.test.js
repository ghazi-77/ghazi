const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

function validCreatePayload(uid, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "مقدمة في هياكل البيانات",
    courseName: "علوم الحاسوب",
    durationMs: 120000,
    transcriptionStatus: "COMPLETED",
    reviewStatus: "UNREVIEWED",
    rawTranscript: "نص خام تجريبي للمحاضرة",
    refinedTranscript: "نص أكاديمي منقح",
    segmentCount: 4,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated user cannot read, list, or write lectures", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const col = unauthDb.collection("users").doc(ALICE_UID).collection("lectures");
  await assertFails(col.get());
  await assertFails(col.doc("lec_1").get());
  await assertFails(col.doc("lec_1").set(validCreatePayload(ALICE_UID)));
});

test("Authenticated owner can create, read, list, partially update, and delete lecture", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("lectures").doc("lec_01");

  await assertSucceeds(docRef.set(validCreatePayload(ALICE_UID)));
  await assertSucceeds(docRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("lectures").get());

  await assertSucceeds(
    docRef.update({
      title: "هياكل البيانات المتقدمة",
      reviewStatus: "APPROVED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(docRef.delete());
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("lectures")
      .doc("bob_lec")
      .set(validCreatePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobCol = aliceDb.collection("users").doc(BOB_UID).collection("lectures");
  await assertFails(bobCol.get());
  await assertFails(bobCol.doc("bob_lec").get());
  await assertFails(bobCol.doc("bob_lec").update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobCol.doc("bob_lec").delete());
});

test("Rejects @DocumentId 'id' field, ghost fields, invalid enum, future timestamp, and immutable mutation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("lectures");

  // Extra @DocumentId 'id' key rejected
  await assertFails(col.doc("bad_id").set(validCreatePayload(ALICE_UID, { id: "bad_id" })));

  // Ghost field rejected (Shadow Update test)
  await assertFails(col.doc("ghost").set(validCreatePayload(ALICE_UID, { isAdmin: true })));

  // Invalid enum rejected
  await assertFails(col.doc("bad_enum").set(validCreatePayload(ALICE_UID, { transcriptionStatus: "BOGUS" })));

  // Tampered future timestamp rejected
  await assertFails(
    col.doc("future_ts").set(validCreatePayload(ALICE_UID, { updatedAt: new Date(Date.now() + 60000) }))
  );

  // Oversized title rejected
  await assertFails(col.doc("long_title").set(validCreatePayload(ALICE_UID, { title: "a".repeat(250) })));

  // Spoofed userId rejected
  await assertFails(col.doc("spoof").set(validCreatePayload(BOB_UID)));

  // Valid create followed by forbidden immutable createdAt mutation
  await assertSucceeds(col.doc("ok_lec").set(validCreatePayload(ALICE_UID)));
  await assertFails(
    col.doc("ok_lec").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    col.doc("ok_lec").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
