package io.summerwarrior.loreweaver.data.repository

import io.summerwarrior.loreweaver.base.FirestoreEmulatorTestBase
import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.NodeCategory
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoreRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun createAndObserveNodes_authenticatedOwner_succeeds() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repository = LoreRepository(firestore, auth)

        val createResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createNode(
                worldName = "Aethelgard",
                nodeType = NodeCategory.CHARACTER.name,
                title = "Kaelen Vance",
                subtitle = "Exiled Chronomancer",
                summary = "Guardian of the shattered hourglass.",
                eraTag = "402 AE",
                traits = "Stoic, observant",
                status = "Canon",
                canvasX = 240L,
                canvasY = 300L,
                colorHex = "#F5C451"
            )
        }
        assertTrue(createResult.isSuccess)
        val nodeId = createResult.getOrThrow()
        assertTrue(nodeId.isNotBlank())

        val nodes = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeNodes(aliceUid).first { list -> list.any { it.id == nodeId } }
        }
        assertTrue(nodes.any { it.id == nodeId && it.title == "Kaelen Vance" })
    }

    @Test
    fun createLinkAndConnectDiscordProfile_authenticatedOwner_succeeds() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repository = LoreRepository(firestore, auth)

        val n1 = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createNode(
                worldName = "Aethelgard",
                nodeType = NodeCategory.CHARACTER.name,
                title = "Lyra Solis",
                subtitle = "Empress",
                summary = "Ruler of Sunspire.",
                eraTag = "398 AE",
                traits = "Ambitious",
                status = "Canon",
                canvasX = 100L,
                canvasY = 100L,
                colorHex = "#F5C451"
            ).getOrThrow()
        }
        val n2 = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createNode(
                worldName = "Aethelgard",
                nodeType = NodeCategory.LOCATION.name,
                title = "Citadel of Glass",
                subtitle = "Sky Fortress",
                summary = "Floating sanctuary.",
                eraTag = "110 AE",
                traits = "Time stasis",
                status = "Fractured",
                canvasX = 400L,
                canvasY = 400L,
                colorHex = "#38BDF8"
            ).getOrThrow()
        }

        val linkId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createLink(
                worldName = "Aethelgard",
                sourceNodeId = n1,
                targetNodeId = n2,
                relationLabel = "Besieged during 402 AE",
                relationType = LinkCategory.CONFLICT.name,
                notes = "Shattered the Chronos Loom"
            ).getOrThrow()
        }
        assertTrue(linkId.isNotBlank())

        val discordResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.connectDiscordAccount(
                discordHandle = "kaelen_scribe#4020",
                discordUserId = "90128390128390",
                discordGuildName = "Aethelgard Writers Room",
                discordWebhookUrl = ""
            )
        }
        assertTrue(discordResult.isSuccess)

        val profile = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeUserProfile(aliceUid).first { it != null && it.discordConnected }
        }
        assertNotNull(profile)
        assertEquals("kaelen_scribe#4020", profile?.discordHandle)
    }

    @Test
    fun getNodeById_crossUserAccess_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = LoreRepository(firestore, auth)
        val nodeId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.createNode(
                worldName = "Aethelgard",
                nodeType = NodeCategory.TIMELINE_EVENT.name,
                title = "Secret Plot Twist",
                subtitle = "Hidden",
                summary = "Classified lore.",
                eraTag = "500 AE",
                traits = "Secret",
                status = "Draft",
                canvasX = 120L,
                canvasY = 180L,
                colorHex = "#A855F7"
            ).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = LoreRepository(firestore, auth)
        val crossResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.getNodeById(aliceUid, nodeId)
        }
        assertTrue(crossResult.isFailure)
        val firestoreEx = crossResult.exceptionOrNull()?.unwrapFirestoreException()
        assertNotNull(firestoreEx)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreEx?.code)
    }

    @Test
    fun observeNodes_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        auth.signOut()
        val repository = LoreRepository(firestore, auth)

        var caughtException: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repository.observeNodes(aliceUid).first()
            }
        } catch (e: Exception) {
            caughtException = e
        }
        assertNotNull(caughtException)
        val firestoreEx = caughtException?.unwrapFirestoreException()
        assertNotNull("Expected nested FirebaseFirestoreException, got $caughtException", firestoreEx)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreEx?.code)
    }

    @Test
    fun createUniversalLawNodeAndCosmicLawLink_authenticatedOwner_succeeds() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repository = LoreRepository(firestore, auth)

        val lawNodeId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createNode(
                worldName = "Aethelgard",
                nodeType = NodeCategory.UNIVERSAL_LAW.name,
                title = "Second Law of Aetheric Thermodynamics",
                subtitle = "Universal Physics & Entropy Axiom",
                summary = "Dimensional rifts increase local temporal entropy proportionally to mass flux.",
                eraTag = "Universal Constant",
                traits = "Conservation of Chrono-Mass | C-limit = 3x light | Inverse-square mana decay",
                status = "Universal Axiom",
                canvasX = 300L,
                canvasY = 80L,
                colorHex = "#2DD4BF"
            ).getOrThrow()
        }
        assertTrue(lawNodeId.isNotBlank())

        val targetNodeId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createNode(
                worldName = "Aethelgard",
                nodeType = NodeCategory.LOCATION.name,
                title = "Shattered Meridian",
                subtitle = "Rift Expanse",
                summary = "Zone of unstable gravity.",
                eraTag = "402 AE",
                traits = "Zero-G shards",
                status = "Canon",
                canvasX = 460L,
                canvasY = 260L,
                colorHex = "#38BDF8"
            ).getOrThrow()
        }

        val cosmicLinkId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createLink(
                worldName = "Aethelgard",
                sourceNodeId = lawNodeId,
                targetNodeId = targetNodeId,
                relationLabel = "Governs gravity & entropy of",
                relationType = LinkCategory.COSMIC_LAW.name,
                notes = "Universal thermodynamic law governing rift stability"
            ).getOrThrow()
        }
        assertTrue(cosmicLinkId.isNotBlank())
    }

    @Test
    fun createVividWorldBuildingNodesAndLinks_authenticatedOwner_succeeds() = runBlocking {
        signInTestUser(ALICE_EMAIL)
        val repository = LoreRepository(firestore, auth)

        val vividCategories = listOf(
            NodeCategory.SPECIES,
            NodeCategory.CULTURE,
            NodeCategory.MAGIC_SYSTEM,
            NodeCategory.MYTH_RELIGION,
            NodeCategory.ECOSYSTEM,
            NodeCategory.ECONOMY_RESOURCE
        )

        val createdIds = vividCategories.mapIndexed { idx, cat ->
            withTimeout(DEFAULT_TIMEOUT_MS) {
                repository.createNode(
                    worldName = "Verdant Rift",
                    nodeType = cat.name,
                    title = "Vivid ${cat.label} $idx",
                    subtitle = cat.subtitleHint.take(60),
                    summary = "Sensory-rich lore description for ${cat.label}.",
                    eraTag = "Third Tide",
                    traits = cat.traitsHint.take(100),
                    status = "Canon",
                    canvasX = 120L + idx * 140L,
                    canvasY = 200L,
                    colorHex = cat.defaultHex
                ).getOrThrow()
            }
        }
        assertEquals(vividCategories.size, createdIds.size)

        val ecoLink = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createLink(
                worldName = "Verdant Rift",
                sourceNodeId = createdIds[0],
                targetNodeId = createdIds[4],
                relationLabel = "Inhabits canopy of",
                relationType = LinkCategory.ECOLOGICAL.name,
                notes = "Symbiotic habitat relationship"
            ).getOrThrow()
        }
        val cultLink = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createLink(
                worldName = "Verdant Rift",
                sourceNodeId = createdIds[1],
                targetNodeId = createdIds[3],
                relationLabel = "Reveres myth of",
                relationType = LinkCategory.CULTURAL_TRADITION.name,
                notes = "Annual solstice vigil"
            ).getOrThrow()
        }
        assertTrue(ecoLink.isNotBlank())
        assertTrue(cultLink.isNotBlank())
    }

    @Test
    fun updateLinkLabel_authenticatedOwner_succeeds() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repository = LoreRepository(firestore, auth)

        val mentorId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createNode(
                worldName = "Aethelgard",
                nodeType = NodeCategory.CHARACTER.name,
                title = "Master Orin",
                subtitle = "Elder Archivist",
                summary = "Keeper of ancient scrolls.",
                eraTag = "350 AE",
                traits = "Patient",
                status = "Canon",
                canvasX = 120L,
                canvasY = 180L,
                colorHex = "#34D399"
            ).getOrThrow()
        }
        val pupilId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createNode(
                worldName = "Aethelgard",
                nodeType = NodeCategory.CHARACTER.name,
                title = "Lyra Voss",
                subtitle = "Apprentice",
                summary = "Fast learner.",
                eraTag = "380 AE",
                traits = "Curious",
                status = "Canon",
                canvasX = 420L,
                canvasY = 180L,
                colorHex = "#34D399"
            ).getOrThrow()
        }

        val linkId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createLink(
                worldName = "Aethelgard",
                sourceNodeId = mentorId,
                targetNodeId = pupilId,
                relationLabel = "Connected to",
                relationType = LinkCategory.ALLIANCE.name,
                notes = "Initial draft"
            ).getOrThrow()
        }

        val updateRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.updateLink(
                linkId = linkId,
                sourceNodeId = mentorId,
                targetNodeId = pupilId,
                relationLabel = "is mentor of",
                relationType = LinkCategory.KINSHIP.name,
                notes = "Trained in astrolabe cartography"
            )
        }
        assertTrue(updateRes.isSuccess)

        val links = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeLinks(aliceUid).first { list ->
                list.any { it.id == linkId && it.relationLabel == "is mentor of" }
            }
        }
        val updated = links.first { it.id == linkId }
        assertEquals("is mentor of", updated.relationLabel)
        assertEquals(LinkCategory.KINSHIP.name, updated.relationType)
    }

    @Test
    fun createAndUpdateNodeWithVisualTraitsAndSpeciesClassification_succeeds() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repository = LoreRepository(firestore, auth)

        val speciesNodeId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createNode(
                worldName = "Crossover Atlas",
                nodeType = NodeCategory.SPECIES.name,
                title = "Astral Wyrm",
                subtitle = "Apex Celestial Drake",
                summary = "Auto-expanding post-1025 species entry.",
                eraTag = "Starlight Epoch",
                traits = "Telepathic | Void-resistant",
                status = "Canon",
                canvasX = 200L,
                canvasY = 260L,
                colorHex = "#A3E635",
                visualTraits = "Iridescent obsidian scales | Twin crescent horns",
                speciesCode = "OFFICIAL:1026:Apex"
            ).getOrThrow()
        }

        val createdList = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeNodes(aliceUid).first { list -> list.any { it.id == speciesNodeId } }
        }
        val created = createdList.first { it.id == speciesNodeId }
        assertEquals("Iridescent obsidian scales | Twin crescent horns", created.visualTraits)
        assertEquals("OFFICIAL:1026:Apex", created.speciesCode)
        assertEquals(
            io.summerwarrior.loreweaver.data.model.SpeciesClassification.Official(1026, "Apex"),
            created.parsedSpeciesClassification
        )

        val updateRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.updateNode(
                created.copy(
                    visualTraits = "Iridescent obsidian scales | Radiant solar crest",
                    speciesCode = "FUSION:1026/1500"
                )
            )
        }
        assertTrue(updateRes.isSuccess)

        val updatedList = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeNodes(aliceUid).first { list ->
                list.any { it.id == speciesNodeId && it.speciesCode == "FUSION:1026/1500" }
            }
        }
        val updated = updatedList.first { it.id == speciesNodeId }
        assertEquals("Iridescent obsidian scales | Radiant solar crest", updated.visualTraits)
        assertEquals(
            io.summerwarrior.loreweaver.data.model.SpeciesClassification.Fusion(1026, 1500),
            updated.parsedSpeciesClassification
        )
    }

    @Test
    fun createAndUpdateNodeWithMediaRefsAndLongTextbookSummary_succeeds() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repository = LoreRepository(firestore, auth)

        val initialMedia = io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec.serializeList(
            listOf(
                io.summerwarrior.loreweaver.data.model.LoreMediaRef(
                    slot = "plate_anatomy",
                    filename = "cinder_moth_anatomy.png",
                    caption = "Figure 1.1: Copper Scale Matrix"
                )
            )
        )
        val longTextbookSummary = buildString {
            repeat(60) { idx ->
                append("Section ${idx + 1}: Detailed textbook anatomical analysis of bioluminescent thermoregulation across high-altitude strata.\n")
            }
        }
        assertTrue("Expected textbook summary > 2500 chars", longTextbookSummary.length > 2500)

        val nodeId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createNode(
                worldName = "Verdant Rift",
                nodeType = NodeCategory.SPECIES.name,
                title = "Cinder-Moth Leviathan",
                subtitle = "Stratospheric Megafauna",
                summary = longTextbookSummary,
                eraTag = "All Eras",
                traits = "Copper-scale thermoregulation",
                status = "Canon",
                canvasX = 180L,
                canvasY = 240L,
                colorHex = "#A3E635",
                visualTraits = "Six glowing ember wings",
                speciesCode = "FAKEMON:F-001",
                mediaRefs = initialMedia
            ).getOrThrow()
        }

        val createdList = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeNodes(aliceUid).first { list -> list.any { it.id == nodeId } }
        }
        val created = createdList.first { it.id == nodeId }
        assertTrue(created.summary.length > 2500)
        assertEquals(1, created.parsedMediaRefs.size)
        assertEquals("cinder_moth_anatomy.png", created.parsedMediaRefs[0].filename)

        val updatedMedia = io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec.serializeList(
            created.parsedMediaRefs + io.summerwarrior.loreweaver.data.model.LoreMediaRef(
                slot = "migration_map",
                filename = "monsoon_migration_map.webp",
                caption = "Figure 1.2: Monsoon Corridor"
            )
        )
        val updatedSummary = longTextbookSummary + "\nAppendix: Additional migration telemetry tables."
        val updateRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.updateNode(
                created.copy(
                    summary = updatedSummary,
                    mediaRefs = updatedMedia
                )
            )
        }
        assertTrue(updateRes.isSuccess)

        val updatedList = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeNodes(aliceUid).first { list ->
                list.any { it.id == nodeId && it.parsedMediaRefs.size == 2 }
            }
        }
        val updated = updatedList.first { it.id == nodeId }
        assertEquals(2, updated.parsedMediaRefs.size)
        assertEquals("monsoon_migration_map.webp", updated.parsedMediaRefs[1].filename)
        assertTrue(updated.summary.contains("Appendix: Additional migration telemetry tables."))
    }

    private companion object {
        const val ALICE_EMAIL = "alice_lore@test.com"
        const val BOB_EMAIL = "bob_lore@test.com"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 3000L
    }
}

