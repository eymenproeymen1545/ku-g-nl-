const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_journal_1";
const BOB_UID = "bob_journal_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function validUserProfile(uid) {
  const now = pastDate();
  return {
    userId: uid,
    displayName: "Eymen",
    totalPageQuota: 100,
    pagesCreatedCount: 0,
    pointsBalance: 0,
    purchasedPackCount: 0,
    currentStreakDays: 0,
    lastJournalDate: "",
    lastOpenedPageId: "",
    createdAt: now,
    updatedAt: now,
  };
}

function validPage(uid, pageNumber = 1) {
  const now = pastDate();
  return {
    userId: uid,
    pageNumber,
    title: "İlk Bahar Günü",
    content: "Bugün parkta yürüyüş yaptım ve kuş seslerini dinledim.",
    paperType: "LINED",
    tags: ["doğa", "huzur"],
    mediaItems: [],
    createdAtMillis: Date.now() - 5000,
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("pages").get()
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("drawings").get()
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("dailyLogs").get()
  );
});

test("UserProfile create, monotonic quota updates, and cross-user/shadow rejections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid initial profile creation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );

  // Reject creating profile with pre-inflated quota
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserProfile(BOB_UID),
      totalPageQuota: 999,
    })
  );

  // Reject shadow field injection
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validUserProfile(BOB_UID),
      isAdmin: true,
    })
  );

  // Valid economy update: creating a page & earning points
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      pagesCreatedCount: 1,
      pointsBalance: 5,
      currentStreakDays: 1,
      lastJournalDate: "2026-12-21",
      lastOpenedPageId: "page_1",
      updatedAt: pastDate(500),
    })
  );

  // Reject refunding pagesCreatedCount (anti-abuse: deleting pages must not refund quota)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      pagesCreatedCount: 0,
      updatedAt: pastDate(300),
    })
  );

  // Reject cross-user read or update
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      pointsBalance: 9999,
      updatedAt: pastDate(200),
    })
  );
});

test("JournalPage CRUD, location update, AI summary update, and strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const pageRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("pages")
    .doc("page_1");

  // Create valid page (no `id` field, matches @DocumentId Kotlin model)
  await assertSucceeds(pageRef.set(validPage(ALICE_UID, 1)));

  // List own pages succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("pages").get()
  );

  // Action 1: Edit text, paperType, tags
  await assertSucceeds(
    pageRef.update({
      title: "Güncellenmiş Başlık",
      content: "Yeni günlük notu.",
      paperType: "VINTAGE",
      tags: ["anı", "kahve"],
      updatedAt: pastDate(1000),
    })
  );

  // Action 2: Attach Google Maps location
  await assertSucceeds(
    pageRef.update({
      locationLat: 41.0082,
      locationLng: 28.9784,
      locationName: "Sultanahmet",
      locationAddress: "İstanbul, Türkiye",
      locationSavedAtMillis: Date.now() - 1000,
      updatedAt: pastDate(800),
    })
  );

  // Action 3: Save AI page summary
  await assertSucceeds(
    pageRef.update({
      lastAiSummary: "Bugün parkta huzurlu bir yürüyüş yapıldı.",
      updatedAt: pastDate(500),
    })
  );

  // Reject invalid paperType
  await assertFails(
    pageRef.update({
      paperType: "NEON_INVALID",
      updatedAt: pastDate(400),
    })
  );

  // Reject mutating createdAt or future timestamp
  await assertFails(
    pageRef.update({
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    pageRef.update({
      title: "Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject adding @DocumentId `id` inside payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pages")
      .doc("page_bad")
      .set({
        ...validPage(ALICE_UID, 2),
        id: "page_bad",
      })
  );

  // Reject cross-user access
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pages")
      .doc("page_1")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("pages").get()
  );

  // Owner delete succeeds
  await assertSucceeds(pageRef.delete());
});

test("SavedDrawing and DailyActivityLog anti-abuse rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Drawing create & update
  const drawRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("drawings")
    .doc("draw_1");
  await assertSucceeds(
    drawRef.set({
      userId: ALICE_UID,
      title: "Kuş Eskizi",
      localFilePath: "/data/user/0/files/draw_1.png",
      attachedPageId: "",
      strokeCount: 14,
      createdAtMillis: Date.now() - 4000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    drawRef.update({
      attachedPageId: "page_1",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("drawings")
      .doc("draw_1")
      .delete()
  );

  // DailyLog create, append-only update, and delete denial
  const logRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("dailyLogs")
    .doc("2026-12-21");
  await assertSucceeds(
    logRef.set({
      userId: ALICE_UID,
      dateKey: "2026-12-21",
      completedQuestIds: ["quest_create_page"],
      rewardedGameIds: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    logRef.update({
      completedQuestIds: ["quest_create_page", "quest_memory"],
      rewardedGameIds: ["game_memory"],
      updatedAt: pastDate(400),
    })
  );

  // Reject shrinking completedQuestIds to replay quests
  await assertFails(
    logRef.update({
      completedQuestIds: [],
      updatedAt: pastDate(200),
    })
  );

  // Reject deleting dailyLogs
  await assertFails(logRef.delete());
});
