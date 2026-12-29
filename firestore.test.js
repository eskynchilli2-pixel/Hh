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

function sampleUserAccount(uid) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId: uid,
    displayName: "Alice",
    weeklyCreditsRemaining: 10000,
    weeklyCreditsLimit: 10000,
    weekResetEpochMs: Date.now() + 7 * 24 * 60 * 60 * 1000,
    defaultModelId: "nexus_general",
    defaultLanguage: "Auto",
    darkModeEnabled: true,
    humanToneEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set(sampleUserAccount(ALICE_UID))
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("threads").get()
  );
});

test("User account create, partial update, credit bounds, and cross-user denial", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set(sampleUserAccount(ALICE_UID))
  );

  // Cross-user read & write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Partial update allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      weeklyCreditsRemaining: 9850,
      darkModeEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject over-limit credits
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      weeklyCreditsRemaining: 99999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      displayName: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Threads and messages CRUD, immutability, and no @DocumentId field", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const threadRef = alice
    .collection("users")
    .doc(ALICE_UID)
    .collection("threads")
    .doc("thread_1");

  await assertSucceeds(
    threadRef.set({
      userId: ALICE_UID,
      title: "Quantum Physics",
      botId: "nexus_default",
      botName: "Nexus",
      modelId: "nexus_general",
      lastPreview: "Explain superposition",
      messageCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject stray `id` field
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("threads")
      .doc("thread_bad")
      .set({
        id: "thread_bad",
        userId: ALICE_UID,
        title: "Bad",
        botId: "nexus_default",
        botName: "Nexus",
        modelId: "nexus_general",
        lastPreview: "",
        messageCount: 0,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Create message
  const msgRef = threadRef.collection("messages").doc("msg_1");
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      role: "user",
      text: "Hello Nexus!",
      modelLabel: "Nexus General",
      creditsCost: 15,
      createdAt: ts,
    })
  );

  // Messages are immutable (update denied)
  await assertFails(msgRef.update({ text: "Tampered" }));

  // Bob cannot list Alice's threads
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("threads").get()
  );

  // Alice can list own threads
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("threads").get()
  );
});

test("Custom bots and studio creations schema validation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const botRef = alice
    .collection("users")
    .doc(ALICE_UID)
    .collection("bots")
    .doc("bot_1");

  await assertSucceeds(
    botRef.set({
      userId: ALICE_UID,
      name: "Chef Luna",
      tagline: "Culinary strategist",
      systemPrompt: "You are a warm executive chef.",
      defaultModelId: "nexus_general",
      tone: "warm",
      accentKey: "amber",
      iconKey: "restaurant",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid tone rejected
  await assertFails(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("bots")
      .doc("bot_bad")
      .set({
        userId: ALICE_UID,
        name: "Bad",
        tagline: "",
        systemPrompt: "Invalid tone",
        defaultModelId: "nexus_general",
        tone: "angry",
        accentKey: "cyan",
        iconKey: "spark",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Studio creation valid payload
  await assertSucceeds(
    alice
      .collection("users")
      .doc(ALICE_UID)
      .collection("creations")
      .doc("creation_1")
      .set({
        userId: ALICE_UID,
        kind: "image",
        prompt: "Neon futuristic skyline",
        resultSummary: "Generated 1K 16:9 image",
        aspectRatio: "16:9",
        resolution: "1K",
        creditsCost: 120,
        createdAt: ts,
      })
  );
});
