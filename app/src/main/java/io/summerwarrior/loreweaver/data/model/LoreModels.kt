package io.summerwarrior.loreweaver.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val discordConnected: Boolean = false,
    val discordHandle: String = "",
    val discordUserId: String = "",
    val discordGuildName: String = "",
    val discordWebhookUrl: String = "",
    val preferredModel: String = "gemini-3.8-flash",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * World-building entity categories supported on the interactive node graph.
 */
enum class NodeCategory(
    val label: String,
    val defaultHex: String,
    val colorName: String,
    val subtitleHint: String,
    val traitsHint: String
) {
    CHARACTER(
        label = "Character",
        defaultHex = "#34D399",
        colorName = "Emerald Green",
        subtitleHint = "e.g., Exiled Chronomancer, Imperial Envoy",
        traitsHint = "e.g., Stoic speech | Astral left eye | Never uses blood-magic"
    ),
    LOCATION(
        label = "Location",
        defaultHex = "#38BDF8",
        colorName = "Meridian Blue",
        subtitleHint = "e.g., Shattered Sky-Sanctuary, Obsidian Spire",
        traitsHint = "e.g., Zero-gravity shards | Time flows 3x slower | Northern Meridian"
    ),
    TIMELINE_EVENT(
        label = "Plot / Event",
        defaultHex = "#EF4444",
        colorName = "Plot Red",
        subtitleHint = "e.g., Founding Treaty, Eclipse Cataclysm, Betrayal at Dawn",
        traitsHint = "e.g., Act II Turning Point | Year 100 | Historical anchor"
    ),
    FACTION(
        label = "Faction",
        defaultHex = "#F5C451",
        colorName = "Astrolabe Gold",
        subtitleHint = "e.g., Monastic Order of Time-Keepers",
        traitsHint = "e.g., Silver-hooded robes | Strict non-intervention oath"
    ),
    ARTIFACT(
        label = "Artifact",
        defaultHex = "#A855F7",
        colorName = "Arcane Violet",
        subtitleHint = "e.g., Relic of the First Architects",
        traitsHint = "e.g., Seven brass spindles | Cannot reverse death"
    ),
    UNIVERSAL_LAW(
        label = "Universal Science",
        defaultHex = "#2DD4BF",
        colorName = "Cosmic Teal",
        subtitleHint = "e.g., Second Law of Aetheric Thermodynamics, Relativistic Warp Axiom",
        traitsHint = "e.g., Conservation of Chrono-Mass | C-limit = 3x light | Inverse-square mana decay"
    ),
    SPECIES(
        label = "Species & Biology",
        defaultHex = "#A3E635",
        colorName = "Biolume Lime",
        subtitleHint = "e.g., Deep-Trench Silicate Leviathan, Boreal Symbiote",
        traitsHint = "e.g., Copper-based blood | Infrared sonar | Molts shell every eclipse"
    ),
    CULTURE(
        label = "Culture & Society",
        defaultHex = "#FB923C",
        colorName = "Terracotta Amber",
        subtitleHint = "e.g., Tide-Singer Nomads, Glassblower Guilds of Oakhaven",
        traitsHint = "e.g., Knotted-cord treaties | Dusk silence taboo | Bell-metal hospitality"
    ),
    MAGIC_SYSTEM(
        label = "Magic & Tech",
        defaultHex = "#818CF8",
        colorName = "Astral Indigo",
        subtitleHint = "e.g., Resonance Alchemy, Salt-Clockwork Propulsion",
        traitsHint = "e.g., Requires vocal harmonic | Draws ambient heat | Fractures glass over 400W"
    ),
    MYTH_RELIGION(
        label = "Myth & Religion",
        defaultHex = "#E879F9",
        colorName = "Mythic Orchid",
        subtitleHint = "e.g., Canticle of the Sunken Bell, Pantheon of Twin Ash",
        traitsHint = "e.g., Seven lantern vigils | Taboo on iron blades | Prophecy of the Red Tide"
    ),
    ECOSYSTEM(
        label = "Biome & Ecology",
        defaultHex = "#4ADE80",
        colorName = "Sylvan Sage",
        subtitleHint = "e.g., Bioluminescent Kelp Trench, Petrified Salt-Steppe",
        traitsHint = "e.g., Brine-fog mornings | High barometric pressure | Sulfur-bloom autumn"
    ),
    ECONOMY_RESOURCE(
        label = "Economy & Resource",
        defaultHex = "#FBBF24",
        colorName = "Guild Ochre",
        subtitleHint = "e.g., Star-Amber Monopoly, Tide-Glass Mint & Caravan Routes",
        traitsHint = "e.g., Salt-barter standard | Guild tariff 12% | Spoils within 3 days outside frost"
    );

    companion object {
        fun fromString(raw: String): NodeCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CHARACTER
    }
}

