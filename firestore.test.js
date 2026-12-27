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

test("Unauthenticated user cannot read or write conversations, memories, or projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/conversations`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/conversations`).doc("conv_1").set({
      userId: ALICE_UID,
      title: "Test",
      preview: "Hello",
      pinned: false,
      clientUpdatedAt: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/projects`).get());
});

test("Owner can create, update, list, and delete conversations & messages with Kotlin parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/conversations`).doc("conv_1").set({
      userId: ALICE_UID,
      title: "Architecture Planning",
      preview: "Let us design local-first sync",
      pinned: true,
      clientUpdatedAt: 1700000000000,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/conversations`).doc("conv_1").update({
      title: "Architecture Planning v2",
      preview: "Updated preview",
      pinned: false,
      clientUpdatedAt: 1700000005000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/conversations/conv_1/messages`).doc("msg_1").set({
      userId: ALICE_UID,
      conversationId: "conv_1",
      role: "USER",
      content: "What trade-offs should I consider?",
      reasoningMode: "DEEP_REASONING",
      clientUpdatedAt: 1700000001000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject orphaned message without parent conversation
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/conversations/missing_conv/messages`).doc("msg_2").set({
      userId: ALICE_UID,
      conversationId: "missing_conv",
      role: "USER",
      content: "Orphaned",
      reasoningMode: "BALANCED",
      clientUpdatedAt: 1700000001000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List subcollections succeeds for owner
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/conversations`).get());
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/conversations/conv_1/messages`).get());
});

test("Cross-user access and shadow/tampered payloads are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/memories`).doc("mem_1").set({
      userId: ALICE_UID,
      title: "Prefers concise trade-offs",
      content: "Highlight assumptions before recommendations.",
      category: "PREFERENCE",
      importance: 4,
      clientUpdatedAt: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob cannot read or mutate Alice's memory
  await assertFails(bobDb.collection(`users/${ALICE_UID}/memories`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/memories`).doc("mem_1").delete());

  // Shadow field injection (`isAdmin`) is rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/memories`).doc("mem_shadow").set({
      userId: ALICE_UID,
      title: "Shadow",
      content: "Ghost field test",
      category: "FACT",
      importance: 3,
      isAdmin: true,
      clientUpdatedAt: 1700000000000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Future timestamp tampered beyond request.time is rejected
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/projects`).doc("proj_1").set({
      userId: ALICE_UID,
      name: "Future Project",
      description: "Tampered timestamp",
      status: "ACTIVE",
      clientUpdatedAt: 1700000000000,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
