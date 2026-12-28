package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.AppSettings
import com.example.data.ScrimLobby
import com.example.data.ScrimMatch
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class CloudSyncStatus(
    val isSyncing: Boolean = false,
    val lastSyncMillis: Long = 0L,
    val syncedLobbyCount: Int = 0,
    val lastError: String? = null,
    val isConnected: Boolean = false
)

class CloudSyncManager(context: Context) {

    private val appContext: Context = context.applicationContext ?: context
    private val databaseId: String = runCatching {
        appContext.getString(R.string.firestore_database_id)
    }.getOrDefault("")

    private val firestore: FirebaseFirestore?
        get() = if (databaseId.isBlank()) null else FirebaseSafety.safeFirestore(appContext, databaseId)

    val isAvailable: Boolean
        get() = firestore != null

    private val _status = MutableStateFlow(CloudSyncStatus())
    val status: StateFlow<CloudSyncStatus> = _status.asStateFlow()

    private val idRegex = Regex("^[a-zA-Z0-9_\\-]+$")

    private fun safeId(raw: String): String {
        val cleaned = raw.trim()
        return if (cleaned.length in 1..128 && idRegex.matches(cleaned)) {
            cleaned
        } else {
            UUID.nameUUIDFromBytes(cleaned.toByteArray()).toString()
        }
    }

    private fun requireFirestore(): FirebaseFirestore? {
        val db = firestore
        if (db == null) {
            _status.update {
                it.copy(
                    isConnected = false,
                    lastError = "Cloud sync unavailable in this build (local storage active)."
                )
            }
        }
        return db
    }

    private fun userDocRef(db: FirebaseFirestore, uid: String) = db.collection("users").document(uid)

    private fun lobbiesColRef(db: FirebaseFirestore, uid: String) = userDocRef(db, uid).collection("lobbies")

    /**
     * Syncs the authenticated user's profile document under /users/{uid}.
     * Preserves immutable userId & createdAt on updates.
     */
    suspend fun syncUserProfile(
        user: FirebaseUser,
        settings: AppSettings
    ): Result<Unit> {
        val uid = user.uid
        val path = "users/$uid"
        val db = requireFirestore() ?: return Result.failure(IllegalStateException("Cloud sync unavailable"))
        return try {
            val docRef = userDocRef(db, uid)
            val snap = docRef.get().await()
            val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: settings.defaultTeamName.takeIf { it.isNotBlank() }
                ?: "FF Player").take(120)

            val optionalEmail = user.email?.takeIf { it.isNotBlank() }?.take(200)
            val optionalPhoto = user.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.take(600)
            val optionalTeam = settings.defaultTeamName.trim().take(100)
            val playersList = settings.defaultPlayerNames
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(8)

            if (snap.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "displayName" to displayName,
                    "email" to optionalEmail,
                    "photoUrl" to optionalPhoto,
                    "defaultTeamName" to optionalTeam,
                    "defaultPlayerNames" to playersList,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            } else {
                val data = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to optionalEmail,
                    "photoUrl" to optionalPhoto,
                    "defaultTeamName" to optionalTeam,
                    "defaultPlayerNames" to playersList,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(data, SetOptions.merge()).await()
            }
            _status.update { it.copy(isConnected = true, lastError = null) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            _status.update { it.copy(lastError = e.localizedMessage ?: "Profile sync failed") }
            Result.failure(e)
        }
    }

