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

test("Unauthenticated users cannot read or write any user profile or subcollection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("memories").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("reminders").get());

  const now = new Date(Date.now() - 1000);
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Intruder",
      preferredProvider: "COREX_KEYLESS",
      preferredModel: "gemini-4-hydrogen",
      totalTokens: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").doc("session_1").set({
      userId: ALICE_UID,
      localSessionId: 1,
      title: "Hijack",
      modeKey: "unified",
      messageCount: 1,
      lastPreview: "Hi",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner UserProfile create (with and without optional email), partial update, and validation guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Create without email (matching Kotlin filterValues { it != null })
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      preferredProvider: "COREX_KEYLESS",
      preferredModel: "gemini-4-hydrogen",
      totalTokens: 42,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update adding email and bumping tokens
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      email: "alice@example.com",
      preferredProvider: "OPENROUTER",
      preferredModel: "openai/gpt-4o-mini",
      totalTokens: 120,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Reject immutable createdAt / userId modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp or extra key or writing another user's profile
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Spoof",
      preferredProvider: "COREX_KEYLESS",
      preferredModel: "gemini-4-hydrogen",
      totalTokens: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, update, or delete Alice PII profile or subcollections", async () => {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice.private@example.com",
      preferredProvider: "COREX_KEYLESS",
      preferredModel: "gemini-4-hydrogen",
      totalTokens: 10,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(ALICE_UID).collection("sessions").doc("session_1").set({
      userId: ALICE_UID,
      localSessionId: 1,
      title: "Private Chat",
      modeKey: "unified",
      messageCount: 2,
      lastPreview: "Secret",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      category: "Personal",
      content: "Lives in Tashkent",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set({
      userId: ALICE_UID,
      title: "Doctor",
      notes: "10:00",
      triggerAtMillis: Date.now() + 3600000,
      completed: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").update({ completed: true }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").doc("session_1").delete());
});

test("CloudSession: Kotlin-mirrored create, update, list orderBy query, and strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const sessionsCol = aliceDb.collection("users").doc(ALICE_UID).collection("sessions");

  // Valid create (no @DocumentId `id` field)
  await assertSucceeds(
    sessionsCol.doc("session_101").set({
      userId: ALICE_UID,
      localSessionId: 101,
      title: "Kotlin Debug",
      modeKey: "unified",
      messageCount: 4,
      lastPreview: "Build succeeded",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    sessionsCol.doc("session_101").update({
      title: "Kotlin Release",
      modeKey: "unified",
      messageCount: 6,
      lastPreview: "Deployed rules",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Exact repository query: orderBy("updatedAt", "desc")
  await assertSucceeds(sessionsCol.orderBy("updatedAt", "desc").get());

  // Reject immutable localSessionId change
  await assertFails(
    sessionsCol.doc("session_101").update({
      localSessionId: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' leakage on create
  await assertFails(
    sessionsCol.doc("session_102").set({
      id: "session_102",
      userId: ALICE_UID,
      localSessionId: 102,
      title: "Bad payload",
      modeKey: "unified",
      messageCount: 1,
      lastPreview: "Test",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid doc ID and oversized title
  await assertFails(
    sessionsCol.doc("bad id!").set({
      userId: ALICE_UID,
      localSessionId: 103,
      title: "Test",
      modeKey: "unified",
      messageCount: 1,
      lastPreview: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    sessionsCol.doc("session_104").set({
      userId: ALICE_UID,
      localSessionId: 104,
      title: "A".repeat(121),
      modeKey: "unified",
      messageCount: 1,
      lastPreview: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(sessionsCol.doc("session_101").delete());
});

test("CloudMemory & CloudReminder: Kotlin-mirrored CRUD, queries, and validation guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const memoriesCol = aliceDb.collection("users").doc(ALICE_UID).collection("memories");
  const remindersCol = aliceDb.collection("users").doc(ALICE_UID).collection("reminders");

  // Memory CRUD & query
  await assertSucceeds(
    memoriesCol.doc("mem_1").set({
      userId: ALICE_UID,
      category: "Dasturlash",
      content: "Men Kotlin va Jetpack Compose ishlataman",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    memoriesCol.doc("mem_1").update({
      category: "Dasturlash",
      content: "Men Kotlin, Compose va Firebase ishlataman",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(memoriesCol.orderBy("createdAt", "desc").get());
  await assertFails(
    memoriesCol.doc("mem_2").set({
      userId: ALICE_UID,
      category: "",
      content: "Empty category should fail",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reminder CRUD & query (`completed`, not `isCompleted`)
  await assertSucceeds(
    remindersCol.doc("rem_1").set({
      userId: ALICE_UID,
      title: "Hisobot topshirish",
      notes: "18:00 gacha",
      triggerAtMillis: Date.now() + 600000,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    remindersCol.doc("rem_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(remindersCol.orderBy("triggerAtMillis", "asc").get());

  // Reject wrong field name `isCompleted` or negative triggerAtMillis
  await assertFails(
    remindersCol.doc("rem_2").set({
      userId: ALICE_UID,
      title: "Bad key",
      notes: "",
      triggerAtMillis: 1000,
      isCompleted: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    remindersCol.doc("rem_3").set({
      userId: ALICE_UID,
      title: "Negative time",
      notes: "",
      triggerAtMillis: -5,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(memoriesCol.doc("mem_1").delete());
  await assertSucceeds(remindersCol.doc("rem_1").delete());
});
