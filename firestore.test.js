const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_yakuza";
const BOB_UID = "bob_yakuza";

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

test("Unauthenticated users cannot read or write bookmarks, history, shortcuts, or settings", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(db.collection(`users/${ALICE_UID}/bookmarks`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/history`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/shortcuts`).get());
  await assertFails(db.doc(`users/${ALICE_UID}/settings/preferences`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}/bookmarks/bm_1`).set({
      userId: ALICE_UID,
      title: "Hack",
      url: "https://example.com",
      folder: "General",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create, list, partially update, and delete bookmarks; invalid fields rejected", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);
  const now = new Date(Date.now() - 1000);
  const bmRef = db.doc(`users/${ALICE_UID}/bookmarks/bm_1`);

  await assertSucceeds(
    bmRef.set({
      userId: ALICE_UID,
      title: "MDN Web Docs",
      url: "https://developer.mozilla.org",
      folder: "Dev",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(db.collection(`users/${ALICE_UID}/bookmarks`).get());
  await assertSucceeds(bmRef.update({ title: "MDN Docs", updatedAt: now }));

  // Reject immutable createdAt modification
  await assertFails(bmRef.update({ createdAt: now, updatedAt: now }));
  // Reject javascript: URL scheme
  await assertFails(
    db.doc(`users/${ALICE_UID}/bookmarks/bm_bad`).set({
      userId: ALICE_UID,
      title: "XSS",
      url: "javascript:alert(1)",
      folder: "General",
      createdAt: past,
      updatedAt: past,
    })
  );
  // Reject extra @DocumentId 'id' field
  await assertFails(
    db.doc(`users/${ALICE_UID}/bookmarks/bm_id`).set({
      id: "bm_id",
      userId: ALICE_UID,
      title: "Bad ID",
      url: "https://example.com",
      folder: "General",
      createdAt: past,
      updatedAt: past,
    })
  );
  // Reject future timestamp
  await assertFails(
    db.doc(`users/${ALICE_UID}/bookmarks/bm_future`).set({
      userId: ALICE_UID,
      title: "Future",
      url: "https://example.com",
      folder: "General",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );
  await assertSucceeds(bmRef.delete());
});

test("Cross-user access to bookmarks, history, shortcuts, and settings is denied", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    bobDb.doc(`users/${BOB_UID}/bookmarks/bm_bob`).set({
      userId: BOB_UID,
      title: "Bob Private",
      url: "https://example.org",
      folder: "General",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(aliceDb.collection(`users/${BOB_UID}/bookmarks`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/bookmarks/bm_bob`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/bookmarks/bm_bob`).update({ title: "Hijack", updatedAt: past }));
  await assertFails(aliceDb.doc(`users/${BOB_UID}/bookmarks/bm_bob`).delete());
});

test("History, shortcuts, and preferences enforce schema parity and bounds", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/history/hist_1`).set({
      userId: ALICE_UID,
      title: "DuckDuckGo",
      url: "https://duckduckgo.com",
      visitedAt: past,
    })
  );
  await assertSucceeds(db.collection(`users/${ALICE_UID}/history`).get());

  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/shortcuts/sc_1`).set({
      userId: ALICE_UID,
      title: "GitHub",
      url: "https://github.com",
      sortOrder: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    db.doc(`users/${ALICE_UID}/shortcuts/sc_bad`).set({
      userId: ALICE_UID,
      title: "Bad Order",
      url: "https://github.com",
      sortOrder: 9999,
      createdAt: past,
      updatedAt: past,
    })
  );

  const prefsRef = db.doc(`users/${ALICE_UID}/settings/preferences`);
  await assertSucceeds(
    prefsRef.set({
      userId: ALICE_UID,
      searchEngine: "BRAVE",
      homepage: "yakuza://home",
      language: "AR",
      themeMode: "OLED",
      fontScalePercent: 105,
      blockThirdPartyCookies: true,
      blockPopups: true,
      blockAdsAndTrackers: true,
      httpsFirst: true,
      excludePrivateFromHistory: true,
      notificationsEnabled: true,
      updatedAt: past,
    })
  );
  await assertFails(prefsRef.update({ searchEngine: "UNKNOWN_ENGINE", updatedAt: past }));
});