/**
 * Domains of universal-level science, physics, cosmology, and foundational lore laws.
 */
enum class UniversalScienceDomain(
    val title: String,
    val shortBadge: String,
    val description: String,
    val sampleAxioms: List<String>,
    val studioPromptTemplate: String
) {
    FUNDAMENTAL_PHYSICS(
        title = "Fundamental Physics & Relativity",
        shortBadge = "Physics & Relativity",
        description = "Gravity constants, spacetime curvature, FTL causality limits, quantum entanglement, and conservation laws.",
        sampleAxioms = listOf(
            "Causality Protection Horizon: FTL fold-jumps cannot exit within a star's Roche limit",
            "Conservation of Chrono-Momentum: Time dilation scales with local aether density",
            "Sub-Quantum Tether Invariance: Entangled ansibles require paired singular crystals"
        ),
        studioPromptTemplate = "Formulate the fundamental physics, relativity, and causality laws governing travel, energy, and matter across the universe."
    ),
    COSMOLOGY_ASTROPHYSICS(
        title = "Cosmology & Astrophysics",
        shortBadge = "Cosmology & Orbits",
        description = "Stellar evolution, binary/trinary orbital mechanics, cosmic origin epochs, nebulae, and galactic architecture.",
        sampleAxioms = listOf(
            "Binary Eclipse Tide: Twin suns trigger a 14-year magnetospheric surge across all inner worlds",
            "Cosmic Ash Drift: Remnant heavy elements from the First Supernova seed all warp-ores",
            "Ringworld Orbital Resonance: Lagrange sanctuaries remain locked at 1.04 AU"
        ),
        studioPromptTemplate = "Design the large-scale cosmology, stellar astrophysics, orbital cycles, and cosmic origin epochs of this universe."
    ),
    ENERGETICS_ARCANE_SCIENCE(
        title = "Energetics & Hard Magic-Science",
        shortBadge = "Thermodynamics & Aether",
        description = "Thermodynamics of arcane/exotic energy, entropy buildup, matter transmutation limits, and power source physics.",
        sampleAxioms = listOf(
            "First Law of Aether-Thermodynamics: Exotic energy cannot be created; every spell or reactor draws thermal heat from surroundings",
            "Entropy Recoil Threshold: Channeling >400 kilojoules of raw rift-energy vitrifies biological tissue",
            "Inverse-Square Leyline Decay: Field potency drops by 1/r² from planetary tectonic nodes"
        ),
        studioPromptTemplate = "Establish a rigorous hard magic-science or exotic energetics system with thermodynamic conservation laws, costs, and entropy limits."
    ),
    PLANETARY_MACRO_BIOSCIENCE(
        title = "Planetary & Macro-Xenobiology",
        shortBadge = "Planetary & Bioscience",
        description = "Atmospheric chemistry, planetary geochemistry, abiogenesis rules, and universal evolutionary pressures across worlds.",
        sampleAxioms = listOf(
            "High-Gravity Skeletal Rule: Worlds above 1.8G evolve hexapodal silicon-reinforced endoskeletons",
            "Chemosynthetic Abyssal Cycle: Sub-glacial biospheres metabolize hydrothermal sulfur and radiolysis",
            "Bioluminescent Resonance: Planetary flora synchronize spore release with magnetospheric auroras"
        ),
        studioPromptTemplate = "Define the universal planetary science, atmospheric chemistry, and macro-xenobiological evolutionary laws shaping life and environments."
    ),
    DIMENSIONAL_METAPHYSICS(
        title = "Dimensional & Ontological Lore",
        shortBadge = "Dimensions & Ontology",
        description = "Multiverse topology, planar membranes, consciousness/soul mechanics, and immutable cosmic constants.",
        sampleAxioms = listOf(
            "Planar Membrane Permeability: Dimensional rifts only open during planetary perihelion alignments",
            "Observer Anchoring Principle: Unobserved pocket dimensions decay into quantum foam within 72 hours",
            "Ontological Conservation of Identity: Consciousness cannot occupy two timelines simultaneously without paradox fracturing"
        ),
        studioPromptTemplate = "Construct the dimensional topology, planar boundaries, and ontological/metaphysical constants that govern reality and lore."
    );
}

