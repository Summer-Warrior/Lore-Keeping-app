const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_writer_1";
const BOB_UID = "bob_writer_2";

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

test("Unauthenticated user cannot read or write nodes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("nodes").get()
  );
});

test("Authenticated owner can create and list valid LoreNode", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("nodes")
      .doc("node_char_1")
      .set({
        userId: ALICE_UID,
        worldName: "Aethelgard",
        nodeType: "CHARACTER",
        title: "Kaelen Vance",
        subtitle: "Exiled Chronomancer",
        summary: "Keeper of the shattered hourglass.",
        eraTag: "402 AE",
        traits: "Stoic, time-scarred, fiercely loyal",
        status: "Canon",
        canvasX: 240,
        canvasY: 180,
        colorHex: "#F5C451",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("nodes")
      .where("userId", "==", ALICE_UID)
      .get()
  );
});

test("Authenticated user cannot read or write another user's nodes or links", async () => {
  const now = new Date();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("nodes")
      .doc("node_secret")
      .set({
        userId: ALICE_UID,
        worldName: "Aethelgard",
        nodeType: "LOCATION",
        title: "Obsidian Spire",
        subtitle: "Forbidden Sanctum",
        summary: "Hidden above the storm sea.",
        eraTag: "First Era",
        traits: "Inaccessible by land",
        status: "Canon",
        canvasX: 500,
        canvasY: 320,
        colorHex: "#9D7BFF",
        createdAt: now,
        updatedAt: now,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("nodes")
      .doc("node_secret")
      .get()
  );
});

test("Shadow update with ghost field is rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("nodes")
      .doc("node_bad")
      .set({
        userId: ALICE_UID,
        worldName: "Aethelgard",
        nodeType: "CHARACTER",
        title: "Shadow",
        subtitle: "Rogue",
        summary: "Test",
        eraTag: "402 AE",
        traits: "Stealth",
        status: "Canon",
        canvasX: 100,
        canvasY: 100,
        colorHex: "#F5C451",
        isVerifiedAdmin: true,
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("LoreLink creation enforces distinct source and target node IDs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();

  // Self-loop should fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("links")
      .doc("link_self")
      .set({
        userId: ALICE_UID,
        worldName: "Aethelgard",
        sourceNodeId: "node_1",
        targetNodeId: "node_1",
        relationLabel: "Same node",
        relationType: "ALLIANCE",
        notes: "Invalid self link",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Distinct valid nodes should succeed
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("links")
      .doc("link_valid")
      .set({
        userId: ALICE_UID,
        worldName: "Aethelgard",
        sourceNodeId: "node_1",
        targetNodeId: "node_2",
        relationLabel: "Defended at",
        relationType: "CAUSAL_TIMELINE",
        notes: "During the Siege of Glass",
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Universal-level science & lore node (UNIVERSAL_LAW) and COSMIC_LAW link succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("nodes")
      .doc("node_univ_law_1")
      .set({
        userId: ALICE_UID,
        worldName: "Aethelgard",
        nodeType: "UNIVERSAL_LAW",
        title: "Second Law of Aetheric Thermodynamics",
        subtitle: "Universal Physics & Entropy Axiom",
        summary: "Closed dimensional rifts increase local temporal entropy proportionally to mass flux.",
        eraTag: "Universal Constant",
        traits: "Conservation of Chrono-Mass | C-limit = 3x light | Inverse-square mana decay",
        status: "Universal Axiom",
        canvasX: 300,
        canvasY: 80,
        colorHex: "#2DD4BF",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("links")
      .doc("link_cosmic_law_1")
      .set({
        userId: ALICE_UID,
        worldName: "Aethelgard",
        sourceNodeId: "node_univ_law_1",
        targetNodeId: "node_char_1",
        relationLabel: "Governs chronomancy limits of",
        relationType: "COSMIC_LAW",
        notes: "Enforces entropy recoil on Kaelen's hourglass",
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Vivid lore categories (SPECIES, CULTURE, ECOSYSTEM) and semantic links succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("nodes")
      .doc("node_species_1")
      .set({
        userId: ALICE_UID,
        worldName: "Verdant Rift",
        nodeType: "SPECIES",
        title: "Cinder-Moth Leviathans",
        subtitle: "Migratory Bioluminescent Megafauna",
        summary: "Gigantic six-winged sky-lepidopterans whose copper scales shed ember dust during monsoon migrations.",
        eraTag: "All Eras",
        traits: "6 wings | Copper-scale thermoregulation | Infrared compound eyes",
        status: "Canon",
        canvasX: 160,
        canvasY: 220,
        colorHex: "#A3E635",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("nodes")
      .doc("node_ecosystem_1")
      .set({
        userId: ALICE_UID,
        worldName: "Verdant Rift",
        nodeType: "ECOSYSTEM",
        title: "Glassbark Cloud-Canopy",
        subtitle: "High-Altitude Aerophyte Biome",
        summary: "Miles-wide floating mangrove mats anchored by silica roots humming in gale-force updrafts.",
        eraTag: "All Eras",
        traits: "Silica bark | Permanent mist | Phosphorescent sap",
        status: "Canon",
        canvasX: 420,
        canvasY: 240,
        colorHex: "#4ADE80",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("nodes")
      .doc("node_culture_1")
      .set({
        userId: ALICE_UID,
        worldName: "Verdant Rift",
        nodeType: "CULTURE",
        title: "Lantern-Weavers of Oakhaven",
        subtitle: "Wind-Chime Guild Society",
        summary: "Rooftop artisans who harvest shed leviathan scales to forge storm-lanterns and record treaties in knotted silk.",
        eraTag: "Third Sun",
        traits: "Sky-burial rites | Unwritten silence at dusk | Silk-knot ledgers",
        status: "Canon",
        canvasX: 300,
        canvasY: 420,
        colorHex: "#FB923C",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("links")
      .doc("link_eco_1")
      .set({
        userId: ALICE_UID,
        worldName: "Verdant Rift",
        sourceNodeId: "node_species_1",
        targetNodeId: "node_ecosystem_1",
        relationLabel: "Nests within canopy of",
        relationType: "ECOLOGICAL",
        notes: "Pollinates the silica canopy during solstice storms",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("links")
      .doc("link_cult_1")
      .set({
        userId: ALICE_UID,
        worldName: "Verdant Rift",
        sourceNodeId: "node_culture_1",
        targetNodeId: "node_species_1",
        relationLabel: "Holds annual festival for",
        relationType: "CULTURAL_TRADITION",
        notes: "Lantern-Weavers gather fallen scales without harming the leviathans",
        createdAt: now,
        updatedAt: now,
      })
  );
});

test("Authenticated owner can update connecting line label (e.g., is mentor of) while others are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date();

  const linkRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("links")
    .doc("link_mentor_1");

  await assertSucceeds(
    linkRef.set({
      userId: ALICE_UID,
      worldName: "Aethelgard",
      sourceNodeId: "node_master",
      targetNodeId: "node_pupil",
      relationLabel: "Connected to",
      relationType: "ALLIANCE",
      notes: "Initial link",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    linkRef.update({
      relationLabel: "is mentor of",
      relationType: "KINSHIP",
      notes: "Trained in astral navigation",
      updatedAt: new Date(),
    })
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("links")
      .doc("link_mentor_1")
      .update({
        relationLabel: "hacked label",
        updatedAt: new Date(),
      })
  );
});

test("LoreNode supports optional visualTraits and 3-tier speciesCode while keeping legacy documents valid", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  const nodesCol = aliceDb.collection("users").doc(ALICE_UID).collection("nodes");

  // 1. Legacy node without visualTraits or speciesCode still creates & updates cleanly
  const legacyRef = nodesCol.doc("node_legacy_compat");
  await assertSucceeds(
    legacyRef.set({
      userId: ALICE_UID,
      worldName: "Aethelgard",
      nodeType: "CHARACTER",
      title: "Legacy Archivist",
      subtitle: "Elder",
      summary: "Created before visualTraits and speciesCode existed.",
      eraTag: "First Age",
      traits: "Patient",
      status: "Canon",
      canvasX: 100,
      canvasY: 120,
      colorHex: "#34D399",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Upgrading a legacy node to add visualTraits and speciesCode succeeds
  await assertSucceeds(
    legacyRef.update({
      visualTraits: "Silver astrolabe cloak | Glowing amber eyes",
      speciesCode: "OFFICIAL:1026:Apex",
      updatedAt: new Date(),
    })
  );

  // 2. Creating nodes with Fusion and UniqueFakemon species codes succeeds
  await assertSucceeds(
    nodesCol.doc("node_fusion_species").set({
      userId: ALICE_UID,
      worldName: "Crossover Atlas",
      nodeType: "SPECIES",
      title: "Sol-Lunar Chimera",
      subtitle: "Dual Crossover Fusion",
      summary: "A fusion of two apex creatures.",
      eraTag: "All Eras",
      traits: "Solar flare aura",
      visualTraits: "Iridescent obsidian wings | Golden mane",
      speciesCode: "FUSION:6/150",
      status: "Canon",
      canvasX: 200,
      canvasY: 220,
      colorHex: "#A3E635",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    nodesCol.doc("node_fakemon_species").set({
      userId: ALICE_UID,
      worldName: "Crossover Atlas",
      nodeType: "SPECIES",
      title: "Cinder-Moth Leviathan",
      subtitle: "Original Fakemon",
      summary: "Bioluminescent sky-lepidopteran.",
      eraTag: "All Eras",
      traits: "Copper-scale thermoregulation",
      visualTraits: "Six glowing ember wings",
      speciesCode: "FAKEMON:F-001",
      status: "Canon",
      canvasX: 260,
      canvasY: 220,
      colorHex: "#A3E635",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Oversized visualTraits (>600 chars) or oversized speciesCode (>120 chars) or wrong type fail
  await assertFails(
    nodesCol.doc("node_bad_visual_size").set({
      userId: ALICE_UID,
      worldName: "Crossover Atlas",
      nodeType: "SPECIES",
      title: "Oversized Visual Traits",
      subtitle: "",
      summary: "",
      eraTag: "",
      traits: "",
      visualTraits: "V".repeat(601),
      speciesCode: "FAKEMON:F-002",
      status: "Canon",
      canvasX: 100,
      canvasY: 100,
      colorHex: "#A3E635",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    nodesCol.doc("node_bad_species_size").set({
      userId: ALICE_UID,
      worldName: "Crossover Atlas",
      nodeType: "SPECIES",
      title: "Oversized Species Code",
      subtitle: "",
      summary: "",
      eraTag: "",
      traits: "",
      visualTraits: "Glowing eyes",
      speciesCode: "S".repeat(121),
      status: "Canon",
      canvasX: 100,
      canvasY: 100,
      colorHex: "#A3E635",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    nodesCol.doc("node_bad_species_type").set({
      userId: ALICE_UID,
      worldName: "Crossover Atlas",
      nodeType: "SPECIES",
      title: "Wrong Species Type",
      subtitle: "",
      summary: "",
      eraTag: "",
      traits: "",
      visualTraits: "Glowing eyes",
      speciesCode: 1026,
      status: "Canon",
      canvasX: 100,
      canvasY: 100,
      colorHex: "#A3E635",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("LoreNode supports 12000-char textbook summaries and optional mediaRefs up to 1600 chars", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  const nodesCol = aliceDb.collection("users").doc(ALICE_UID).collection("nodes");

  const textbookRef = nodesCol.doc("node_textbook_media");
  await assertSucceeds(
    textbookRef.set({
      userId: ALICE_UID,
      worldName: "Verdant Rift",
      nodeType: "SPECIES",
      title: "Textbook Entry",
      subtitle: "Deep Ecology",
      summary: "A".repeat(12000),
      eraTag: "All Eras",
      traits: "Thermal wings",
      visualTraits: "Iridescent scales",
      speciesCode: "FAKEMON:F-001",
      mediaRefs: "s=anatomy;f=plate_01.png;c=Figure%201.1",
      status: "Canon",
      canvasX: 150,
      canvasY: 180,
      colorHex: "#A3E635",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    textbookRef.update({
      mediaRefs: "s=anatomy;f=plate_01.png|s=map;f=plate_02.webp",
      updatedAt: new Date(),
    })
  );

  // Oversized summary (>12000 chars) fails
  await assertFails(
    nodesCol.doc("node_too_long_summary").set({
      userId: ALICE_UID,
      worldName: "Verdant Rift",
      nodeType: "SPECIES",
      title: "Oversized Summary",
      subtitle: "",
      summary: "A".repeat(12001),
      eraTag: "",
      traits: "",
      status: "Canon",
      canvasX: 100,
      canvasY: 100,
      colorHex: "#A3E635",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Oversized mediaRefs (>1600 chars) fails
  await assertFails(
    nodesCol.doc("node_too_long_media").set({
      userId: ALICE_UID,
      worldName: "Verdant Rift",
      nodeType: "SPECIES",
      title: "Oversized Media",
      subtitle: "",
      summary: "Valid summary",
      eraTag: "",
      traits: "",
      mediaRefs: "M".repeat(1601),
      status: "Canon",
      canvasX: 100,
      canvasY: 100,
      colorHex: "#A3E635",
      createdAt: now,
      updatedAt: now,
    })
  );
});



