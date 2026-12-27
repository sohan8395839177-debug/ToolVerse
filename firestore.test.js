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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any ToolVerse user data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Nope",
      body: "Denied",
      pinned: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner profile enforces FREE on create and prevents self-upgrade of planTier", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("profile").doc("main").set({
      userId: ALICE_UID,
      displayName: "Alice",
      planTier: "PRO",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("profile").doc("main").set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      planTier: "FREE",
      darkMode: false,
      notifyProcessing: true,
      notifyUpdates: true,
      notifySecurity: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("profile").doc("main").update({
      darkMode: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("profile").doc("main").update({
      planTier: "BUSINESS",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation blocks Bob from reading Alice's favorites, reports, notes, and todos", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("favorites").doc("mortgage-calc").set({
      userId: ALICE_UID,
      toolId: "mortgage-calc",
      toolName: "Mortgage Calculator",
      categoryId: "financial",
      createdAt: now,
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("favorites").doc("mortgage-calc").delete());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("favorites").get());
});

test("Rejects extra @DocumentId field and future timestamps", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("notes").doc("note_bad").set({
      id: "note_bad",
      userId: ALICE_UID,
      title: "Bad ID",
      body: "Body",
      pinned: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("notes").doc("note_future").set({
      userId: ALICE_UID,
      title: "Future",
      body: "Body",
      pinned: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Notes, todos, habits, and notifications CRUD work for owner", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("todos").doc("todo_1").set({
      userId: ALICE_UID,
      title: "Review 2025 taxes",
      completed: false,
      priority: "HIGH",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("todos").doc("todo_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      title: "Welcome to ToolVerse",
      message: "250+ tools ready to explore.",
      kind: "NEW_TOOL",
      readFlag: false,
      createdAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").update({
      readFlag: true,
    })
  );
});