    /**
     * Uploads or updates a single lobby (without binary screenshots) under /users/{uid}/lobbies/{lobbyId}.
     * Preserves immutable userId and createdAt on update.
     */
    suspend fun upsertLobby(
        uid: String,
        lobby: ScrimLobby
    ): Result<Unit> {
        val docId = safeId(lobby.id)
        val path = "users/$uid/lobbies/$docId"
        val db = requireFirestore() ?: return Result.failure(IllegalStateException("Cloud sync unavailable"))
        return try {
            val docRef = lobbiesColRef(db, uid).document(docId)
            val snap = docRef.get().await()

            val matchMaps = lobby.matches
                .sortedBy { it.matchNumber }
                .take(30)
                .map { m ->
                    val map = mutableMapOf<String, Any>(
                        "id" to m.id.take(128),
                        "matchNumber" to m.matchNumber.coerceIn(1, 30),
                        "mapName" to m.mapName.ifBlank { "Bermuda" }.take(60),
                        "rank" to m.rank.coerceIn(1, 12),
                        "kills" to m.kills.coerceAtLeast(0),
                        "placementPoints" to m.placementPoints.coerceAtLeast(0),
                        "killPoints" to m.killPoints.coerceAtLeast(0),
                        "totalPoints" to m.totalPoints.coerceAtLeast(0),
                        "notes" to m.notes.take(400),
                        "timestamp" to m.timestamp.coerceAtLeast(0L)
                    )
                    m.screenshotFileName?.takeIf { it.isNotBlank() }?.let {
                        map["screenshotFileName"] = it.take(160)
                    }
                    map
                }

            val cleanPlayers = lobby.playerNames.map { it.trim() }.filter { it.isNotBlank() }.take(8)
            val cleanStanding = lobby.overallStanding?.coerceIn(1, 12)

            if (snap.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "dateIso" to lobby.dateIso.ifBlank { "2026-01-01" }.take(20),
                    "lobbyName" to lobby.lobbyName.ifBlank { lobby.displayRecordName }.take(120),
                    "teamName" to lobby.teamName.ifBlank { "My Squad" }.take(100),
                    "playerNames" to cleanPlayers,
                    "organizer" to lobby.organizer.take(120),
                    "slotNumber" to lobby.slotNumber.take(40),
                    "timeLabel" to lobby.timeLabel.ifBlank { "6:00 PM" }.take(40),
                    "plannedMatches" to lobby.plannedMatches.coerceIn(1, 20),
                    "lobbyAccentKey" to lobby.lobbyAccentKey.ifBlank { "AUTO" }.take(30),
                    "clientCreatedAt" to lobby.createdAt.coerceAtLeast(0L),
                    "clientUpdatedAt" to lobby.updatedAt.coerceAtLeast(0L),
                    "matches" to matchMaps,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanStanding != null) {
                    updates["overallStanding"] = cleanStanding
                } else if (snap.contains("overallStanding")) {
                    updates["overallStanding"] = FieldValue.delete()
                }
                docRef.update(updates).await()
            } else {
                val data = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "dateIso" to lobby.dateIso.ifBlank { "2026-01-01" }.take(20),
                    "lobbyName" to lobby.lobbyName.ifBlank { lobby.displayRecordName }.take(120),
                    "teamName" to lobby.teamName.ifBlank { "My Squad" }.take(100),
                    "playerNames" to cleanPlayers,
                    "organizer" to lobby.organizer.take(120),
                    "slotNumber" to lobby.slotNumber.take(40),
                    "timeLabel" to lobby.timeLabel.ifBlank { "6:00 PM" }.take(40),
                    "plannedMatches" to lobby.plannedMatches.coerceIn(1, 20),
                    "lobbyAccentKey" to lobby.lobbyAccentKey.ifBlank { "AUTO" }.take(30),
                    "clientCreatedAt" to lobby.createdAt.coerceAtLeast(0L),
                    "clientUpdatedAt" to lobby.updatedAt.coerceAtLeast(0L),
                    "matches" to matchMaps,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanStanding != null) {
                    data["overallStanding"] = cleanStanding
                }
                docRef.set(data).await()
            }

            _status.update {
                it.copy(
                    lastSyncMillis = System.currentTimeMillis(),
                    isConnected = true,
                    lastError = null
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            _status.update { it.copy(lastError = e.localizedMessage ?: "Failed syncing lobby") }
            Result.failure(e)
        }
    }

