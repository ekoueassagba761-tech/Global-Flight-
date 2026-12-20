const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_pilot_123";
const BOB_UID = "bob_spotter_456";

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

function buildValidProfile(uid, now = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    displayName: "Eronix Teko",
    callsign: "AFR-SPOT1",
    role: "SPOTTER",
    homeAirport: "LFPG",
    preferredHubId: "europe",
    bio: "RTL-SDR 1090MHz ADS-B receiver near Paris CDG.",
    preferredUnitSystem: "AVIATION",
    spotterLogCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function buildValidRegisteredProfile(uid, username, now = new Date(Date.now() - 5000)) {
  return {
    ...buildValidProfile(uid, now),
    username,
    phoneNumber: "+33612345678",
    accountRole: "USER",
    termsAcceptedAt: now,
  };
}

function buildValidSpotterLog(uid, now = new Date(Date.now() - 5000), airportIcao = "LFPG") {
  return {
    userId: uid,
    callsign: "AFR006",
    aircraftType: "B77W",
    airportIcao,
    notes: "Cleared for takeoff runway 27L, FL350 bound for KJFK.",
    createdAt: now,
    updatedAt: now,
  };
}

function buildValidUsernameReservation(username, uid, now = new Date(Date.now() - 5000)) {
  return {
    username,
    userId: uid,
    createdAt: now,
  };
}

async function createAtomicRegisteredUser(db, uid, username, now = new Date(Date.now() - 5000)) {
  const batch = db.batch();
  batch.set(db.collection("usernames").doc(username), buildValidUsernameReservation(username, uid, now));
  batch.set(db.collection("users").doc(uid), buildValidRegisteredProfile(uid, username, now));
  return batch.commit();
}

test("Unauthenticated user: cannot read, list, or write profiles, usernames, logs, app_config, or entitlements", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("usernames").doc("alice_pilot").get());
  await assertFails(
    unauthDb.collection("usernames").doc("alice_pilot").set(buildValidUsernameReservation("alice_pilot", ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(buildValidProfile(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("spotter_logs").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("spotter_logs")
      .doc("log_1")
      .set(buildValidSpotterLog(ALICE_UID))
  );
  await assertFails(unauthDb.collection("app_config").doc("global").get());
  await assertFails(unauthDb.collection("pro_entitlements").doc(ALICE_UID).get());
});

test("Unverified user: blocked from usernames, profiles, spotter_logs, app_config, and entitlements", async () => {
  const unverifiedAliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: false,
    })
    .firestore();

  await assertFails(unverifiedAliceDb.collection("usernames").doc("alice_cdg").get());
  await assertFails(createAtomicRegisteredUser(unverifiedAliceDb, ALICE_UID, "alice_cdg"));
  await assertFails(
    unverifiedAliceDb.collection("users").doc(ALICE_UID).set(buildValidProfile(ALICE_UID))
  );
  await assertFails(unverifiedAliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unverifiedAliceDb.collection("app_config").doc("global").get());
  await assertFails(unverifiedAliceDb.collection("pro_entitlements").doc(ALICE_UID).get());
  await assertFails(
    unverifiedAliceDb.collection("users").doc(ALICE_UID).collection("spotter_logs").get()
  );
  await assertFails(
    unverifiedAliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("spotter_logs")
      .doc("log_unverified")
      .set(buildValidSpotterLog(ALICE_UID))
  );
});

test("Atomic username reservation and duplicate prevention on /usernames/{username}", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  const bobDb = testEnv
    .authenticatedContext(BOB_UID, {
      email: "bob@example.com",
      email_verified: true,
    })
    .firestore();

  // Standalone username reservation without user profile must fail atomic check
  await assertFails(
    aliceDb
      .collection("usernames")
      .doc("sky_commander")
      .set(buildValidUsernameReservation("sky_commander", ALICE_UID))
  );

  // Atomic batch creating both username handle and profile succeeds
  await assertSucceeds(createAtomicRegisteredUser(aliceDb, ALICE_UID, "sky_commander"));

  // Bob cannot claim the same username, read Alice's reservation, list all usernames, or delete Alice's handle
  await assertFails(bobDb.collection("usernames").doc("sky_commander").get());
  await assertFails(bobDb.collection("usernames").get());
  await assertFails(createAtomicRegisteredUser(bobDb, BOB_UID, "sky_commander"));
  await assertFails(bobDb.collection("usernames").doc("sky_commander").delete());

  // Invalid username formats rejected even in a batch
  const invalidBatch = bobDb.batch();
  invalidBatch.set(
    bobDb.collection("usernames").doc("UPPERCASE!"),
    buildValidUsernameReservation("UPPERCASE!", BOB_UID)
  );
  invalidBatch.set(
    bobDb.collection("users").doc(BOB_UID),
    buildValidProfile(BOB_UID)
  );
  await assertFails(invalidBatch.commit());
});

