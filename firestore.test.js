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
const ADMIN_UID = "admin_uid_789";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("providers").get());
  await assertFails(unauthDb.collection("models").get());
  await assertFails(unauthDb.collection("usage_logs").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get());
});

test("Bootstrapped and DB admins can manage global providers, models, and settings; standard users cannot", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "alaminboss2274@gmail.com",
    email_verified: true,
  }).firestore();

  const spoofedAdminDb = testEnv.authenticatedContext(BOB_UID, {
    email: "alaminboss2274@gmail.com",
    email_verified: false,
  }).firestore();

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();

  const now = new Date(Date.now() - 2000);

  // Admin creates provider
  await assertSucceeds(
    adminDb.collection("providers").doc("prov_gemini").set({
      name: "Google Gemini",
      providerType: "GEMINI",
      baseUrl: "https://firebase.ai",
      enabled: true,
      defaultProvider: true,
      updatedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spoofed unverified email cannot create provider
  await assertFails(
    spoofedAdminDb.collection("providers").doc("prov_spoof").set({
      name: "Spoof",
      providerType: "CUSTOM",
      baseUrl: "https://evil.test",
      enabled: true,
      defaultProvider: false,
      updatedBy: BOB_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Standard user cannot create/update provider or model
  await assertFails(
    aliceDb.collection("providers").doc("prov_alice").set({
      name: "Alice Provider",
      providerType: "CUSTOM",
      baseUrl: "https://api.example.com",
      enabled: true,
      defaultProvider: false,
      updatedBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Standard user CAN read global provider catalog when signed in
  await assertSucceeds(aliceDb.collection("providers").get());

  // Admin creates model and app settings
  await assertSucceeds(
    adminDb.collection("models").doc("gemini_4_hydrogen").set({
      providerId: "prov_gemini",
      modelId: "gemini-4-hydrogen",
      displayName: "Gemini 4 Hydrogen",
      category: "CHAT",
      enabled: true,
      supportsVision: true,
      supportsThinking: true,
      updatedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("app_settings").doc("global").set({
      appName: "AI MATRIX",
      tagline: "One Matrix. Many Possibilities.",
      defaultProviderId: "prov_gemini",
      defaultModelId: "gemini-4-hydrogen",
      maintenanceMode: false,
      allowGuestMode: true,
      rateLimitPerMinute: 60,
      updatedBy: ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Shadow update with ghost field rejected even for admin
  await assertFails(
    adminDb.collection("providers").doc("prov_gemini").update({
      ghostField: "hack",
      updatedBy: ADMIN_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User custom API configs & conversations are strictly isolated per userId", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("user_api_configs").doc("cfg_1").set({
      userId: ALICE_UID,
      providerName: "My Groq",
      providerType: "GROQ",
      baseUrl: "https://api.groq.com/openai/v1",
      modelName: "llama-3.3-70b-versatile",
      maskedKey: "gsk_...9a2f",
      enabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or write Alice's custom API config
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("user_api_configs").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("user_api_configs").doc("cfg_1").get());

  // Alice creates conversation + message
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Bangla AI Chat",
      modelId: "gemini-4-hydrogen",
      providerName: "Google Gemini",
      previewText: "হ্যালো",
      messageCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      content: "বাংলায় কোয়ান্টাম কম্পিউটিং বোঝাও",
      modelId: "gemini-4-hydrogen",
      createdAt: now,
    })
  );

  // Bob cannot read Alice's conversation or messages
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").collection("messages").get());

  // Reject @DocumentId 'id' key leakage
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_2").set({
      id: "conv_2",
      userId: ALICE_UID,
      title: "Bad payload",
      modelId: "gemini-4-hydrogen",
      providerName: "Google Gemini",
      previewText: "Test",
      messageCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Usage logs enforce userId query alignment and admin read visibility", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "alaminboss2274@gmail.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("usage_logs").doc("log_1").set({
      userId: ALICE_UID,
      module: "CHAT",
      provider: "Google Gemini",
      model: "gemini-4-hydrogen",
      estimatedTokens: 320,
      status: "SUCCESS",
      latencyMs: 850,
      createdAt: now,
    })
  );

  // Filtered query by Alice succeeds
  await assertSucceeds(aliceDb.collection("usage_logs").where("userId", "==", ALICE_UID).get());

  // Unfiltered query by Alice or Bob fails
  await assertFails(aliceDb.collection("usage_logs").get());
  await assertFails(bobDb.collection("usage_logs").where("userId", "==", ALICE_UID).get());

  // Admin can list all usage logs
  await assertSucceeds(adminDb.collection("usage_logs").get());

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("usage_logs").doc("log_future").set({
      userId: ALICE_UID,
      module: "CHAT",
      provider: "Google Gemini",
      model: "gemini-4-hydrogen",
      estimatedTokens: 100,
      status: "SUCCESS",
      latencyMs: 100,
      createdAt: new Date(Date.now() + 60000),
    })
  );
});