    suspend fun deleteLobby(uid: String, lobbyId: String): Result<Unit> {
        val docId = safeId(lobbyId)
        val path = "users/$uid/lobbies/$docId"
        val db = requireFirestore() ?: return Result.failure(IllegalStateException("Cloud sync unavailable"))
        return try {
            lobbiesColRef(db, uid).document(docId).delete().await()
            _status.update {
                it.copy(
                    lastSyncMillis = System.currentTimeMillis(),
                    isConnected = true,
                    lastError = null
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            _status.update { it.copy(lastError = e.localizedMessage ?: "Failed deleting cloud lobby") }
            Result.failure(e)
        }
    }

    suspend fun pullAllCloudLobbies(uid: String): Result<List<ScrimLobby>> {
        val path = "users/$uid/lobbies"
        val db = requireFirestore() ?: return Result.failure(IllegalStateException("Cloud sync unavailable"))
        return try {
            val snapshot = lobbiesColRef(db, uid).get().await()
            val lobbies = snapshot.documents.mapNotNull { decodeLobby(it) }
            _status.update {
                it.copy(
                    syncedLobbyCount = lobbies.size,
                    lastSyncMillis = System.currentTimeMillis(),
                    isConnected = true,
                    lastError = null
                )
            }
            Result.success(lobbies)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            _status.update { it.copy(lastError = e.localizedMessage ?: "Failed fetching cloud lobbies") }
            Result.failure(e)
        }
    }

    suspend fun pushAllLocalLobbies(uid: String, lobbies: List<ScrimLobby>): Result<Int> {
        if (lobbies.isEmpty()) {
            _status.update { it.copy(lastSyncMillis = System.currentTimeMillis(), isConnected = true, lastError = null) }
            return Result.success(0)
        }
        var pushed = 0
        for (lobby in lobbies) {
            val res = upsertLobby(uid, lobby)
            if (res.isSuccess) pushed++
        }
        _status.update {
            it.copy(
                syncedLobbyCount = maxOf(it.syncedLobbyCount, pushed),
                lastSyncMillis = System.currentTimeMillis()
            )
        }
        return Result.success(pushed)
    }

    /**
     * Full two-way sync: updates user profile, pulls cloud lobbies, reports them for local merge,
     * and pushes any local lobbies that are missing or newer in cloud.
     */
    suspend fun performFullSync(
        user: FirebaseUser,
        settings: AppSettings,
        localLobbies: List<ScrimLobby>,
        onMergeCloudLobbies: suspend (List<ScrimLobby>) -> Int
    ): Result<String> {
        val uid = user.uid
        _status.update { it.copy(isSyncing = true, lastError = null) }
        return try {
            syncUserProfile(user, settings)

            val cloudResult = pullAllCloudLobbies(uid)
            val cloudLobbies = cloudResult.getOrThrow()
            val cloudById = cloudLobbies.associateBy { safeId(it.id) }

            val toPush = localLobbies.filter { local ->
                val remote = cloudById[safeId(local.id)]
                remote == null || local.updatedAt > remote.updatedAt
            }

            for (lobby in toPush) {
                upsertLobby(uid, lobby)
            }

            val mergedFromCloud = onMergeCloudLobbies(cloudLobbies)
            val totalSynced = (cloudById.keys + toPush.map { safeId(it.id) }).size

            _status.update {
                it.copy(
                    isSyncing = false,
                    syncedLobbyCount = totalSynced,
                    lastSyncMillis = System.currentTimeMillis(),
                    isConnected = true,
                    lastError = null
                )
            }
            Result.success("Synced $totalSynced lobbies (${toPush.size} uploaded, $mergedFromCloud merged)")
        } catch (e: CancellationException) {
            _status.update { it.copy(isSyncing = false) }
            throw e
        } catch (e: Exception) {
            _status.update {
                it.copy(
                    isSyncing = false,
                    lastError = e.localizedMessage ?: "Cloud sync failed"
                )
            }
            Result.failure(e)
        }
    }

    /**
     * Real-time Firestore listener for lobbies owned by [uid].
     */
    fun observeCloudLobbies(uid: String): Flow<List<ScrimLobby>> {
        val db = requireFirestore() ?: return kotlinx.coroutines.flow.emptyFlow()
        val path = "users/$uid/lobbies"
        return lobbiesColRef(db, uid)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { decodeLobby(it) }
                _status.update {
                    it.copy(
                        syncedLobbyCount = list.size,
                        lastSyncMillis = System.currentTimeMillis(),
                        isConnected = true,
                        lastError = null
                    )
                }
                list
            }
            .catch { e ->
                if (e is CancellationException) throw e
                val unauthAfterSignOut = runCatching { Firebase.auth.currentUser == null }.getOrDefault(true)
                if (!unauthAfterSignOut) {
                    handleFirestoreError(e, OperationType.LIST, path)
                    _status.update { it.copy(lastError = e.localizedMessage ?: "Sync stream paused") }
                }
            }
    }

    @Suppress("UNCHECKED_CAST")
    private fun decodeLobby(doc: DocumentSnapshot): ScrimLobby? {
        if (!doc.exists()) return null
        val data = doc.data ?: return null
        val serverUpdatedMillis = (doc.getTimestamp(
            "updatedAt",
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ) as? Timestamp)?.toDate()?.time ?: 0L

        val lobbyId = doc.id
        val rawMatches = (data["matches"] as? List<*>) ?: emptyList<Any>()
        val decodedMatches = rawMatches.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            ScrimMatch(
                id = (m["id"] as? String)?.takeIf { it.isNotBlank() } ?: "$lobbyId-m${idx + 1}",
                lobbyId = lobbyId,
                matchNumber = (m["matchNumber"] as? Number)?.toInt() ?: (idx + 1),
                mapName = (m["mapName"] as? String)?.takeIf { it.isNotBlank() } ?: "Bermuda",
                rank = ((m["rank"] as? Number)?.toInt() ?: 12).coerceIn(1, 12),
                kills = ((m["kills"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                placementPoints = ((m["placementPoints"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                killPoints = ((m["killPoints"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                totalPoints = ((m["totalPoints"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                notes = (m["notes"] as? String).orEmpty(),
                screenshotFileName = m["screenshotFileName"] as? String,
                screenshotLocalPath = null,
                timestamp = (m["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        }.sortedBy { it.matchNumber }

        val players = ((data["playerNames"] as? List<*>) ?: emptyList<Any>())
            .mapNotNull { it as? String }
            .filter { it.isNotBlank() }
            .take(8)

        return ScrimLobby(
            id = lobbyId,
            dateIso = (data["dateIso"] as? String)?.takeIf { it.isNotBlank() } ?: "2026-01-01",
            lobbyName = (data["lobbyName"] as? String).orEmpty(),
            teamName = (data["teamName"] as? String)?.takeIf { it.isNotBlank() } ?: "My Squad",
            playerNames = players,
            organizer = (data["organizer"] as? String).orEmpty(),
            slotNumber = (data["slotNumber"] as? String).orEmpty(),
            timeLabel = (data["timeLabel"] as? String)?.takeIf { it.isNotBlank() } ?: "6:00 PM",
            plannedMatches = ((data["plannedMatches"] as? Number)?.toInt() ?: 6).coerceIn(1, 20),
            lobbyAccentKey = (data["lobbyAccentKey"] as? String)?.takeIf { it.isNotBlank() } ?: "AUTO",
            overallStanding = (data["overallStanding"] as? Number)?.toInt()?.coerceIn(1, 12),
            createdAt = (data["clientCreatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            updatedAt = (data["clientUpdatedAt"] as? Number)?.toLong() ?: serverUpdatedMillis,
            matches = decodedMatches
        )
    }

    fun clearStatusOnSignOut() {
        _status.value = CloudSyncStatus()
    }
}