test("Verified owner: atomic UserProfile create, partial update, counter guards, read, and batched delete succeed", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  // Creating profile with username without reservation batch must fail atomic getAfter check
  await assertFails(profileRef.set(buildValidRegisteredProfile(ALICE_UID, "alice_cdg")));

  // Atomic create mirroring AuthRepository.completeAviatorOnboarding()
  await assertSucceeds(createAtomicRegisteredUser(aliceDb, ALICE_UID, "alice_cdg"));
  await assertSucceeds(profileRef.get());

  // Partial update mirroring Kotlin toUpdateMap()
  await assertSucceeds(
    profileRef.update({
      displayName: "Capt. Eronix",
      callsign: "CDG-TOWER",
      role: "COMMERCIAL_PILOT",
      homeAirport: "EGLL",
      preferredHubId: "global",
      bio: "Transatlantic widebody flight ops enthusiast.",
      preferredUnitSystem: "METRIC",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Tampering with spotterLogCount inside profile edit or negative count must fail
  await assertFails(
    profileRef.update({
      displayName: "Tampered",
      spotterLogCount: 99,
      updatedAt: new Date(Date.now() - 900),
    })
  );
  await assertFails(
    profileRef.update({
      spotterLogCount: -1,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // List on top-level /users must ALWAYS fail (no user enumeration)
  await assertFails(aliceDb.collection("users").get());

  // Batched delete matching deleteOwnUserData()
  const deleteBatch = aliceDb.batch();
  deleteBatch.delete(profileRef);
  deleteBatch.delete(aliceDb.collection("usernames").doc("alice_cdg"));
  await assertSucceeds(deleteBatch.commit());
});

test("Verified phone user can create atomic profile and read protected config and own profile", async () => {
  const phoneBobDb = testEnv
    .authenticatedContext(BOB_UID, {
      phone_number: "+33612345678",
    })
    .firestore();
  await assertSucceeds(createAtomicRegisteredUser(phoneBobDb, BOB_UID, "bob_sms"));
  await assertSucceeds(phoneBobDb.collection("users").doc(BOB_UID).get());
  await assertSucceeds(phoneBobDb.collection("app_config").doc("global").get());
});

test("UserProfile schema bounds, immutable fields, privilege escalation, and unexpected keys are rejected", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  // Reject extra @DocumentId `id` field on create
  await assertFails(
    profileRef.set({
      ...buildValidProfile(ALICE_UID),
      id: ALICE_UID,
    })
  );

  // Reject non-zero spotterLogCount on profile create
  await assertFails(
    profileRef.set({
      ...buildValidProfile(ALICE_UID),
      spotterLogCount: 5,
    })
  );

  // Reject privilege escalation via accountRole: 'ADMIN' even if batched
  const adminBatch = aliceDb.batch();
  adminBatch.set(
    aliceDb.collection("usernames").doc("alice_admin"),
    buildValidUsernameReservation("alice_admin", ALICE_UID)
  );
  adminBatch.set(profileRef, {
    ...buildValidRegisteredProfile(ALICE_UID, "alice_admin"),
    accountRole: "ADMIN",
  });
  await assertFails(adminBatch.commit());

  // Reject invalid role
  await assertFails(
    profileRef.set({
      ...buildValidProfile(ALICE_UID),
      role: "ADMIN",
    })
  );

  // Reject invalid preferredHubId
  await assertFails(
    profileRef.set({
      ...buildValidProfile(ALICE_UID),
      preferredHubId: "mars_sector",
    })
  );

  // Reject future timestamp
  await assertFails(
    profileRef.set(buildValidProfile(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Reject callsign shorter than 2 chars
  await assertFails(
    profileRef.set({
      ...buildValidProfile(ALICE_UID),
      callsign: "A",
    })
  );

  // Create valid registered profile atomically first to test update guards
  await assertSucceeds(createAtomicRegisteredUser(aliceDb, ALICE_UID, "alice_ok"));

  // Reject immutable createdAt, username, or accountRole mutation
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    profileRef.update({
      username: "hijacked_handle",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    profileRef.update({
      accountRole: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject userId hijacking on update
  await assertFails(
    profileRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Alice cannot read, update, or delete Bob's profile or logs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.collection("users").doc(BOB_UID).set(buildValidProfile(BOB_UID));
    await adminDb
      .collection("users")
      .doc(BOB_UID)
      .collection("spotter_logs")
      .doc("bob_log_1")
      .set(buildValidSpotterLog(BOB_UID));
  });

  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).delete());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("spotter_logs").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("spotter_logs")
      .doc("bob_log_2")
      .set(buildValidSpotterLog(ALICE_UID))
  );
});

test("Verified owner: SpotterLog subcollection requires parent, supports paginated & filtered queries, batched create/delete, and bounds", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);
  const logsCol = profileRef.collection("spotter_logs");

  // Orphaned log creation when parent /users/{uid} does not exist must fail
  await assertFails(logsCol.doc("log_orphan").set(buildValidSpotterLog(ALICE_UID)));

  // Create default profile first
  await assertSucceeds(profileRef.set(buildValidProfile(ALICE_UID)));

  // Batched addSpotterLog: creates log + increments spotterLogCount
  const addBatch1 = aliceDb.batch();
  addBatch1.set(logsCol.doc("log_afr006"), buildValidSpotterLog(ALICE_UID, new Date(Date.now() - 4000), "LFPG"));
  addBatch1.update(profileRef, {
    spotterLogCount: 1,
    updatedAt: new Date(Date.now() - 4000),
  });
  await assertSucceeds(addBatch1.commit());

  const addBatch2 = aliceDb.batch();
  addBatch2.set(logsCol.doc("log_baw117"), buildValidSpotterLog(ALICE_UID, new Date(Date.now() - 3000), "EGLL"));
  addBatch2.update(profileRef, {
    spotterLogCount: 2,
    updatedAt: new Date(Date.now() - 3000),
  });
  await assertSucceeds(addBatch2.commit());

  // Replicate Kotlin paginated + filtered queries
  const page1 = await assertSucceeds(logsCol.orderBy("createdAt", "desc").limit(1).get());
  await assertSucceeds(
    logsCol.orderBy("createdAt", "desc").startAfter(page1.docs[0]).limit(1).get()
  );
  await assertSucceeds(
    logsCol.where("airportIcao", "==", "LFPG").orderBy("createdAt", "desc").limit(16).get()
  );

  // Update notes on existing log
  await assertSucceeds(
    logsCol.doc("log_afr006").update({
      notes: "Landed safely on runway 26R.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject oversized notes
  await assertFails(
    logsCol.doc("log_oversized").set({
      ...buildValidSpotterLog(ALICE_UID),
      notes: "X".repeat(201),
    })
  );

  // Batched delete matching deleteSpotterLogsBatch()
  const deleteBatch = aliceDb.batch();
  deleteBatch.delete(logsCol.doc("log_afr006"));
  deleteBatch.delete(logsCol.doc("log_baw117"));
  deleteBatch.update(profileRef, {
    spotterLogCount: 0,
    updatedAt: new Date(Date.now() - 200),
  });
  await assertSucceeds(deleteBatch.commit());
});

function buildValidAppConfig(uid, now = new Date(Date.now() - 5000)) {
  return {
    showLiveVideoToUsers: false,
    showRadioSignalsToUsers: false,
    showRestrictedHubsToUsers: false,
    showAnalyticsToUsers: true,
    showWeatherToUsers: true,
    allowUserCustomUrls: false,
    monetizationEnabled: true,
    sponsorBadge: "PARTENAIRE",
    sponsorTitle: "Global Flight Partner",
    sponsorSubtitle: "Explore aviation deals when connected online.",
    sponsorCtaLabel: "Open",
    sponsorUrl: "https://example.com/aviation-partner",
    admobAppId: "ca-app-pub-3940256099942544~3347511713",
    bannerAdUnitId: "ca-app-pub-3940256099942544/6300978111",
    interstitialAdUnitId: "ca-app-pub-3940256099942544/1033173712",
    proPlanEnabled: true,
    proPlanName: "Global Flight Pro",
    proPlanSubtitle: "Unlock live airport video, ATC radio, weather radar & ad-free mode.",
    proMonthlyPriceLabel: "$9.99 / mo",
    proAnnualPriceLabel: "$79.99 / yr",
    proAnnualBadge: "SAVE 33%",
    proMonthlyProductId: "gf_pro_monthly",
    proYearlyProductId: "gf_pro_yearly",
    proCheckoutUrl: "https://example.com/pro-checkout",
    proIncludesLiveVideo: true,
    proIncludesRadioSignals: true,
    proIncludesRestrictedHubs: true,
    proIncludesAnalytics: true,
    proIncludesWeatherOverlay: true,
    proIncludesCustomUrls: true,
    proRemovesAds: true,
    updatedByUid: uid,
    updatedAt: now,
  };
}

test("AppConfig RBAC: only verified owner email can write /app_config/global; regular verified users can get; unauthenticated & unverified fail", async () => {
  const OWNER_UID = "owner_eronix_001";
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, {
      email: "eronixteko761@gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    ownerDb.collection("app_config").doc("global").set(buildValidAppConfig(OWNER_UID))
  );
  await assertFails(
    ownerDb.collection("app_config").doc("other").set(buildValidAppConfig(OWNER_UID))
  );
  await assertFails(ownerDb.collection("app_config").doc("global").delete());

  // Spoofed unverified owner email MUST be rejected
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "eronixteko761@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(spoofedDb.collection("app_config").doc("global").get());
  await assertFails(
    spoofedDb.collection("app_config").doc("global").set(buildValidAppConfig("spoof_uid"))
  );

  // Regular verified user can get global config, cannot list or write
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(aliceDb.collection("app_config").doc("global").get());
  await assertFails(aliceDb.collection("app_config").get());
  await assertFails(
    aliceDb.collection("app_config").doc("global").update({
      monetizationEnabled: false,
      updatedByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unauthenticated client is denied
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("app_config").doc("global").get());
  await assertFails(
    unauthDb.collection("app_config").doc("global").set(buildValidAppConfig("anon"))
  );

  // Reject unsafe non-HTTPS sponsorUrl and proCheckoutUrl even from owner
  await assertFails(
    ownerDb.collection("app_config").doc("global").set({
      ...buildValidAppConfig(OWNER_UID),
      sponsorUrl: "http://insecure.example.com",
    })
  );
  await assertFails(
    ownerDb.collection("app_config").doc("global").set({
      ...buildValidAppConfig(OWNER_UID),
      proCheckoutUrl: "javascript:alert(1)",
    })
  );
});

test("ProEntitlement RBAC: only verified owner can grant/list/paginate/filter/revoke; verified users can only get own entitlement", async () => {
  const OWNER_UID = "owner_eronix_001";
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, {
      email: "eronixteko761@gmail.com",
      email_verified: true,
    })
    .firestore();

  const validEntitlement = {
    userId: ALICE_UID,
    planCycle: "ANNUAL",
    entitlementActive: true,
    grantedByUid: OWNER_UID,
    updatedAt: new Date(Date.now() - 2000),
  };

  await assertSucceeds(
    ownerDb.collection("pro_entitlements").doc(ALICE_UID).set(validEntitlement)
  );
  await assertSucceeds(
    ownerDb.collection("pro_entitlements").doc(BOB_UID).set({
      userId: BOB_UID,
      planCycle: "MONTHLY",
      entitlementActive: false,
      grantedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Replicate Kotlin owner paginated & filtered queries
  await assertSucceeds(
    ownerDb.collection("pro_entitlements").orderBy("updatedAt", "desc").limit(21).get()
  );
  await assertSucceeds(
    ownerDb
      .collection("pro_entitlements")
      .where("entitlementActive", "==", true)
      .orderBy("updatedAt", "desc")
      .limit(21)
      .get()
  );

  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(aliceDb.collection("pro_entitlements").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("pro_entitlements").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("pro_entitlements").get());
  await assertFails(
    aliceDb
      .collection("pro_entitlements")
      .where("entitlementActive", "==", true)
      .orderBy("updatedAt", "desc")
      .limit(21)
      .get()
  );
  await assertFails(
    aliceDb.collection("pro_entitlements").doc(ALICE_UID).set({
      userId: ALICE_UID,
      planCycle: "LIFETIME",
      entitlementActive: true,
      grantedByUid: ALICE_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("pro_entitlements").doc(ALICE_UID).get());

  await assertSucceeds(ownerDb.collection("pro_entitlements").doc(ALICE_UID).delete());
  await assertSucceeds(ownerDb.collection("pro_entitlements").doc(BOB_UID).delete());
});

test("Legacy incomplete profile allows one-time atomic onboarding completion and locks fields afterward", async () => {
  const aliceDb = testEnv
    .authenticatedContext(ALICE_UID, {
      email: "alice@example.com",
      email_verified: true,
    })
    .firestore();
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);
  const now = new Date(Date.now() - 2000);

  // Legacy Google profile without username/termsAcceptedAt
  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Alice",
      callsign: "GF-ALICE",
      role: "SPOTTER",
      homeAirport: "",
      preferredHubId: "global",
      bio: "",
      preferredUnitSystem: "AVIATION",
      spotterLogCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Updating username without batched /usernames reservation must fail atomic check
  await assertFails(
    profileRef.update({
      displayName: "Alice Moreau",
      username: "alice_cdg",
      phoneNumber: "+33612345678",
      accountRole: "USER",
      termsAcceptedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Privilege escalation during batched onboarding must fail
  const badOnboardingBatch = aliceDb.batch();
  badOnboardingBatch.set(
    aliceDb.collection("usernames").doc("alice_cdg"),
    buildValidUsernameReservation("alice_cdg", ALICE_UID)
  );
  badOnboardingBatch.update(profileRef, {
    displayName: "Alice Moreau",
    username: "alice_cdg",
    phoneNumber: "+33612345678",
    accountRole: "ADMIN",
    termsAcceptedAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertFails(badOnboardingBatch.commit());

  // Valid one-time atomic onboarding completion succeeds
  const validOnboardingBatch = aliceDb.batch();
  validOnboardingBatch.set(
    aliceDb.collection("usernames").doc("alice_cdg"),
    buildValidUsernameReservation("alice_cdg", ALICE_UID)
  );
  validOnboardingBatch.update(profileRef, {
    displayName: "Alice Moreau",
    username: "alice_cdg",
    phoneNumber: "+33612345678",
    accountRole: "USER",
    termsAcceptedAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(validOnboardingBatch.commit());

  // Mutating username or phone afterward must fail
  await assertFails(
    profileRef.update({
      username: "alice_new",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    profileRef.update({
      phoneNumber: "+33699999999",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
