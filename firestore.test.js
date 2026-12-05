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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any DhanPro user collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/notes`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/roadmaps`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/todos`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/notes`).doc("note_1").set({
      title: "Hack",
      content: "Test",
      category: "Umum",
      paperColor: "WHITE",
      pinned: false,
      checklist: [],
      imagePaths: [],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Cross-user isolation: Bob cannot read, create, update, or delete Alice's data", async () => {
  const created = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection(`users/${ALICE_UID}/note_folders`).doc("folder_1").set({
      name: "Rahasia",
      colorHex: "#4F46E5",
      createdAt: created,
      updatedAt: created,
    });
    await db.collection(`users/${ALICE_UID}/notes`).doc("note_1").set({
      folderId: "folder_1",
      title: "Catatan Pribadi",
      content: "Isi catatan panjang",
      category: "Pribadi",
      paperColor: "CREAM",
      pinned: true,
      checklist: ["0|Item 1"],
      imagePaths: [],
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/note_folders`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/notes`).doc("note_1").get());
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/notes`).doc("note_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/notes`).doc("note_1").delete());
});

test("Owner can manage separate module folders, roadmaps, and roadmap nodes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/roadmap_folders`).doc("rf_1").set({
      name: "Web Development",
      colorHex: "#4F46E5",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/roadmaps`).doc("rm_1").set({
      folderId: "rf_1",
      title: "Belajar Kotlin & Compose",
      description: "Roadmap pribadi 2026",
      targetDate: "2026-12-31",
      nodeCount: 1,
      completedNodeCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/roadmaps/rm_1/nodes`).doc("node_1").set({
      title: "Dasar Jetpack Compose",
      status: "IN_PROGRESS",
      posX: 120.5,
      posY: 80.0,
      summary: "State & Recomposition",
      notes: "Catatan hasil belajar...",
      referenceLinks: ["https://developer.android.com"],
      checklist: ["1|Baca docs", "0|Buat UI"],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/roadmaps/rm_1/nodes`).doc("node_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field or @DocumentId 'id' inside data
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/roadmaps`).doc("rm_bad").set({
      id: "rm_bad",
      title: "Invalid",
      description: "",
      nodeCount: 0,
      completedNodeCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Owner can manage mind maps, chat sessions, todos, activity logs, and personal wishes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/mind_maps`).doc("mm_1").set({
      title: "Ide Proyek 2026",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/mind_maps/mm_1/nodes`).doc("mn_1").set({
      label: "Topik Utama",
      colorHex: "#4F46E5",
      posX: 0.0,
      posY: 0.0,
      rootNode: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/chat_sessions`).doc("cs_1").set({
      title: "Rencana Belajar",
      lastMessagePreview: "Halo Gemini",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/chat_sessions/cs_1/messages`).doc("msg_1").set({
      role: "USER",
      content: "Rapikan catatan belajarku",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/todos`).doc("todo_1").set({
      title: "Latihan Compose Canvas",
      dateKey: "2026-12-04",
      timeSlot: "09:00 - 10:30",
      category: "Belajar",
      priority: "HIGH",
      completed: false,
      studyMinutes: 90,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/activity_logs`).doc("log_1").set({
      title: "Sesi Fokus Pagi",
      dateKey: "2026-12-04",
      minutes: 45,
      category: "Belajar",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/wishes`).doc("wish_1").set({
      title: "Rilis Aplikasi Pertama",
      description: "Target pribadi akhir tahun",
      category: "Karier",
      targetDate: "2026-12-31",
      achieved: false,
      reflections: ["Mulai konsisten 1 jam/hari"],
      posX: 0.42,
      posY: 0.35,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/wishes`).doc("wish_bad").set({
      title: "Future timestamp",
      description: "",
      category: "Umum",
      achieved: false,
      reflections: [],
      posX: 0.5,
      posY: 0.5,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid ID format
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/notes`).doc("bad id with spaces!").set({
      title: "Bad ID",
      content: "",
      category: "Umum",
      paperColor: "WHITE",
      pinned: false,
      checklist: [],
      imagePaths: [],
      createdAt: created,
      updatedAt: created,
    })
  );
});