/**
 * Primary Firestore Data Model for a Character, Location, Timeline Event, Faction, Artifact, or Universal Law node.
 * Strictly excludes "id" from raw Firestore write maps because @DocumentId manages the document key.
 */
@IgnoreExtraProperties
data class LoreNode(
    @DocumentId val id: String = "",
    val userId: String = "",
    val worldName: String = "Untitled Story",
    val nodeType: String = NodeCategory.CHARACTER.name,
    val title: String = "",
    val subtitle: String = "",
    val summary: String = "",
    val eraTag: String = "",
    val traits: String = "",
    val visualTraits: String = "",
    val speciesCode: String = "",
    val mediaRefs: String = "",
    val status: String = "Canon",
    val canvasX: Long = 260L,
    val canvasY: Long = 220L,
    val colorHex: String = "#34D399",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val category: NodeCategory
        get() = NodeCategory.fromString(nodeType)

    val parsedTraitsList: List<String>
        get() = traits.split("|", ",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    val parsedVisualTraitsList: List<String>
        get() = visualTraits.split("|", ",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    val parsedSpeciesClassification: SpeciesClassification?
        get() = SpeciesClassification.parse(speciesCode)

    val parsedMediaRefs: List<LoreMediaRef>
        get() = LoreMediaRefCodec.parseList(mediaRefs)

    private fun normalizedSpeciesCodeForStorage(): String {
        val trimmed = speciesCode.trim()
        if (trimmed.isEmpty()) return ""
        return (SpeciesClassification.parse(trimmed)?.serialize() ?: trimmed).take(120)
    }

    private fun normalizedMediaRefsForStorage(): String =
        LoreMediaRefCodec.serializeList(parsedMediaRefs).take(LoreMediaRefCodec.MAX_SERIALIZED_LENGTH)

    fun toFirestoreCreatePayload(ownerUid: String): Map<String, Any> {
        val validCategory = NodeCategory.fromString(nodeType)
        return mapOf(
            "userId" to ownerUid,
            "worldName" to worldName.trim().ifBlank { "Untitled Story" }.take(80),
            "nodeType" to validCategory.name,
            "title" to title.trim().ifBlank { "Unnamed Lore Entry" }.take(100),
            "subtitle" to subtitle.trim().take(140),
            "summary" to summary.trim().take(12000),
            "eraTag" to eraTag.trim().take(60),
            "traits" to traits.trim().take(600),
            "visualTraits" to visualTraits.trim().take(600),
            "speciesCode" to normalizedSpeciesCodeForStorage(),
            "mediaRefs" to normalizedMediaRefsForStorage(),
            "status" to status.trim().ifBlank { "Canon" }.take(60),
            "canvasX" to canvasX.coerceIn(-9000L, 9000L),
            "canvasY" to canvasY.coerceIn(-9000L, 9000L),
            "colorHex" to colorHex.trim().ifBlank { validCategory.defaultHex }.take(16),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toFirestoreUpdatePayload(): Map<String, Any> {
        val validCategory = NodeCategory.fromString(nodeType)
        return mapOf(
            "worldName" to worldName.trim().ifBlank { "Untitled Story" }.take(80),
            "nodeType" to validCategory.name,
            "title" to title.trim().ifBlank { "Unnamed Lore Entry" }.take(100),
            "subtitle" to subtitle.trim().take(140),
            "summary" to summary.trim().take(12000),
            "eraTag" to eraTag.trim().take(60),
            "traits" to traits.trim().take(600),
            "visualTraits" to visualTraits.trim().take(600),
            "speciesCode" to normalizedSpeciesCodeForStorage(),
            "mediaRefs" to normalizedMediaRefsForStorage(),
            "status" to status.trim().ifBlank { "Canon" }.take(60),
            "canvasX" to canvasX.coerceIn(-9000L, 9000L),
            "canvasY" to canvasY.coerceIn(-9000L, 9000L),
            "colorHex" to colorHex.trim().ifBlank { validCategory.defaultHex }.take(16),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

enum class LinkCategory(val label: String, val badgeHex: String) {
    ALLIANCE("Alliance", "#34D399"),
    CONFLICT("Conflict / Rivalry", "#FB7185"),
    CAUSAL_TIMELINE("Timeline Trigger", "#A855F7"),
    GEOGRAPHIC("Geographic Anchor", "#38BDF8"),
    KINSHIP("Bloodline / Mentor", "#F5C451"),
    LORE_BINDING("Arcane / Artifact Oath", "#EC4899"),
    COSMIC_LAW("Universal Law / Governs", "#2DD4BF"),
    ECOLOGICAL("Ecosystem / Habitat", "#4ADE80"),
    CULTURAL_TRADITION("Cultural Practice / Myth", "#FB923C"),
    ECONOMIC_TRADE("Trade / Resource Flow", "#FBBF24"),
    MAGIC_TECH_SOURCE("Powered / Governed by System", "#818CF8");

    companion object {
        fun fromString(raw: String): LinkCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ALLIANCE
    }
}

/**
 * Firestore Data Model for a directed relationship edge connecting two LoreNodes.
 */
@IgnoreExtraProperties
data class LoreLink(
    @DocumentId val id: String = "",
    val userId: String = "",
    val worldName: String = "Untitled Story",
    val sourceNodeId: String = "",
    val targetNodeId: String = "",
    val relationLabel: String = "",
    val relationType: String = LinkCategory.ALLIANCE.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreCreatePayload(ownerUid: String): Map<String, Any> {
        val validRelation = LinkCategory.fromString(relationType).name
        return mapOf(
            "userId" to ownerUid,
            "worldName" to worldName.trim().ifBlank { "Untitled Story" }.take(80),
            "sourceNodeId" to sourceNodeId.trim().take(128),
            "targetNodeId" to targetNodeId.trim().take(128),
            "relationLabel" to relationLabel.trim().ifBlank { "Connected to" }.take(80),
            "relationType" to validRelation,
            "notes" to notes.trim().take(600),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@IgnoreExtraProperties
data class ConsistencyAudit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val worldName: String = "Untitled Story",
    val auditTitle: String = "",
    val modelUsed: String = "gemini-3.8-flash",
    val consistencyScore: Long = 95L,
    val verdict: String = "Canon Consistent",
    val analysisReport: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class AiModelOption(
    val modelId: String,
    val displayTitle: String,
    val badgeLabel: String,
    val roleDescription: String
) {
    GEMINI_FLASH(
        modelId = "gemini-3.8-flash",
        displayTitle = "Gemini 3.8 Flash",
        badgeLabel = "Balanced Architect",
        roleDescription = "Frontier-class lore synthesis, character dialogue voice checks, and world-building generation."
    ),
    GEMINI_FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        displayTitle = "Gemini 3.5 Flash-Lite",
        badgeLabel = "Rapid Scribe",
        roleDescription = "Ultra-low latency brainstorming for quick traits, timeline anchors, and node connections."
    ),
    GEMINI_ARGON(
        modelId = "gemini-4-argon",
        displayTitle = "Gemini 4 Argon",
        badgeLabel = "Deep Continuity Engine",
        roleDescription = "Deep multi-node reasoning to uncover subtle plot holes, timeline paradoxes, and lore contradictions."
    );

    companion object {
        fun fromId(id: String): AiModelOption =
            entries.firstOrNull { it.modelId == id } ?: GEMINI_FLASH
    }
}
