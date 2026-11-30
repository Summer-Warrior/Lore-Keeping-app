package io.summerwarrior.loreweaver.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.summerwarrior.loreweaver.R
import io.summerwarrior.loreweaver.data.model.ConsistencyAudit
import io.summerwarrior.loreweaver.data.model.LinkCategory
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val REPO_MAINTENANCE_PREFS = "loreweaver_repo_maintenance"
private const val OFFLINE_DRAFT_PREFS = "loreweaver_offline_draft_store"
private const val KEY_OFFLINE_NODES = "offline_nodes_json"
private const val KEY_OFFLINE_LINKS = "offline_links_json"
private const val KEY_OFFLINE_PROFILE = "offline_profile_json"

class LoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val appContext: Context? = null,
    val offlineMode: Boolean = false
) {
    constructor(context: Context, offlineMode: Boolean = false) : this(
        db = FirestoreInitializer.getInstance(context),
        auth = Firebase.auth,
        appContext = context.applicationContext,
        offlineMode = offlineMode
    )

    private val httpClient by lazy { OkHttpClient() }

    private val offlineProfileFlow = MutableStateFlow<UserProfile?>(null)
    private val offlineNodesFlow = MutableStateFlow<List<LoreNode>>(emptyList())
    private val offlineLinksFlow = MutableStateFlow<List<LoreLink>>(emptyList())
    private val offlineAuditsFlow = MutableStateFlow<List<ConsistencyAudit>>(emptyList())

    init {
        if (offlineMode) {
            loadOfflineDraftStore()
        }
    }

    private fun loadOfflineDraftStore() {
        val prefs = appContext?.getSharedPreferences(OFFLINE_DRAFT_PREFS, Context.MODE_PRIVATE) ?: return
        offlineProfileFlow.value = runCatching {
            val raw = prefs.getString(KEY_OFFLINE_PROFILE, null) ?: return@runCatching null
            val obj = JSONObject(raw)
            UserProfile(
                id = obj.optString("id", "offline_local_draft"),
                userId = obj.optString("userId", "offline_local_draft"),
                displayName = obj.optString("displayName", "Offline Draft Writer"),
                email = obj.optString("email", "Local Draft Mode"),
                discordConnected = obj.optBoolean("discordConnected", false),
                discordHandle = obj.optString("discordHandle", ""),
                discordUserId = obj.optString("discordUserId", ""),
                discordGuildName = obj.optString("discordGuildName", ""),
                discordWebhookUrl = obj.optString("discordWebhookUrl", ""),
                preferredModel = obj.optString("preferredModel", "gemini-3.8-flash")
            )
        }.getOrNull() ?: UserProfile(
            id = "offline_local_draft",
            userId = "offline_local_draft",
            displayName = "Offline Draft Writer",
            email = "Local Draft Mode (No Cloud Sync)"
        )

        offlineNodesFlow.value = runCatching {
            val raw = prefs.getString(KEY_OFFLINE_NODES, null) ?: return@runCatching emptyList()
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                LoreNode(
                    id = o.optString("id"),
                    userId = o.optString("userId", "offline_local_draft"),
                    worldName = o.optString("worldName", "Untitled Story"),
                    nodeType = o.optString("nodeType", NodeCategory.CHARACTER.name),
                    title = o.optString("title"),
                    subtitle = o.optString("subtitle"),
                    summary = o.optString("summary"),
                    eraTag = o.optString("eraTag"),
                    traits = o.optString("traits"),
                    visualTraits = o.optString("visualTraits", ""),
                    speciesCode = o.optString("speciesCode", ""),
                    mediaRefs = o.optString("mediaRefs", ""),
                    status = o.optString("status", "Draft"),
                    canvasX = o.optLong("canvasX", 260L),
                    canvasY = o.optLong("canvasY", 220L),
                    colorHex = o.optString("colorHex", "#34D399")
                )
            }
        }.getOrDefault(emptyList())

        offlineLinksFlow.value = runCatching {
            val raw = prefs.getString(KEY_OFFLINE_LINKS, null) ?: return@runCatching emptyList()
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                LoreLink(
                    id = o.optString("id"),
                    userId = o.optString("userId", "offline_local_draft"),
                    worldName = o.optString("worldName", "Untitled Story"),
                    sourceNodeId = o.optString("sourceNodeId"),
                    targetNodeId = o.optString("targetNodeId"),
                    relationLabel = o.optString("relationLabel"),
                    relationType = o.optString("relationType", LinkCategory.ALLIANCE.name),
                    notes = o.optString("notes")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun persistOfflineDraftStore() {
        val prefs = appContext?.getSharedPreferences(OFFLINE_DRAFT_PREFS, Context.MODE_PRIVATE) ?: return
        val nodesArr = JSONArray()
        offlineNodesFlow.value.forEach { n ->
            nodesArr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("userId", n.userId)
                    put("worldName", n.worldName)
                    put("nodeType", n.nodeType)
                    put("title", n.title)
                    put("subtitle", n.subtitle)
                    put("summary", n.summary)
                    put("eraTag", n.eraTag)
                    put("traits", n.traits)
                    put("visualTraits", n.visualTraits)
                    put("speciesCode", n.speciesCode)
                    put("mediaRefs", n.mediaRefs)
                    put("status", n.status)
                    put("canvasX", n.canvasX)
                    put("canvasY", n.canvasY)
                    put("colorHex", n.colorHex)
                }
            )
        }
        val linksArr = JSONArray()
        offlineLinksFlow.value.forEach { l ->
            linksArr.put(
                JSONObject().apply {
                    put("id", l.id)
                    put("userId", l.userId)
                    put("worldName", l.worldName)
                    put("sourceNodeId", l.sourceNodeId)
                    put("targetNodeId", l.targetNodeId)
                    put("relationLabel", l.relationLabel)
                    put("relationType", l.relationType)
                    put("notes", l.notes)
                }
            )
        }
        val profileObj = offlineProfileFlow.value?.let { p ->
            JSONObject().apply {
                put("id", p.id)
                put("userId", p.userId)
                put("displayName", p.displayName)
                put("email", p.email)
                put("discordConnected", p.discordConnected)
                put("discordHandle", p.discordHandle)
                put("discordUserId", p.discordUserId)
                put("discordGuildName", p.discordGuildName)
                put("discordWebhookUrl", p.discordWebhookUrl)
                put("preferredModel", p.preferredModel)
            }.toString()
        }
        prefs.edit()
            .putString(KEY_OFFLINE_NODES, nodesArr.toString())
            .putString(KEY_OFFLINE_LINKS, linksArr.toString())
            .apply { if (profileObj != null) putString(KEY_OFFLINE_PROFILE, profileObj) }
            .apply()
    }

    private fun requireUserId(): String {
        if (offlineMode) return "offline_local_draft"
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- USER PROFILE & DISCORD LINKING ---

    fun observeUserProfile(userId: String = requireUserId()): Flow<UserProfile?> =
        if (offlineMode) offlineProfileFlow.asStateFlow() else flow {
            val path = "users/$userId"
            emitAll(
                db.collection("users").document(userId)
                    .snapshots()
                    .map { snapshot ->
                        if (snapshot.exists()) {
                            snapshot.toObject(
                                UserProfile::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else {
                            null
                        }
                    }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureOrUpdateUserProfile(
        displayName: String,
        email: String,
        discordConnected: Boolean = false,
        discordHandle: String = "",
        discordUserId: String = "",
        discordGuildName: String = "",
        discordWebhookUrl: String = "",
        preferredModel: String = "gemini-3.8-flash"
    ): Result<Unit> = runCatching {
        if (offlineMode) {
            val existing = offlineProfileFlow.value
            offlineProfileFlow.value = (existing ?: UserProfile(id = "offline_local_draft", userId = "offline_local_draft")).copy(
                displayName = displayName.trim().ifBlank { "Offline Draft Writer" }.take(80),
                email = email.trim().ifBlank { "Local Draft Mode (No Cloud Sync)" }.take(150),
                preferredModel = existing?.preferredModel ?: preferredModel
            )
            persistOfflineDraftStore()
            return@runCatching
        }
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        try {
            val existingSnap = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "Chronicle Writer" }.take(80)
            val safeEmail = email.trim().take(150)
            val safeHandle = discordHandle.trim().take(80)
            val safeDiscordId = discordUserId.trim().take(64)
            val safeGuild = discordGuildName.trim().take(100)
            val safeWebhook = discordWebhookUrl.trim().take(500)
            val safeModel = if (preferredModel in listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-argon")) {
                preferredModel
            } else {
                "gemini-3.8-flash"
            }

            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "discordConnected" to discordConnected,
                    "discordHandle" to safeHandle,
                    "discordUserId" to safeDiscordId,
                    "discordGuildName" to safeGuild,
                    "discordWebhookUrl" to safeWebhook,
                    "preferredModel" to safeModel,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "discordConnected" to discordConnected,
                    "discordHandle" to safeHandle,
                    "discordUserId" to safeDiscordId,
                    "discordGuildName" to safeGuild,
                    "discordWebhookUrl" to safeWebhook,
                    "preferredModel" to safeModel,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    suspend fun updatePreferredModel(modelId: String): Result<Unit> = runCatching {
        val safeModel = if (modelId in listOf("gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-4-argon")) {
            modelId
        } else {
            "gemini-3.8-flash"
        }
        if (offlineMode) {
            offlineProfileFlow.value = (offlineProfileFlow.value ?: UserProfile(id = "offline_local_draft", userId = "offline_local_draft"))
                .copy(preferredModel = safeModel)
            persistOfflineDraftStore()
            return@runCatching
        }
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "preferredModel" to safeModel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ensureOrUpdateUserProfile(
                    displayName = auth.currentUser?.displayName ?: "Chronicle Writer",
                    email = auth.currentUser?.email ?: "",
                    preferredModel = safeModel
                ).getOrThrow()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun connectDiscordAccount(
        discordHandle: String,
        discordUserId: String,
        discordGuildName: String,
        discordWebhookUrl: String
    ): Result<Unit> = runCatching {
        val safeHandle = discordHandle.trim().ifBlank { "writer_scribe" }.take(80)
        val safeId = discordUserId.trim().ifBlank { "8492019384710293" }.take(64)
        val safeGuild = discordGuildName.trim().ifBlank { "Writers Lore Sanctum" }.take(100)
        val safeWebhook = discordWebhookUrl.trim().take(500)
        if (offlineMode) {
            offlineProfileFlow.value = (offlineProfileFlow.value ?: UserProfile(id = "offline_local_draft", userId = "offline_local_draft")).copy(
                discordConnected = true,
                discordHandle = safeHandle,
                discordUserId = safeId,
                discordGuildName = safeGuild,
                discordWebhookUrl = safeWebhook
            )
            persistOfflineDraftStore()
            return@runCatching
        }
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "discordConnected" to true,
                        "discordHandle" to safeHandle,
                        "discordUserId" to safeId,
                        "discordGuildName" to safeGuild,
                        "discordWebhookUrl" to safeWebhook,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ensureOrUpdateUserProfile(
                    displayName = auth.currentUser?.displayName ?: "Chronicle Writer",
                    email = auth.currentUser?.email ?: "",
                    discordConnected = true,
                    discordHandle = safeHandle,
                    discordUserId = safeId,
                    discordGuildName = safeGuild,
                    discordWebhookUrl = safeWebhook
                ).getOrThrow()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun disconnectDiscordAccount(): Result<Unit> = runCatching {
        if (offlineMode) {
            offlineProfileFlow.value = offlineProfileFlow.value?.copy(
                discordConnected = false,
                discordHandle = "",
                discordUserId = "",
                discordGuildName = "",
                discordWebhookUrl = ""
            )
            persistOfflineDraftStore()
            return@runCatching
        }
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "discordConnected" to false,
                        "discordHandle" to "",
                        "discordUserId" to "",
                        "discordGuildName" to "",
                        "discordWebhookUrl" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun postLoreSummaryToDiscordWebhook(
        webhookUrl: String,
        title: String,
        contentBody: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(webhookUrl.startsWith("https://discord.com/api/webhooks/") || webhookUrl.startsWith("https://discordapp.com/api/webhooks/")) {
                "Enter a valid Discord Webhook URL starting with https://discord.com/api/webhooks/"
            }
            val jsonPayload = JSONObject().apply {
                put("username", "LoreWeaver Chronicle Bot")
                put("content", "**$title**\n$contentBody".take(1950))
            }
            val requestBody = jsonPayload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(webhookUrl)
                .post(requestBody)
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Discord webhook returned HTTP ${response.code}")
                }
            }
        }
    }

    // --- LORE NODES CRUD ---

    fun observeNodes(userId: String = requireUserId()): Flow<List<LoreNode>> =
        if (offlineMode) offlineNodesFlow.asStateFlow() else flow {
            val path = "users/$userId/nodes"
            emitAll(
                db.collection("users").document(userId).collection("nodes")
                    .whereEqualTo("userId", userId)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            LoreNode::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }

    suspend fun getNodeById(targetUserId: String, nodeId: String): Result<LoreNode?> = runCatching {
        if (offlineMode) {
            return@runCatching offlineNodesFlow.value.firstOrNull { it.id == nodeId }
        }
        val docRef = db.collection("users").document(targetUserId).collection("nodes").document(nodeId)
        try {
            val snap = docRef.get().await()
            snap.toObject(LoreNode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            throw e
        }
    }

    suspend fun createNode(
        worldName: String,
        nodeType: String,
        title: String,
        subtitle: String,
        summary: String,
        eraTag: String,
        traits: String,
        status: String,
        canvasX: Long,
        canvasY: Long,
        colorHex: String,
        visualTraits: String = "",
        speciesCode: String = "",
        mediaRefs: String = ""
    ): Result<String> = runCatching {
        val uid = requireUserId()
        val normalizedSpecies = speciesCode.trim().let { raw ->
            if (raw.isEmpty()) "" else (io.summerwarrior.loreweaver.data.model.SpeciesClassification.parse(raw)?.serialize() ?: raw).take(120)
        }
        val normalizedMedia = io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec.serializeList(
            io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec.parseList(mediaRefs)
        ).take(io.summerwarrior.loreweaver.data.model.LoreMediaRefCodec.MAX_SERIALIZED_LENGTH)
        if (offlineMode) {
            val validCategory = NodeCategory.fromString(nodeType)
            val newId = "local_${UUID.randomUUID().toString().take(12)}"
            val localNode = LoreNode(
                id = newId,
                userId = uid,
                worldName = worldName.trim().ifBlank { "Untitled Story" }.take(80),
                nodeType = validCategory.name,
                title = title.trim().ifBlank { "Unnamed Lore Entry" }.take(100),
                subtitle = subtitle.trim().take(140),
                summary = summary.trim().take(12000),
                eraTag = eraTag.trim().take(60),
                traits = traits.trim().take(600),
                visualTraits = visualTraits.trim().take(600),
                speciesCode = normalizedSpecies,
                mediaRefs = normalizedMedia,
                status = status.trim().ifBlank { "Draft" }.take(60),
                canvasX = canvasX.coerceIn(-9000L, 9000L),
                canvasY = canvasY.coerceIn(-9000L, 9000L),
                colorHex = colorHex.trim().ifBlank { validCategory.defaultHex }.take(16)
            )
            offlineNodesFlow.value = offlineNodesFlow.value + localNode
            persistOfflineDraftStore()
            return@runCatching newId
        }
        val docRef = db.collection("users").document(uid).collection("nodes").document()
        val nodeModel = LoreNode(
            userId = uid,
            worldName = worldName,
            nodeType = nodeType,
            title = title,
            subtitle = subtitle,
            summary = summary,
            eraTag = eraTag,
            traits = traits,
            visualTraits = visualTraits,
            speciesCode = normalizedSpecies,
            mediaRefs = normalizedMedia,
            status = status,
            canvasX = canvasX,
            canvasY = canvasY,
            colorHex = colorHex
        )
        val payload = nodeModel.toFirestoreCreatePayload(uid)
        try {
            docRef.set(payload).await()
            docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun updateNode(node: LoreNode): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(node.id.isNotBlank()) { "Node ID must not be blank for update" }
        if (offlineMode) {
            offlineNodesFlow.value = offlineNodesFlow.value.map { existing ->
                if (existing.id == node.id) node.copy(userId = uid) else existing
            }
            persistOfflineDraftStore()
            return@runCatching
        }
        val docRef = db.collection("users").document(uid).collection("nodes").document(node.id)
        val updates = node.toFirestoreUpdatePayload()
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun updateNodeCoordinates(nodeId: String, newX: Long, newY: Long): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(nodeId.isNotBlank()) { "Node ID must not be blank" }
        if (offlineMode) {
            val safeX = newX.coerceIn(-9000L, 9000L)
            val safeY = newY.coerceIn(-9000L, 9000L)
            offlineNodesFlow.value = offlineNodesFlow.value.map { existing ->
                if (existing.id == nodeId) existing.copy(canvasX = safeX, canvasY = safeY) else existing
            }
            persistOfflineDraftStore()
            return@runCatching
        }
        val docRef = db.collection("users").document(uid).collection("nodes").document(nodeId)
        try {
            docRef.update(
                mapOf(
                    "canvasX" to newX.coerceIn(-9000L, 9000L),
                    "canvasY" to newY.coerceIn(-9000L, 9000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun updateNodeColor(nodeId: String, colorHex: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(nodeId.isNotBlank()) { "Node ID must not be blank" }
        if (offlineMode) {
            val cleanHex = colorHex.trim().take(16)
            offlineNodesFlow.value = offlineNodesFlow.value.map { existing ->
                if (existing.id == nodeId) existing.copy(colorHex = cleanHex) else existing
            }
            persistOfflineDraftStore()
            return@runCatching
        }
        val docRef = db.collection("users").document(uid).collection("nodes").document(nodeId)
        try {
            docRef.update(
                mapOf(
                    "colorHex" to colorHex.trim().take(16),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun deleteNode(nodeId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        if (offlineMode) {
            offlineNodesFlow.value = offlineNodesFlow.value.filterNot { it.id == nodeId }
            persistOfflineDraftStore()
            return@runCatching
        }
        val docRef = db.collection("users").document(uid).collection("nodes").document(nodeId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- LORE LINKS CRUD ---

    fun observeLinks(userId: String = requireUserId()): Flow<List<LoreLink>> =
        if (offlineMode) offlineLinksFlow.asStateFlow() else flow {
            val path = "users/$userId/links"
            emitAll(
                db.collection("users").document(userId).collection("links")
                    .whereEqualTo("userId", userId)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            LoreLink::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }

    suspend fun createLink(
        worldName: String,
        sourceNodeId: String,
        targetNodeId: String,
        relationLabel: String,
        relationType: String,
        notes: String
    ): Result<String> = runCatching {
        val uid = requireUserId()
        require(sourceNodeId.isNotBlank() && targetNodeId.isNotBlank() && sourceNodeId != targetNodeId) {
            "Source and Target nodes must be distinct non-empty IDs"
        }
        if (offlineMode) {
            val newId = "local_link_${UUID.randomUUID().toString().take(12)}"
            val localLink = LoreLink(
                id = newId,
                userId = uid,
                worldName = worldName.trim().ifBlank { "Untitled Story" }.take(80),
                sourceNodeId = sourceNodeId.trim().take(128),
                targetNodeId = targetNodeId.trim().take(128),
                relationLabel = relationLabel.trim().ifBlank { "Connected to" }.take(80),
                relationType = LinkCategory.fromString(relationType).name,
                notes = notes.trim().take(600)
            )
            offlineLinksFlow.value = offlineLinksFlow.value + localLink
            persistOfflineDraftStore()
            return@runCatching newId
        }
        val docRef = db.collection("users").document(uid).collection("links").document()
        val linkModel = LoreLink(
            userId = uid,
            worldName = worldName,
            sourceNodeId = sourceNodeId,
            targetNodeId = targetNodeId,
            relationLabel = relationLabel,
            relationType = relationType,
            notes = notes
        )
        val payload = linkModel.toFirestoreCreatePayload(uid)
        try {
            docRef.set(payload).await()
            docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun updateLink(
        linkId: String,
        sourceNodeId: String,
        targetNodeId: String,
        relationLabel: String,
        relationType: String,
        notes: String
    ): Result<Unit> = runCatching {
        val uid = requireUserId()
        require(linkId.isNotBlank()) { "Link ID must not be blank for update" }
        require(sourceNodeId.isNotBlank() && targetNodeId.isNotBlank() && sourceNodeId != targetNodeId) {
            "Source and Target nodes must be distinct non-empty IDs"
        }
        val validRelation = LinkCategory.fromString(relationType).name
        if (offlineMode) {
            offlineLinksFlow.value = offlineLinksFlow.value.map { existing ->
                if (existing.id == linkId) {
                    existing.copy(
                        sourceNodeId = sourceNodeId.trim().take(128),
                        targetNodeId = targetNodeId.trim().take(128),
                        relationLabel = relationLabel.trim().ifBlank { "Connected to" }.take(80),
                        relationType = validRelation,
                        notes = notes.trim().take(600)
                    )
                } else existing
            }
            persistOfflineDraftStore()
            return@runCatching
        }
        val docRef = db.collection("users").document(uid).collection("links").document(linkId)
        val updates = mapOf(
            "sourceNodeId" to sourceNodeId.trim().take(128),
            "targetNodeId" to targetNodeId.trim().take(128),
            "relationLabel" to relationLabel.trim().ifBlank { "Connected to" }.take(80),
            "relationType" to validRelation,
            "notes" to notes.trim().take(600),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun deleteLink(linkId: String): Result<Unit> = runCatching {
        val uid = requireUserId()
        if (offlineMode) {
            offlineLinksFlow.value = offlineLinksFlow.value.filterNot { it.id == linkId }
            persistOfflineDraftStore()
            return@runCatching
        }
        val docRef = db.collection("users").document(uid).collection("links").document(linkId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- CONSISTENCY AUDITS CRUD ---

    fun observeAudits(userId: String = requireUserId()): Flow<List<ConsistencyAudit>> =
        if (offlineMode) offlineAuditsFlow.asStateFlow() else flow {
            val path = "users/$userId/audits"
            emitAll(
                db.collection("users").document(userId).collection("audits")
                    .whereEqualTo("userId", userId)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            ConsistencyAudit::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                        }
                        throw error
                    }
            )
        }

    suspend fun saveConsistencyAudit(
        worldName: String,
        auditTitle: String,
        modelUsed: String,
        consistencyScore: Long,
        verdict: String,
        analysisReport: String
    ): Result<String> = runCatching {
        val uid = requireUserId()
        if (offlineMode) {
            val newId = "local_audit_${UUID.randomUUID().toString().take(12)}"
            offlineAuditsFlow.value = offlineAuditsFlow.value + ConsistencyAudit(
                id = newId,
                userId = uid,
                worldName = worldName.trim().ifBlank { "Untitled Story" }.take(80),
                auditTitle = auditTitle.trim().ifBlank { "Continuity & Lore Audit" }.take(120),
                modelUsed = modelUsed.trim().ifBlank { "gemini-3.8-flash" }.take(60),
                consistencyScore = consistencyScore.coerceIn(0L, 100L),
                verdict = verdict.trim().ifBlank { "Canon Verified" }.take(80),
                analysisReport = analysisReport.trim().ifBlank { "No report generated." }.take(5000)
            )
            return@runCatching newId
        }
        val docRef = db.collection("users").document(uid).collection("audits").document()
        val payload = mapOf(
            "userId" to uid,
            "worldName" to worldName.trim().ifBlank { "Untitled Story" }.take(80),
            "auditTitle" to auditTitle.trim().ifBlank { "Continuity & Lore Audit" }.take(120),
            "modelUsed" to modelUsed.trim().ifBlank { "gemini-3.8-flash" }.take(60),
            "consistencyScore" to consistencyScore.coerceIn(0L, 100L),
            "verdict" to verdict.trim().ifBlank { "Canon Verified" }.take(80),
            "analysisReport" to analysisReport.trim().ifBlank { "No report generated." }.take(5000),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
            docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    /**
     * Removes any pre-populated starter template nodes ("Kaelen Vance", "Empress Lyra Solis",
     * "Citadel of Glass", "The Sundering of 402 AE", "The Chronos Loom", "The Glass Concordat")
     * and their links so the workspace starts clean without hardcoded templates.
     * Gated by a per-user SharedPreferences flag (`starter_template_purged_v1_<userId>`) to avoid
     * redundant Firestore full-collection scans on subsequent app launches.
     */
    suspend fun purgeStarterTemplateNodesIfNeeded(): Result<Int> = runCatching {
        if (offlineMode) return@runCatching 0
        val uid = requireUserId()
        val purgePrefKey = "starter_template_purged_v1_$uid"
        val prefs = appContext?.getSharedPreferences(REPO_MAINTENANCE_PREFS, Context.MODE_PRIVATE)
        if (prefs?.getBoolean(purgePrefKey, false) == true) {
            return@runCatching 0
        }

        val templateTitles = setOf(
            "Kaelen Vance",
            "Empress Lyra Solis",
            "Citadel of Glass",
            "The Sundering of 402 AE",
            "The Chronos Loom",
            "The Glass Concordat"
        )
        val templateWorldNames = setOf("Aethelgard", "Cyber-Veridia", "Solstice Reach")
        val nodesSnap = db.collection("users").document(uid).collection("nodes")
            .whereEqualTo("userId", uid)
            .get()
            .await()

        val removedNodeIds = mutableSetOf<String>()
        for (doc in nodesSnap.documents) {
            val title = doc.getString("title").orEmpty()
            val world = doc.getString("worldName").orEmpty()
            if (title in templateTitles && world in templateWorldNames) {
                removedNodeIds.add(doc.id)
                doc.reference.delete().await()
            }
        }

        if (removedNodeIds.isNotEmpty()) {
            val linksSnap = db.collection("users").document(uid).collection("links")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            for (linkDoc in linksSnap.documents) {
                val src = linkDoc.getString("sourceNodeId").orEmpty()
                val dst = linkDoc.getString("targetNodeId").orEmpty()
                val world = linkDoc.getString("worldName").orEmpty()
                if (src in removedNodeIds || dst in removedNodeIds || world in templateWorldNames) {
                    linkDoc.reference.delete().await()
                }
            }
        }

        prefs?.edit()?.putBoolean(purgePrefKey, true)?.apply()
        removedNodeIds.size
    }

    /**
     * Deletes all nodes, links, and audits belonging to [worldName] for the current user.
     */
    suspend fun deleteStoryWorld(worldName: String): Result<Int> = runCatching {
        val uid = requireUserId()
        val target = worldName.trim()
        if (offlineMode) {
            val before = offlineNodesFlow.value.size
            offlineNodesFlow.value = offlineNodesFlow.value.filterNot { it.worldName.equals(target, ignoreCase = true) }
            offlineLinksFlow.value = offlineLinksFlow.value.filterNot { it.worldName.equals(target, ignoreCase = true) }
            offlineAuditsFlow.value = offlineAuditsFlow.value.filterNot { it.worldName.equals(target, ignoreCase = true) }
            persistOfflineDraftStore()
            return@runCatching before - offlineNodesFlow.value.size
        }
        var deletedCount = 0

        val nodesSnap = db.collection("users").document(uid).collection("nodes")
            .whereEqualTo("userId", uid)
            .get()
            .await()
        for (doc in nodesSnap.documents) {
            if (doc.getString("worldName").orEmpty().equals(target, ignoreCase = true)) {
                doc.reference.delete().await()
                deletedCount++
            }
        }

        val linksSnap = db.collection("users").document(uid).collection("links")
            .whereEqualTo("userId", uid)
            .get()
            .await()
        for (doc in linksSnap.documents) {
            if (doc.getString("worldName").orEmpty().equals(target, ignoreCase = true)) {
                doc.reference.delete().await()
            }
        }

        val auditsSnap = db.collection("users").document(uid).collection("audits")
            .whereEqualTo("userId", uid)
            .get()
            .await()
        for (doc in auditsSnap.documents) {
            if (doc.getString("worldName").orEmpty().equals(target, ignoreCase = true)) {
                doc.reference.delete().await()
            }
        }

        deletedCount
    }

    // --- AUTOMATIC REAL-WORLD INFORMATION IMPORT (WIKIPEDIA REST API + EXTERNAL URL FETCHING) ---

    private val importHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .callTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private fun looksLikeWebLink(input: String): Boolean {
        val t = input.trim()
        if (t.startsWith("http://", ignoreCase = true) ||
            t.startsWith("https://", ignoreCase = true)
        ) {
            return true
        }
        if (t.contains(" ")) return false
        return Regex("^[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)+(/.*)?$").matches(t)
    }

    private fun normalizeWebUrl(input: String): String {
        val t = input.trim()
        return when {
            t.startsWith("https://", ignoreCase = true) -> t
            t.startsWith("http://", ignoreCase = true) -> t
            else -> "https://$t"
        }
    }

    private fun decodeHtmlEntities(text: String): String {
        return text
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace(Regex("&#(\\d+);")) { match ->
                match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: ""
            }
            .replace(Regex("&#x([0-9a-fA-F]+);")) { match ->
                match.groupValues[1].toIntOrNull(16)?.toChar()?.toString() ?: ""
            }
    }

    private fun extractReadableTextFromHtml(rawHtml: String, fallbackTitle: String): Pair<String, String> {
        val ogTitle = Regex(
            "<meta[^>]+property=[\"']og:title[\"'][^>]+content=[\"'](.*?)[\"'][^>]*>",
            RegexOption.IGNORE_CASE
        ).find(rawHtml)?.groupValues?.getOrNull(1)
        val htmlTitle = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
            .find(rawHtml)?.groupValues?.getOrNull(1)
        val pageTitle = decodeHtmlEntities((ogTitle ?: htmlTitle).orEmpty())
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { fallbackTitle }

        val metaDesc = Regex(
            "<meta[^>]+(?:name=[\"']description[\"']|property=[\"']og:description[\"'])[^>]+content=[\"'](.*?)[\"'][^>]*>",
            RegexOption.IGNORE_CASE
        ).find(rawHtml)?.groupValues?.getOrNull(1).orEmpty()

        val cleanedBodySource = rawHtml
            .replace(Regex("<!--[\\s\\S]*?-->"), " ")
            .replace(Regex("<head[^>]*>[\\s\\S]*?</head>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<noscript[^>]*>[\\s\\S]*?</noscript>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<svg[^>]*>[\\s\\S]*?</svg>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<nav[^>]*>[\\s\\S]*?</nav>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("<footer[^>]*>[\\s\\S]*?</footer>", RegexOption.IGNORE_CASE), " ")

        val articleBlock = Regex("<(?:article|main)[^>]*>([\\s\\S]*?)</(?:article|main)>", RegexOption.IGNORE_CASE)
            .find(cleanedBodySource)?.groupValues?.getOrNull(1)
            ?: cleanedBodySource

        val bodyText = decodeHtmlEntities(
            articleBlock
                .replace(Regex("</?(?:p|div|li|h[1-6]|br|tr|blockquote)[^>]*>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), " ")
        )
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()

        val combined = buildString {
            val cleanDesc = decodeHtmlEntities(metaDesc).replace(Regex("\\s+"), " ").trim()
            if (cleanDesc.isNotBlank() && !bodyText.contains(cleanDesc.take(40), ignoreCase = true)) {
                appendLine(cleanDesc)
                appendLine()
            }
            append(bodyText)
        }.trim().take(3600)

        return pageTitle to combined
    }

    private fun extractFanFictionNetStory(rawHtml: String, fallbackUrl: String): Pair<String, String>? {
        val storyBlock = Regex(
            "<div[^>]+id=[\"']storytext[\"'][^>]*>([\\s\\S]*?)</div>",
            RegexOption.IGNORE_CASE
        ).find(rawHtml)?.groupValues?.getOrNull(1)
            ?: Regex(
                "<div[^>]+class=[\"'][^\"']*storytext[^\"']*[\"'][^>]*>([\\s\\S]*?)</div>",
                RegexOption.IGNORE_CASE
            ).find(rawHtml)?.groupValues?.getOrNull(1)
            ?: return null

        val storyText = decodeHtmlEntities(
            storyBlock
                .replace(Regex("</?(?:p|br|div|hr)[^>]*>", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("<[^>]+>"), " ")
        )
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()

        if (storyText.length < 40) return null

        val profileBlock = Regex(
            "<div[^>]+id=[\"']profile_top[\"'][^>]*>([\\s\\S]*?)</div>\\s*</div>",
            RegexOption.IGNORE_CASE
        ).find(rawHtml)?.groupValues?.getOrNull(1).orEmpty()

        val titleFromB = Regex("<b[^>]*class=[\"']xcontrast_txt[\"'][^>]*>([\\s\\S]*?)</b>", RegexOption.IGNORE_CASE)
            .find(profileBlock.ifBlank { rawHtml })?.groupValues?.getOrNull(1)
        val htmlTitle = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
            .find(rawHtml)?.groupValues?.getOrNull(1)
        val storyTitle = decodeHtmlEntities((titleFromB ?: htmlTitle ?: "FanFiction.net Story"))
            .replace(Regex("\\s*\\|\\s*FanFiction.*$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "FanFiction.net Story" }

        val profileText = if (profileBlock.isNotBlank()) {
            decodeHtmlEntities(
                profileBlock
                    .replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<[^>]+>"), " ")
            ).replace(Regex("\\s+"), " ").trim()
        } else ""

        val formatted = buildString {
            if (profileText.isNotBlank()) {
                appendLine("Story Header: ${profileText.take(500)}")
                appendLine()
            }
            append(storyText)
        }.trim().take(6000)

        return storyTitle to formatted
    }

    suspend fun readLocalDocumentExtract(
        context: Context,
        uri: Uri
    ): RealWorldSourceExtract = withContext(Dispatchers.IO) {
        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull().orEmpty().ifBlank {
            uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Document"
        }

        val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        val rawBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(262_144) // Cap read at 256 KB
                val out = java.io.ByteArrayOutputStream()
                var total = 0
                while (total < 262_144) {
                    val read = stream.read(buffer, 0, minOf(buffer.size, 262_144 - total))
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    total += read
                }
                out.toString(Charsets.UTF_8.name())
            }
        }.getOrElse { err ->
            return@withContext RealWorldSourceExtract(
                sourceTitle = displayName,
                sourceSubtitle = "File Read Failed",
                rawExtract = "",
                sourceUrl = uri.toString(),
                sourceProvider = "Local File Import",
                fetchSucceeded = false,
                fetchFailureReason = "Could not read \"$displayName\": ${err.localizedMessage ?: err.javaClass.simpleName}",
                sourceKind = ExternalSourceKind.LOCAL_FILE.name
            )
        }.orEmpty()

        if (rawBytes.isBlank()) {
            return@withContext RealWorldSourceExtract(
                sourceTitle = displayName,
                sourceSubtitle = "Empty File",
                rawExtract = "",
                sourceUrl = uri.toString(),
                sourceProvider = "Local File Import",
                fetchSucceeded = false,
                fetchFailureReason = "The selected file \"$displayName\" appears empty or unreadable as text. Export your wiki or Google Doc as .txt, .md, or .html and retry.",
                sourceKind = ExternalSourceKind.LOCAL_FILE.name
            )
        }

        val isHtml = mimeType.contains("html") ||
            displayName.endsWith(".html", ignoreCase = true) ||
            displayName.endsWith(".htm", ignoreCase = true) ||
            rawBytes.trimStart().startsWith("<!doctype", ignoreCase = true) ||
            rawBytes.trimStart().startsWith("<html", ignoreCase = true)

        val (resolvedTitle, cleanText) = if (isHtml) {
            extractReadableTextFromHtml(rawBytes, displayName.substringBeforeLast('.'))
        } else {
            val baseTitle = displayName.substringBeforeLast('.').ifBlank { displayName }
            val strippedMd = rawBytes
                .replace("\r\n", "\n")
                .trim()
                .take(6000)
            baseTitle to strippedMd
        }

        if (cleanText.length < 10) {
            return@withContext RealWorldSourceExtract(
                sourceTitle = resolvedTitle,
                sourceSubtitle = "Unsupported Binary or Empty File",
                rawExtract = "",
                sourceUrl = uri.toString(),
                sourceProvider = "Local File Import",
                fetchSucceeded = false,
                fetchFailureReason = "\"$displayName\" did not contain readable text. Please choose a .txt, .md, or .html export.",
                sourceKind = ExternalSourceKind.LOCAL_FILE.name
            )
        }

        RealWorldSourceExtract(
            sourceTitle = resolvedTitle,
            sourceSubtitle = "Imported Document ($displayName)",
            rawExtract = cleanText,
            sourceUrl = uri.toString(),
            sourceProvider = "Local Wiki / Doc File",
            fetchSucceeded = true,
            sourceKind = ExternalSourceKind.LOCAL_FILE.name
        )
    }

    suspend fun fetchRealWorldSourceMaterial(
        queryOrUrl: String,
        supplementaryNotes: String = "",
        preferredSourceKind: ExternalSourceKind = ExternalSourceKind.AUTO
    ): RealWorldSourceExtract = withContext(Dispatchers.IO) {
        val trimmed = queryOrUrl.trim()
        if (trimmed.isBlank() && supplementaryNotes.isNotBlank()) {
            return@withContext RealWorldSourceExtract(
                sourceTitle = "External Source Excerpt",
                sourceSubtitle = "Direct Source Import",
                rawExtract = supplementaryNotes.trim().take(6000),
                sourceUrl = "local://excerpt",
                sourceProvider = "Direct Source Input",
                fetchSucceeded = true,
                sourceKind = preferredSourceKind.name
            )
        }

        val userAgent = "LoreWeaverWorldBuilder/1.0 (Android; WorldBuilding Reference)"
        val browserUserAgent = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        val isUrlInput = looksLikeWebLink(trimmed)

        if (isUrlInput) {
            val targetUrl = normalizeWebUrl(trimmed)
            val parsedUri = runCatching { java.net.URI(targetUrl) }.getOrNull()
            val host = parsedUri?.host?.lowercase().orEmpty()
            val scheme = parsedUri?.scheme?.lowercase().orEmpty().ifBlank { "https" }
            val authority = parsedUri?.rawAuthority.orEmpty().ifBlank { host }
            if (parsedUri == null || host.isBlank()) {
                return@withContext RealWorldSourceExtract(
                    sourceTitle = trimmed,
                    sourceSubtitle = "Invalid Link Format",
                    rawExtract = supplementaryNotes.trim(),
                    sourceUrl = targetUrl,
                    sourceProvider = "External Link Fetch Failed",
                    fetchSucceeded = false,
                    fetchFailureReason = "The link \"$trimmed\" is not a valid URL. Use a full link starting with https:// (or paste an excerpt below).",
                    sourceKind = preferredSourceKind.name
                )
            }

            try {
                // 1. Google Docs Handler (supports /document/d/{id}/... and published /document/d/e/{id}/pub)
                if (host.contains("docs.google.com") && targetUrl.contains("/document/", ignoreCase = true)) {
                    val pubIdMatch = Regex("/document/d/e/([a-zA-Z0-9_-]+)").find(targetUrl)
                    val docIdMatch = Regex("/document/(?:u/\\d+/)?d/([a-zA-Z0-9_-]+)").find(targetUrl)
                    val fetchUrl = when {
                        pubIdMatch != null -> "https://docs.google.com/document/d/e/${pubIdMatch.groupValues[1]}/pub"
                        docIdMatch != null -> "https://docs.google.com/document/d/${docIdMatch.groupValues[1]}/export?format=txt"
                        else -> targetUrl
                    }
                    val req = Request.Builder()
                        .url(fetchUrl)
                        .header("User-Agent", browserUserAgent)
                        .header("Accept", "text/plain,text/html;q=0.9,*/*;q=0.8")
                        .get()
                        .build()
                    importHttpClient.newCall(req).execute().use { resp ->
                        val finalUrl = resp.request.url.toString()
                        val body = resp.body?.string().orEmpty()
                        val redirectedToLogin = finalUrl.contains("accounts.google.com", ignoreCase = true) ||
                            body.contains("ServiceLogin", ignoreCase = true)

                        if (resp.isSuccessful && !redirectedToLogin) {
                            val (docTitle, docText) = if (pubIdMatch != null || resp.header("Content-Type").orEmpty().contains("html", ignoreCase = true)) {
                                extractReadableTextFromHtml(body, "Google Doc")
                            } else {
                                val cleaned = body.replace("\r\n", "\n").trim()
                                val firstHeading = cleaned.lineSequence()
                                    .map { it.trim() }
                                    .firstOrNull { it.length in 3..90 }
                                    ?: "Google Doc Lore Entry"
                                firstHeading to cleaned.take(6000)
                            }
                            val combined = buildString {
                                if (docText.isNotBlank()) append(docText)
                                if (supplementaryNotes.isNotBlank()) {
                                    if (isNotEmpty()) append("\n\nAdditional Source Context:\n")
                                    append(supplementaryNotes.trim())
                                }
                            }.trim()
                            if (combined.length >= 20) {
                                return@withContext RealWorldSourceExtract(
                                    sourceTitle = docTitle,
                                    sourceSubtitle = "Google Docs Import",
                                    rawExtract = combined.take(6000),
                                    sourceUrl = targetUrl,
                                    sourceProvider = "Google Docs",
                                    fetchSucceeded = true,
                                    httpStatusCode = resp.code,
                                    sourceKind = ExternalSourceKind.GOOGLE_DOCS.name
                                )
                            }
                        }
                        return@withContext RealWorldSourceExtract(
                            sourceTitle = "Private or Protected Google Doc",
                            sourceSubtitle = "Google Sign-In / Share Access Required",
                            rawExtract = supplementaryNotes.trim(),
                            sourceUrl = targetUrl,
                            sourceProvider = "Google Docs",
                            fetchSucceeded = false,
                            httpStatusCode = resp.code,
                            fetchFailureReason = "Could not download this Google Doc directly (it is private or requires Google login). Either set sharing to \"Anyone with the link can view\", tap \"Open in App Browser\" to sign in & capture it, or upload a .txt/.html export.",
                            sourceKind = ExternalSourceKind.GOOGLE_DOCS.name
                        )
                    }
                }

                // 2. FanFiction.net Handler (tries mobile/desktop URLs and parses #profile_top + #storytext; guides to In-App Browser if Cloudflare blocks HTTP client)
                if (host.endsWith("fanfiction.net")) {
                    val storyMatch = Regex("/s/(\\d+)(?:/(\\d+))?").find(parsedUri.path.orEmpty())
                    val candidateUrls = if (storyMatch != null) {
                        val storyId = storyMatch.groupValues[1]
                        val chapter = storyMatch.groupValues[2].ifBlank { "1" }
                        listOf(
                            "https://m.fanfiction.net/s/$storyId/$chapter/",
                            "https://www.fanfiction.net/s/$storyId/$chapter/",
                            targetUrl
                        ).distinct()
                    } else {
                        listOf(targetUrl)
                    }

                    var lastCode = 0
                    for (ffnUrl in candidateUrls) {
                        val req = Request.Builder()
                            .url(ffnUrl)
                            .header("User-Agent", browserUserAgent)
                            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                            .header("Accept-Language", "en-US,en;q=0.9")
                            .get()
                            .build()
                        importHttpClient.newCall(req).execute().use { resp ->
                            lastCode = resp.code
                            val body = resp.body?.string().orEmpty()
                            if (resp.isSuccessful) {
                                val parsedStory = extractFanFictionNetStory(body, ffnUrl)
                                    ?: extractReadableTextFromHtml(body, "FanFiction.net Story").takeIf {
                                        !body.contains("cf-browser-verification", ignoreCase = true) &&
                                            !body.contains("Just a moment...", ignoreCase = true) &&
                                            it.second.length > 220
                                    }
                                if (parsedStory != null) {
                                    val combined = buildString {
                                        append(parsedStory.second)
                                        if (supplementaryNotes.isNotBlank()) {
                                            append("\n\nAdditional Source Notes:\n")
                                            append(supplementaryNotes.trim())
                                        }
                                    }.trim().take(6000)
                                    return@withContext RealWorldSourceExtract(
                                        sourceTitle = parsedStory.first,
                                        sourceSubtitle = "FanFiction.net Story Import",
                                        rawExtract = combined,
                                        sourceUrl = targetUrl,
                                        sourceProvider = "FanFiction.net",
                                        fetchSucceeded = true,
                                        httpStatusCode = resp.code,
                                        sourceKind = ExternalSourceKind.FANFICTION_NET.name
                                    )
                                }
                            }
                        }
                    }

                    return@withContext RealWorldSourceExtract(
                        sourceTitle = "FanFiction.net Story",
                        sourceSubtitle = "Cloudflare Browser Verification Active",
                        rawExtract = supplementaryNotes.trim(),
                        sourceUrl = targetUrl,
                        sourceProvider = "FanFiction.net",
                        fetchSucceeded = false,
                        httpStatusCode = lastCode.takeIf { it > 0 },
                        fetchFailureReason = "FanFiction.net protected this story with Cloudflare verification (HTTP ${if (lastCode > 0) lastCode else 403}). Tap \"Open in App Browser\" below to load the story inside LoreWeaver and capture the chapter directly!",
                        sourceKind = ExternalSourceKind.FANFICTION_NET.name
                    )
                }

                // 3. Fast-path Wikipedia links (supports localized & mobile subdomains like fr.wikipedia.org or en.m.wikipedia.org)
                if (host.endsWith("wikipedia.org") && targetUrl.contains("/wiki/", ignoreCase = true)) {
                    val wikiHost = host.replace(".m.wikipedia.org", ".wikipedia.org")
                    val wikiSlug = targetUrl.substringAfter("/wiki/")
                        .substringBefore("#")
                        .substringBefore("?")
                    val apiUrl = "https://$wikiHost/api/rest_v1/page/summary/$wikiSlug"
                    val req = Request.Builder()
                        .url(apiUrl)
                        .header("User-Agent", userAgent)
                        .header("Accept", "application/json")
                        .get()
                        .build()
                    importHttpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val body = resp.body?.string().orEmpty()
                            val json = JSONObject(body)
                            val title = json.optString("title", wikiSlug.replace('_', ' '))
                            val desc = json.optString("description", "Wikipedia Encyclopedia Entry")
                            val extract = json.optString("extract", "")
                            val combined = if (supplementaryNotes.isNotBlank()) {
                                "$extract\n\nAdditional Source Context:\n$supplementaryNotes"
                            } else extract
                            if (combined.isNotBlank()) {
                                return@withContext RealWorldSourceExtract(
                                    sourceTitle = title,
                                    sourceSubtitle = desc,
                                    rawExtract = combined,
                                    sourceUrl = targetUrl,
                                    sourceProvider = "Wikipedia REST API",
                                    fetchSucceeded = true,
                                    httpStatusCode = resp.code,
                                    sourceKind = ExternalSourceKind.PERSONAL_WIKI.name
                                )
                            }
                        } else if (resp.code == 404) {
                            return@withContext RealWorldSourceExtract(
                                sourceTitle = wikiSlug.replace('_', ' '),
                                sourceSubtitle = "Wikipedia Page Not Found",
                                rawExtract = supplementaryNotes.trim(),
                                sourceUrl = targetUrl,
                                sourceProvider = "Wikipedia REST API",
                                fetchSucceeded = false,
                                httpStatusCode = resp.code,
                                fetchFailureReason = "Wikipedia returned HTTP 404 (page not found) for \"$targetUrl\". Check the spelling or paste an excerpt manually.",
                                sourceKind = ExternalSourceKind.PERSONAL_WIKI.name
                            )
                        }
                    }
                }

                // 4. Personal Wiki / MediaWiki Auto-Discovery (Fandom, Miraheze, self-hosted MediaWiki instances)
                val looksLikeWikiUrl = preferredSourceKind == ExternalSourceKind.PERSONAL_WIKI ||
                    host.contains("fandom.com") ||
                    host.contains("miraheze.org") ||
                    host.contains("wiki.") ||
                    targetUrl.contains("/wiki/", ignoreCase = true) ||
                    targetUrl.contains("index.php?title=", ignoreCase = true)

                if (looksLikeWikiUrl) {
                    val wikiTitleRaw = when {
                        targetUrl.contains("/wiki/", ignoreCase = true) ->
                            targetUrl.substringAfter("/wiki/").substringBefore("#").substringBefore("?")
                        targetUrl.contains("title=", ignoreCase = true) ->
                            targetUrl.substringAfter("title=").substringBefore("&").substringBefore("#")
                        else -> ""
                    }
                    if (wikiTitleRaw.isNotBlank()) {
                        val decodedTitle = runCatching {
                            java.net.URLDecoder.decode(wikiTitleRaw, "UTF-8")
                        }.getOrDefault(wikiTitleRaw)
                        val encodedTitle = java.net.URLEncoder.encode(decodedTitle, "UTF-8")
                        val apiEndpoints = listOf(
                            "$scheme://$authority/api.php?action=query&prop=extracts&explaintext=1&redirects=1&titles=$encodedTitle&format=json",
                            "$scheme://$authority/w/api.php?action=query&prop=extracts&explaintext=1&redirects=1&titles=$encodedTitle&format=json"
                        )
                        for (wikiApiUrl in apiEndpoints) {
                            runCatching {
                                val req = Request.Builder()
                                    .url(wikiApiUrl)
                                    .header("User-Agent", userAgent)
                                    .header("Accept", "application/json")
                                    .get()
                                    .build()
                                importHttpClient.newCall(req).execute().use { resp ->
                                    if (resp.isSuccessful && resp.header("Content-Type").orEmpty().contains("json", ignoreCase = true)) {
                                        val json = JSONObject(resp.body?.string().orEmpty())
                                        val pagesObj = json.optJSONObject("query")?.optJSONObject("pages")
                                        val firstKey = pagesObj?.keys()?.asSequence()?.firstOrNull()
                                        val pageObj = firstKey?.let { pagesObj.optJSONObject(it) }
                                        val extract = pageObj?.optString("extract", "").orEmpty().trim()
                                        val title = pageObj?.optString("title", "").orEmpty()
                                            .ifBlank { decodedTitle.replace('_', ' ') }
                                        if (extract.length >= 30) {
                                            val combined = buildString {
                                                append(extract)
                                                if (supplementaryNotes.isNotBlank()) {
                                                    append("\n\nAdditional Source Notes:\n")
                                                    append(supplementaryNotes.trim())
                                                }
                                            }.trim().take(6000)
                                            return@withContext RealWorldSourceExtract(
                                                sourceTitle = title,
                                                sourceSubtitle = "Personal Wiki ($host)",
                                                rawExtract = combined,
                                                sourceUrl = targetUrl,
                                                sourceProvider = "Personal Wiki (MediaWiki API)",
                                                fetchSucceeded = true,
                                                httpStatusCode = resp.code,
                                                sourceKind = ExternalSourceKind.PERSONAL_WIKI.name
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. General external HTTP/HTTPS link fetch (personal wikis on Wikidot/Obsidian/Notion/GitHub Pages/blogs)
                suspend fun executeGet(urlToFetch: String): RealWorldSourceExtract {
                    val req = Request.Builder()
                        .url(urlToFetch)
                        .header("User-Agent", browserUserAgent)
                        .header("Accept", "text/html,application/xhtml+xml,application/json,text/plain;q=0.9,*/*;q=0.5")
                        .get()
                        .build()
                    importHttpClient.newCall(req).execute().use { resp ->
                        val statusCode = resp.code
                        val contentType = resp.header("Content-Type").orEmpty().lowercase()
                        if (!resp.isSuccessful) {
                            val reason = when (statusCode) {
                                401 -> "The link returned HTTP 401 (Authentication required). Open it in the In-App Browser to log in and capture it, or paste an excerpt manually."
                                403 -> "The link returned HTTP 403 (Forbidden / Bot protection). Tap \"Open in App Browser\" to load and capture this page directly, or paste an excerpt manually."
                                404 -> "The link returned HTTP 404 (Page not found). Verify the URL is correct."
                                429 -> "The link returned HTTP 429 (Rate limited by the host). Wait a moment or paste an excerpt directly."
                                in 500..599 -> "The target website returned server error HTTP $statusCode."
                                else -> "The link returned HTTP $statusCode and could not be read."
                            }
                            return RealWorldSourceExtract(
                                sourceTitle = host.ifBlank { urlToFetch },
                                sourceSubtitle = "HTTP $statusCode Fetch Error",
                                rawExtract = supplementaryNotes.trim(),
                                sourceUrl = urlToFetch,
                                sourceProvider = "External Web Source",
                                fetchSucceeded = false,
                                httpStatusCode = statusCode,
                                fetchFailureReason = reason,
                                sourceKind = preferredSourceKind.name
                            )
                        }

                        val isTextLike = contentType.isBlank() ||
                            contentType.contains("text/") ||
                            contentType.contains("json") ||
                            contentType.contains("xml") ||
                            contentType.contains("html") ||
                            contentType.contains("markdown")
                        if (!isTextLike) {
                            return RealWorldSourceExtract(
                                sourceTitle = host.ifBlank { urlToFetch },
                                sourceSubtitle = "Unsupported Content-Type",
                                rawExtract = supplementaryNotes.trim(),
                                sourceUrl = urlToFetch,
                                sourceProvider = "External Web Source",
                                fetchSucceeded = false,
                                httpStatusCode = statusCode,
                                fetchFailureReason = "The link points to non-text content ($contentType). Export as .txt, .md, or .html and import it via Upload File.",
                                sourceKind = preferredSourceKind.name
                            )
                        }

                        val rawBody = resp.body?.string().orEmpty()
                        val (extractedTitle, extractedText) = if (contentType.contains("json") || contentType.contains("text/plain") || contentType.contains("markdown")) {
                            host to rawBody.trim().take(6000)
                        } else {
                            extractReadableTextFromHtml(rawBody, host)
                        }

                        val lowerBody = rawBody.lowercase()
                        val isBotOrJsWall = (
                            lowerBody.contains("cf-browser-verification") ||
                                lowerBody.contains("just a moment...") ||
                                lowerBody.contains("enable javascript and cookies") ||
                                lowerBody.contains("please enable cookies")
                            ) && extractedText.length < 400

                        if (isBotOrJsWall) {
                            return RealWorldSourceExtract(
                                sourceTitle = extractedTitle,
                                sourceSubtitle = "JavaScript / Bot Protection Blocked",
                                rawExtract = supplementaryNotes.trim(),
                                sourceUrl = urlToFetch,
                                sourceProvider = "External Web Source",
                                fetchSucceeded = false,
                                httpStatusCode = statusCode,
                                fetchFailureReason = "The page at $host uses Cloudflare or JavaScript-only rendering. Tap \"Open in App Browser\" to load it inside LoreWeaver and capture the text directly.",
                                sourceKind = preferredSourceKind.name
                            )
                        }

                        val combined = buildString {
                            if (extractedText.isNotBlank()) append(extractedText)
                            if (supplementaryNotes.isNotBlank()) {
                                if (isNotEmpty()) append("\n\nAdditional Source Notes:\n")
                                append(supplementaryNotes.trim())
                            }
                        }.trim().take(6000)

                        if (combined.length < 25) {
                            return RealWorldSourceExtract(
                                sourceTitle = extractedTitle,
                                sourceSubtitle = "Empty Page Content",
                                rawExtract = combined,
                                sourceUrl = urlToFetch,
                                sourceProvider = "External Web Source",
                                fetchSucceeded = false,
                                httpStatusCode = statusCode,
                                fetchFailureReason = "The webpage returned almost no readable static text (it may render via JavaScript or require sign-in). Tap \"Open in App Browser\" to capture it directly.",
                                sourceKind = preferredSourceKind.name
                            )
                        }

                        val resolvedKind = if (looksLikeWikiUrl) ExternalSourceKind.PERSONAL_WIKI else preferredSourceKind
                        val resolvedProvider = if (looksLikeWikiUrl) "Personal Wiki ($host)" else "External Web Source"
                        return RealWorldSourceExtract(
                            sourceTitle = extractedTitle,
                            sourceSubtitle = "Imported from $host",
                            rawExtract = combined,
                            sourceUrl = urlToFetch,
                            sourceProvider = resolvedProvider,
                            fetchSucceeded = true,
                            httpStatusCode = statusCode,
                            sourceKind = resolvedKind.name
                        )
                    }
                }

                return@withContext executeGet(targetUrl)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val rawMsg = e.localizedMessage ?: e.javaClass.simpleName
                val failureReason = when {
                    rawMsg.contains("CLEARTEXT", ignoreCase = true) ->
                        "Android blocked this unencrypted http:// link (cleartext traffic policy). Try changing http:// to https:// or paste an excerpt manually."
                    e is java.net.UnknownHostException ->
                        "Could not resolve host \"$host\". Check your internet connection or verify the link URL."
                    e is java.net.SocketTimeoutException || e is java.io.InterruptedIOException ->
                        "Timed out while downloading content from \"$host\" (>20s). Retry or open it in the In-App Browser."
                    e is javax.net.ssl.SSLException ->
                        "SSL/TLS certificate handshake failed when connecting to \"$host\" ($rawMsg)."
                    else ->
                        "Failed to fetch data from link \"$targetUrl\": $rawMsg"
                }
                return@withContext RealWorldSourceExtract(
                    sourceTitle = host.ifBlank { trimmed },
                    sourceSubtitle = "Link Fetch Failed",
                    rawExtract = supplementaryNotes.trim(),
                    sourceUrl = targetUrl,
                    sourceProvider = "External Link Fetch Failed",
                    fetchSucceeded = false,
                    fetchFailureReason = failureReason,
                    sourceKind = preferredSourceKind.name
                )
            }
        }

        // Case 2: Topic Query -> Search MediaWiki API then fetch Wikipedia REST Summary
        try {
            val encodedSearch = java.net.URLEncoder.encode(trimmed, "UTF-8")
            val searchUrl = "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encodedSearch&utf8=1&format=json&srlimit=1"
            var resolvedSlug = trimmed.replace(' ', '_')

            val searchReq = Request.Builder()
                .url(searchUrl)
                .header("User-Agent", userAgent)
                .get()
                .build()
            importHttpClient.newCall(searchReq).execute().use { searchResp ->
                if (searchResp.isSuccessful) {
                    val searchJson = JSONObject(searchResp.body?.string().orEmpty())
                    val searchArr = searchJson.optJSONObject("query")?.optJSONArray("search")
                    if (searchArr != null && searchArr.length() > 0) {
                        val firstHitTitle = searchArr.getJSONObject(0).optString("title", "")
                        if (firstHitTitle.isNotBlank()) {
                            resolvedSlug = java.net.URLEncoder.encode(firstHitTitle.replace(' ', '_'), "UTF-8")
                        }
                    }
                }
            }

            val summaryUrl = "https://en.wikipedia.org/api/rest_v1/page/summary/$resolvedSlug"
            val summaryReq = Request.Builder()
                .url(summaryUrl)
                .header("User-Agent", userAgent)
                .get()
                .build()
            importHttpClient.newCall(summaryReq).execute().use { summaryResp ->
                if (summaryResp.isSuccessful) {
                    val json = JSONObject(summaryResp.body?.string().orEmpty())
                    val title = json.optString("title", trimmed)
                    val description = json.optString("description", "Real-World Historical / Encyclopedia Entity")
                    val extract = json.optString("extract", "")
                    val pageUrl = json.optJSONObject("content_urls")
                        ?.optJSONObject("desktop")
                        ?.optString("page")
                        ?: "https://en.wikipedia.org/wiki/$resolvedSlug"
                    val combined = if (supplementaryNotes.isNotBlank()) {
                        "$extract\n\nAdditional Source Context:\n$supplementaryNotes"
                    } else extract
                    if (combined.isNotBlank()) {
                        return@withContext RealWorldSourceExtract(
                            sourceTitle = title,
                            sourceSubtitle = description,
                            rawExtract = combined,
                            sourceUrl = pageUrl,
                            sourceProvider = "Wikipedia Encyclopedia",
                            fetchSucceeded = true,
                            httpStatusCode = summaryResp.code,
                            sourceKind = ExternalSourceKind.PERSONAL_WIKI.name
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Topic search can safely fall through to AI knowledge synthesis
        }

        RealWorldSourceExtract(
            sourceTitle = trimmed,
            sourceSubtitle = "Real-World Reference Topic",
            rawExtract = buildString {
                append("Real-world topic requested for import: $trimmed.")
                if (supplementaryNotes.isNotBlank()) {
                    append("\nSource details provided: $supplementaryNotes")
                }
            },
            sourceUrl = "https://en.wikipedia.org/wiki/${trimmed.replace(' ', '_')}",
            sourceProvider = "Real-World Knowledge Synthesis",
            fetchSucceeded = true,
            sourceKind = preferredSourceKind.name
        )
    }
}

enum class ExternalSourceKind(val label: String) {
    AUTO("Any Link / Topic"),
    PERSONAL_WIKI("Personal Wiki"),
    GOOGLE_DOCS("Google Docs"),
    FANFICTION_NET("FanFiction.net"),
    LOCAL_FILE("Local File (.txt/.md/.html)")
}

data class RealWorldSourceExtract(
    val sourceTitle: String,
    val sourceSubtitle: String,
    val rawExtract: String,
    val sourceUrl: String,
    val sourceProvider: String,
    val fetchSucceeded: Boolean = true,
    val httpStatusCode: Int? = null,
    val fetchFailureReason: String? = null,
    val sourceKind: String = ExternalSourceKind.AUTO.name
)

