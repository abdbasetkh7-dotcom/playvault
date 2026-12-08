const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_001";
const ADMIN_EMAIL = "abd.basetkh7@gmail.com";
const USER_UID = "regular_user_002";
const USER_EMAIL = "player@example.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validGamePayload(createdByUid = ADMIN_UID, now = new Date(Date.now() - 2000)) {
  return {
    title: "Nova Drift",
    category: "Racing",
    version: "1.2.0",
    size: "64.2 MB",
    description: "High-speed arcade neon racer with tight drift physics.",
    iconUrl: "https://example.com/icons/novadrift.png",
    screenshotUrls: [
      "https://example.com/screens/novadrift_1.png",
      "https://example.com/screens/novadrift_2.png",
    ],
    apkDownloadUrl: "https://example.com/apks/novadrift-1.2.0.apk",
    createdByUid,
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

test("Unauthenticated user: cannot read, list, create, update, or delete games", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("games").doc("game_1").set(validGamePayload());
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("games").get());
  await assertFails(unauthDb.collection("games").doc("game_1").get());
  await assertFails(unauthDb.collection("games").doc("game_2").set(validGamePayload()));
  await assertFails(
    unauthDb.collection("games").doc("game_1").update({
      title: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(unauthDb.collection("games").doc("game_1").delete());
});

test("Regular authenticated user: can read and list games, but cannot create, update, or delete", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("games").doc("game_1").set(validGamePayload());
  });

  const userDb = testEnv
    .authenticatedContext(USER_UID, { email: USER_EMAIL, email_verified: true })
    .firestore();

  await assertSucceeds(userDb.collection("games").get());
  await assertSucceeds(userDb.collection("games").doc("game_1").get());

  await assertFails(userDb.collection("games").doc("game_2").set(validGamePayload(USER_UID)));
  await assertFails(
    userDb.collection("games").doc("game_1").update({
      title: "Tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(userDb.collection("games").doc("game_1").delete());
});

test("Email spoofing: admin email with email_verified == false is rejected on create, update, delete", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("games").doc("game_1").set(validGamePayload());
  });

  const unverifiedAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: false })
    .firestore();

  await assertFails(
    unverifiedAdminDb.collection("games").doc("game_2").set(validGamePayload())
  );
  await assertFails(
    unverifiedAdminDb.collection("games").doc("game_1").update({
      title: "Unverified Edit",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(unverifiedAdminDb.collection("games").doc("game_1").delete());
});

test("Verified admin: valid Kotlin create, partial update, and delete succeed", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  await assertSucceeds(adminDb.collection("games").doc("game_1").set(validGamePayload()));

  await assertSucceeds(
    adminDb.collection("games").doc("game_1").update({
      title: "Nova Drift Turbo",
      version: "1.3.0",
      screenshotUrls: [],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(adminDb.collection("games").doc("game_1").delete());
});

test("Verified admin: rejects shadow fields, @DocumentId 'id', immutable field tampering, invalid category/URL, and future timestamp", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // Reject 'id' field in create payload (incompatible with @DocumentId)
  await assertFails(
    adminDb
      .collection("games")
      .doc("game_with_id")
      .set({ ...validGamePayload(), id: "game_with_id" })
  );

  // Reject ghost field
  await assertFails(
    adminDb
      .collection("games")
      .doc("game_ghost")
      .set({ ...validGamePayload(), featuredWeight: 999 })
  );

  // Reject invalid category
  await assertFails(
    adminDb
      .collection("games")
      .doc("game_bad_cat")
      .set({ ...validGamePayload(), category: "UnknownGenre" })
  );

  // Reject non-http URL
  await assertFails(
    adminDb
      .collection("games")
      .doc("game_bad_url")
      .set({ ...validGamePayload(), apkDownloadUrl: "ftp://example.com/game.apk" })
  );

  // Reject future timestamp
  await assertFails(
    adminDb
      .collection("games")
      .doc("game_future")
      .set(validGamePayload(ADMIN_UID, new Date(Date.now() + 60000)))
  );

  // Create valid game then test immutable createdAt / createdByUid on update
  await assertSucceeds(adminDb.collection("games").doc("game_1").set(validGamePayload()));

  await assertFails(
    adminDb.collection("games").doc("game_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    adminDb.collection("games").doc("game_1").update({
      createdByUid: USER_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
