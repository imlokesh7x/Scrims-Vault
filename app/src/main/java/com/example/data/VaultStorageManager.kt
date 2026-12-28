package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class VaultStorageManager(private val context: Context) {

    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val lobbyAdapter = moshi.adapter(ScrimLobby::class.java)
    private val settingsAdapter = moshi.adapter(AppSettings::class.java)
    private val backupAdapter = moshi.adapter(BackupPayload::class.java)

    private val internalRootDir: File
        get() = File(context.filesDir, "scrimvault_cache").apply { mkdirs() }

    private val internalLogosDir: File
        get() = File(internalRootDir, "branding").apply { mkdirs() }

    private val internalShareDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    fun toJson(lobby: ScrimLobby): String = lobbyAdapter.toJson(lobby)

    fun lobbyFromJson(json: String): ScrimLobby? = runCatching { lobbyAdapter.fromJson(json) }.getOrNull()

    fun settingsToJson(settings: AppSettings): String = settingsAdapter.toJson(settings)

    fun settingsFromJson(json: String): AppSettings? = runCatching { settingsAdapter.fromJson(json) }.getOrNull()

    /**
     * Compresses an image picked via Photo Picker into WebP (max 1280px wide, ~75% quality)
     * and stores both in internal mirror cache and persistent Documents/ScrimVault_FF/.
     */
    suspend fun compressAndSaveScreenshot(
        sourceUri: Uri,
        lobby: ScrimLobby,
        matchNumber: Int,
        storageTreeUri: String?
    ): Pair<String, String>? = withContext(Dispatchers.IO) {
        val rawBytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
            ?: return@withContext null
        val compressed = compressImageBytes(rawBytes, maxWidth = 1280, quality = 75) ?: return@withContext null
        val fileName = "match_${matchNumber}_${System.currentTimeMillis() % 10000}.webp"
        val relativeDir = ScoringAndAnalytics.relativeLobbyPath(lobby)
        val localFile = File(File(internalRootDir, relativeDir).apply { mkdirs() }, fileName)
        FileOutputStream(localFile).use { it.write(compressed) }
        writeBinaryToPersistentVault(
            relativeDir = relativeDir,
            fileName = fileName,
            mimeType = "image/webp",
            bytes = compressed,
            storageTreeUri = storageTreeUri
        )
        fileName to localFile.absolutePath
    }

    suspend fun rotateOrCropLocalScreenshot(
        localPath: String,
        lobby: ScrimLobby,
        fileName: String,
        rotateDegrees: Float = 0f,
        cropCenter16x9: Boolean = false,
        storageTreeUri: String?
    ): String? = withContext(Dispatchers.IO) {
        val file = File(localPath)
        if (!file.exists()) return@withContext null
        val original = BitmapFactory.decodeFile(file.absolutePath) ?: return@withContext null
        var working = original
        if (rotateDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotateDegrees) }
            working = Bitmap.createBitmap(working, 0, 0, working.width, working.height, matrix, true)
        }
        if (cropCenter16x9) {
            val targetRatio = 16f / 9f
            val currentRatio = working.width.toFloat() / working.height.toFloat()
            working = if (currentRatio > targetRatio) {
                val newW = (working.height * targetRatio).toInt().coerceAtLeast(1)
                val x = ((working.width - newW) / 2).coerceAtLeast(0)
                Bitmap.createBitmap(working, x, 0, newW, working.height)
            } else {
                val newH = (working.width / targetRatio).toInt().coerceAtLeast(1)
                val y = ((working.height - newH) / 2).coerceAtLeast(0)
                Bitmap.createBitmap(working, 0, y, working.width, newH)
            }
        }
        val out = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        working.compress(format, 75, out)
        val bytes = out.toByteArray()
        FileOutputStream(file).use { it.write(bytes) }
        if (working !== original) working.recycle()
        original.recycle()

        val relativeDir = ScoringAndAnalytics.relativeLobbyPath(lobby)
        writeBinaryToPersistentVault(relativeDir, fileName, "image/webp", bytes, storageTreeUri)
        file.absolutePath
    }

    suspend fun saveTeamLogo(sourceUri: Uri, storageTreeUri: String?): String? = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() } ?: return@withContext null
        val compressed = compressImageBytes(raw, maxWidth = 512, quality = 82) ?: return@withContext null
        val logoFile = File(internalLogosDir, "team_logo.webp")
        FileOutputStream(logoFile).use { it.write(compressed) }
        writeBinaryToPersistentVault("Backups", "team_logo.webp", "image/webp", compressed, storageTreeUri)
        logoFile.absolutePath
    }

    suspend fun persistLobby(
        lobby: ScrimLobby,
        settings: AppSettings
    ): Long = withContext(Dispatchers.IO) {
        val relativeDir = ScoringAndAnalytics.relativeLobbyPath(lobby)
        val json = toJson(lobby)
        val localDir = File(internalRootDir, relativeDir).apply { mkdirs() }
        File(localDir, "lobby_data.json").writeText(json)

        writeBinaryToPersistentVault(
            relativeDir = relativeDir,
            fileName = "lobby_data.json",
            mimeType = "application/json",
            bytes = json.toByteArray(Charsets.UTF_8),
            storageTreeUri = settings.storageTreeUri
        )
        System.currentTimeMillis()
    }

    suspend fun deleteLobbyFolder(lobby: ScrimLobby) = withContext(Dispatchers.IO) {
        val relativeDir = ScoringAndAnalytics.relativeLobbyPath(lobby)
        File(internalRootDir, relativeDir).deleteRecursively()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val targetPrefix = "Documents/FF_Scrim_Log/$relativeDir"
                val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                context.contentResolver.delete(
                    uri,
                    "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                    arrayOf("$targetPrefix%")
                )
            }
        }
    }

    suspend fun syncMasterIndexAndSettings(
        lobbies: List<ScrimLobby>,
        settings: AppSettings
    ): Long = withContext(Dispatchers.IO) {
        val payload = BackupPayload(
            version = 1,
            exportedAt = System.currentTimeMillis(),
            settings = settings,
            lobbies = lobbies
        )
        val json = backupAdapter.toJson(payload)
        val settingsJson = settingsToJson(settings)
        val backupsDir = File(internalRootDir, "Backups").apply { mkdirs() }
        File(backupsDir, "master_index.json").writeText(json)
        File(backupsDir, "settings.json").writeText(settingsJson)

        writeBinaryToPersistentVault(
            relativeDir = "Backups",
            fileName = "master_index.json",
            mimeType = "application/json",
            bytes = json.toByteArray(Charsets.UTF_8),
            storageTreeUri = settings.storageTreeUri
        )
        writeBinaryToPersistentVault(
            relativeDir = "Backups",
            fileName = "settings.json",
            mimeType = "application/json",
            bytes = settingsJson.toByteArray(Charsets.UTF_8),
            storageTreeUri = settings.storageTreeUri
        )
        System.currentTimeMillis()
    }

    suspend fun computeStorageHealth(settings: AppSettings): StorageHealth = withContext(Dispatchers.IO) {
        var bytes = 0L
        var files = 0
        internalRootDir.walkTopDown().filter { it.isFile }.forEach {
            bytes += it.length()
            files++
        }
        StorageHealth(
            displayPath = settings.storageDisplayPath,
            totalBytesUsed = bytes,
            totalFilesCount = files,
            lastAutoSaveMillis = settings.lastAutoSaveMillis,
            safConnected = !settings.storageTreeUri.isNullOrBlank(),
            statusMessage = if (!settings.storageTreeUri.isNullOrBlank()) {
                "Synced via SAF Folder + Documents/FF_Scrim_Log"
            } else {
                "Synced to Documents/FF_Scrim_Log (MediaStore)"
            }
        )
    }

    /**
     * Scans Documents/FF_Scrim_Log (plus legacy Documents/ScrimVault_FF for zero-loss migration)
     * to seamlessly restore lobbies, matches, screenshots, and settings after a fresh reinstall.
     */
    suspend fun restoreFromDeviceStorage(
        storageTreeUri: String?
    ): Pair<BackupPayload?, RestoreSummary> = withContext(Dispatchers.IO) {
        val recoveredLobbies = linkedMapOf<String, ScrimLobby>()
        var recoveredSettings: AppSettings? = null
        var screenshotsRecovered = 0
        var sourceLabel = "Documents/FF_Scrim_Log"

        // 1. Check MediaStore Documents/FF_Scrim_Log/ and legacy Documents/ScrimVault_FF/
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val projection = arrayOf(
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.DISPLAY_NAME,
                    MediaStore.Files.FileColumns.RELATIVE_PATH
                )
                context.contentResolver.query(
                    collection,
                    projection,
                    "${MediaStore.Files.FileColumns.RELATIVE_PATH} LIKE ? OR ${MediaStore.Files.FileColumns.RELATIVE_PATH} LIKE ?",
                    arrayOf("Documents/FF_Scrim_Log/%", "Documents/ScrimVault_FF/%"),
                    null
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val relCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.RELATIVE_PATH)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: continue
                        val relPath = cursor.getString(relCol) ?: ""
                        val itemUri = Uri.withAppendedPath(collection, id.toString())
                        when {
                            name == "master_index.json" -> {
                                context.contentResolver.openInputStream(itemUri)?.use { stream ->
                                    val payload = runCatching {
                                        backupAdapter.fromJson(stream.bufferedReader().readText())
                                    }.getOrNull()
                                    if (payload != null) {
                                        payload.lobbies.forEach { recoveredLobbies[it.id] = it }
                                        if (recoveredSettings == null) recoveredSettings = payload.settings
                                    }
                                }
                            }
                            name == "lobby_data.json" -> {
                                context.contentResolver.openInputStream(itemUri)?.use { stream ->
                                    val lobby = lobbyFromJson(stream.bufferedReader().readText())
                                    if (lobby != null) recoveredLobbies[lobby.id] = lobby
                                }
                            }
                            name == "settings.json" -> {
                                context.contentResolver.openInputStream(itemUri)?.use { stream ->
                                    recoveredSettings = settingsFromJson(stream.bufferedReader().readText())
                                }
                            }
                            name.endsWith(".webp") || name.endsWith(".jpg") || name.endsWith(".png") -> {
                                val subDir = relPath
                                    .removePrefix("Documents/FF_Scrim_Log/")
                                    .removePrefix("Documents/ScrimVault_FF/")
                                    .trim('/')
                                val dest = File(File(internalRootDir, subDir).apply { mkdirs() }, name)
                                context.contentResolver.openInputStream(itemUri)?.use { input ->
                                    FileOutputStream(dest).use { output -> input.copyTo(output) }
                                }
                                screenshotsRecovered++
                            }
                        }
                    }
                }
            }
        }

        // 2. Also scan SAF Tree URI if user granted one
        if (!storageTreeUri.isNullOrBlank()) {
            sourceLabel = "Selected Vault Folder + Documents"
            runCatching {
                val treeUri = Uri.parse(storageTreeUri)
                val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
                scanSafFolder(treeUri, rootDocId, "", recoveredLobbies) { s ->
                    if (recoveredSettings == null) recoveredSettings = s
                }.let { screenshotsRecovered += it }
            }
        }

        // 3. Legacy direct Documents scan if nothing found yet (Android 9 or older)
        if (recoveredLobbies.isEmpty()) {
            val legacyDir = listOf("FF_Scrim_Log", "ScrimVault_FF")
                .map { File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), it) }
                .firstOrNull { it.exists() }
                ?: File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "FF_Scrim_Log")
            if (legacyDir.exists()) {
                legacyDir.walkTopDown().filter { it.isFile }.forEach { f ->
                    when (f.name) {
                        "master_index.json" -> {
                            runCatching { backupAdapter.fromJson(f.readText()) }.getOrNull()?.let { p ->
                                p.lobbies.forEach { recoveredLobbies[it.id] = it }
                                if (recoveredSettings == null) recoveredSettings = p.settings
                            }
                        }
                        "lobby_data.json" -> lobbyFromJson(f.readText())?.let { recoveredLobbies[it.id] = it }
                        "settings.json" -> if (recoveredSettings == null) recoveredSettings = settingsFromJson(f.readText())
                    }
                }
            }
        }

        // Re-link local screenshot paths inside recovered lobbies
        val linkedLobbies = recoveredLobbies.values.map { lobby ->
            val relDir = ScoringAndAnalytics.relativeLobbyPath(lobby)
            lobby.copy(
                matches = lobby.matches.map { m ->
                    val localCandidate = m.screenshotFileName?.let { File(File(internalRootDir, relDir), it) }
                    if (localCandidate != null && localCandidate.exists()) {
                        m.copy(screenshotLocalPath = localCandidate.absolutePath)
                    } else {
                        m
                    }
                }
            )
        }

        val payload = if (linkedLobbies.isNotEmpty() || recoveredSettings != null) {
            BackupPayload(
                version = 1,
                exportedAt = System.currentTimeMillis(),
                settings = recoveredSettings ?: AppSettings(),
                lobbies = linkedLobbies
            )
        } else null

        payload to RestoreSummary(
            lobbiesRecovered = linkedLobbies.size,
            matchesRecovered = linkedLobbies.sumOf { it.matches.size },
            screenshotsRecovered = screenshotsRecovered,
            sourceLabel = sourceLabel
        )
    }

    private fun scanSafFolder(
        treeUri: Uri,
        docId: String,
        relPath: String,
        outLobbies: MutableMap<String, ScrimLobby>,
        onSettings: (AppSettings) -> Unit
    ): Int {
        var imgCount = 0
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val childId = cursor.getString(0) ?: continue
                val name = cursor.getString(1) ?: continue
                val mime = cursor.getString(2) ?: ""
                val childDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    val nextRel = if (relPath.isEmpty()) name else "$relPath/$name"
                    imgCount += scanSafFolder(treeUri, childId, nextRel, outLobbies, onSettings)
                } else {
                    when {
                        name == "master_index.json" -> {
                            context.contentResolver.openInputStream(childDocUri)?.use { stream ->
                                runCatching { backupAdapter.fromJson(stream.bufferedReader().readText()) }
                                    .getOrNull()?.let { p ->
                                        p.lobbies.forEach { outLobbies[it.id] = it }
                                        onSettings(p.settings)
                                    }
                            }
                        }
                        name == "lobby_data.json" -> {
                            context.contentResolver.openInputStream(childDocUri)?.use { stream ->
                                lobbyFromJson(stream.bufferedReader().readText())?.let { outLobbies[it.id] = it }
                            }
                        }
                        name == "settings.json" -> {
                            context.contentResolver.openInputStream(childDocUri)?.use { stream ->
                                settingsFromJson(stream.bufferedReader().readText())?.let(onSettings)
                            }
                        }
                        name.endsWith(".webp") || name.endsWith(".png") || name.endsWith(".jpg") -> {
                            val dest = File(File(internalRootDir, relPath).apply { mkdirs() }, name)
                            context.contentResolver.openInputStream(childDocUri)?.use { input ->
                                FileOutputStream(dest).use { out -> input.copyTo(out) }
                            }
                            imgCount++
                        }
                    }
                }
            }
        }
        return imgCount
    }

    suspend fun exportBackupJson(
        lobbies: List<ScrimLobby>,
        settings: AppSettings
    ): File = withContext(Dispatchers.IO) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val fileName = "FF_Scrim_Log_Backup_$stamp.json"
        val json = backupAdapter.toJson(BackupPayload(1, System.currentTimeMillis(), settings, lobbies))
        val outFile = File(internalShareDir, fileName)
        outFile.writeText(json)
        writeBinaryToPersistentVault("Backups", fileName, "application/json", json.toByteArray(), settings.storageTreeUri)
        outFile
    }

    suspend fun exportBackupZip(
        lobbies: List<ScrimLobby>,
        settings: AppSettings
    ): File = withContext(Dispatchers.IO) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())
        val fileName = "FF_Scrim_Log_Backup_$stamp.zip"
        val zipFile = File(internalShareDir, fileName)
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            val payloadJson = backupAdapter.toJson(BackupPayload(1, System.currentTimeMillis(), settings, lobbies))
            zos.putNextEntry(ZipEntry("Backups/master_index.json"))
            zos.write(payloadJson.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            lobbies.forEach { lobby ->
                val relDir = ScoringAndAnalytics.relativeLobbyPath(lobby)
                zos.putNextEntry(ZipEntry("$relDir/lobby_data.json"))
                zos.write(toJson(lobby).toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                lobby.matches.forEach { match ->
                    val path = match.screenshotLocalPath
                    val fName = match.screenshotFileName
                    if (path != null && fName != null) {
                        val imgFile = File(path)
                        if (imgFile.exists()) {
                            zos.putNextEntry(ZipEntry("$relDir/$fName"))
                            imgFile.inputStream().use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                }
            }
        }
        writeBinaryToPersistentVault("Backups", fileName, "application/zip", zipFile.readBytes(), settings.storageTreeUri)
        zipFile
    }

    suspend fun importBackupFromUri(uri: Uri): BackupPayload? = withContext(Dispatchers.IO) {
        val mime = context.contentResolver.getType(uri) ?: ""
        val name = uri.lastPathSegment ?: ""
        context.contentResolver.openInputStream(uri)?.use { stream ->
            when {
                mime.contains("spreadsheetml") || name.endsWith(".xlsx", ignoreCase = true) -> {
                    importFromXlsxStream(stream)
                }
                mime.contains("zip") || name.endsWith(".zip", ignoreCase = true) -> {
                    importFromZipStream(stream)
                }
                else -> {
                    val text = stream.bufferedReader().readText()
                    runCatching { backupAdapter.fromJson(text) }.getOrNull()
                        ?: lobbyFromJson(text)?.let { BackupPayload(1, System.currentTimeMillis(), AppSettings(), listOf(it)) }
                }
            }
        }
    }

    private fun importFromXlsxStream(stream: InputStream): BackupPayload? {
        var sheet3Xml: String? = null
        var sharedStringsXml: String? = null
        runCatching {
            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    when (entry.name) {
                        "xl/worksheets/sheet3.xml" -> sheet3Xml = String(zis.readBytes(), Charsets.UTF_8)
                        "xl/sharedStrings.xml" -> sharedStringsXml = String(zis.readBytes(), Charsets.UTF_8)
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
        val xml = sheet3Xml ?: return null
        val sharedStrings = mutableListOf<String>()
        sharedStringsXml?.let { ss ->
            val tRegex = Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
            tRegex.findAll(ss).forEach { m ->
                sharedStrings.add(unescapeXml(m.groupValues[1]))
            }
        }

        val rowRegex = Regex("<row[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL)
        val cellRegex = Regex("<c\\b([^>]*)>(.*?)</c>", RegexOption.DOT_MATCHES_ALL)
        val inlineRegex = Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
        val valRegex = Regex("<v>(.*?)</v>", RegexOption.DOT_MATCHES_ALL)

        val rows = rowRegex.findAll(xml).map { rMatch ->
            cellRegex.findAll(rMatch.groupValues[1]).map { cMatch ->
                val attrs = cMatch.groupValues[1]
                val body = cMatch.groupValues[2]
                when {
                    attrs.contains("t=\"inlineStr\"") -> unescapeXml(inlineRegex.find(body)?.groupValues?.get(1).orEmpty())
                    attrs.contains("t=\"s\"") -> {
                        val idx = valRegex.find(body)?.groupValues?.get(1)?.toIntOrNull() ?: -1
                        sharedStrings.getOrNull(idx).orEmpty()
                    }
                    else -> unescapeXml(valRegex.find(body)?.groupValues?.get(1).orEmpty())
                }
            }.toList()
        }.toList()

        if (rows.size < 2) return null
        val grouped = linkedMapOf<String, MutableList<ScrimMatch>>()
        val meta = linkedMapOf<String, Triple<String, String, String>>()
        rows.drop(1).forEach { cols ->
            if (cols.size < 8) return@forEach
            val dateIso = cols.getOrNull(0)?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: return@forEach
            val lobbyName = cols.getOrNull(1).orEmpty().ifBlank { "Imported Lobby" }
            val teamName = cols.getOrNull(2).orEmpty().ifBlank { "My Squad" }
            val matchNo = cols.getOrNull(3)?.toDoubleOrNull()?.toInt() ?: 1
            val mapName = cols.getOrNull(4).orEmpty().ifBlank { "Bermuda" }
            val rank = cols.getOrNull(5)?.toDoubleOrNull()?.toInt()?.coerceIn(1, 12) ?: 12
            val kills = cols.getOrNull(6)?.toDoubleOrNull()?.toInt()?.coerceAtLeast(0) ?: 0
            val placePts = cols.getOrNull(7)?.toDoubleOrNull()?.toInt() ?: 0
            val killPts = cols.getOrNull(8)?.toDoubleOrNull()?.toInt() ?: kills
            val totalPts = cols.getOrNull(9)?.toDoubleOrNull()?.toInt() ?: (placePts + killPts)
            val notes = cols.getOrNull(10).orEmpty()
            val key = "$dateIso|$lobbyName|$teamName"
            val lobbyId = java.util.UUID.nameUUIDFromBytes(key.toByteArray()).toString()
            meta.putIfAbsent(lobbyId, Triple(dateIso, lobbyName, teamName))
            grouped.getOrPut(lobbyId) { mutableListOf() }.add(
                ScrimMatch(
                    lobbyId = lobbyId,
                    matchNumber = matchNo,
                    mapName = mapName,
                    rank = rank,
                    kills = kills,
                    placementPoints = placePts,
                    killPoints = killPts,
                    totalPoints = totalPts,
                    notes = notes
                )
            )
        }
        if (grouped.isEmpty()) return null
        val importedLobbies = grouped.map { (id, matches) ->
            val (dateIso, lobbyName, teamName) = meta[id]!!
            ScrimLobby(
                id = id,
                dateIso = dateIso,
                lobbyName = lobbyName,
                teamName = teamName,
                matches = matches.sortedBy { it.matchNumber }
            )
        }
        return BackupPayload(1, System.currentTimeMillis(), AppSettings(), importedLobbies)
    }

    private fun unescapeXml(raw: String): String = raw
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

    private fun importFromZipStream(stream: InputStream): BackupPayload? {
        var masterPayload: BackupPayload? = null
        val fallbackLobbies = mutableListOf<ScrimLobby>()
        ZipInputStream(stream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val safeName = entry.name.replace("..", "")
                    val bytes = zis.readBytes()
                    when {
                        safeName.endsWith("master_index.json") -> {
                            masterPayload = runCatching { backupAdapter.fromJson(String(bytes, Charsets.UTF_8)) }.getOrNull()
                        }
                        safeName.endsWith("lobby_data.json") -> {
                            lobbyFromJson(String(bytes, Charsets.UTF_8))?.let { fallbackLobbies.add(it) }
                        }
                        safeName.endsWith(".webp") || safeName.endsWith(".jpg") || safeName.endsWith(".png") -> {
                            val outFile = File(internalRootDir, safeName)
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { it.write(bytes) }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val base = masterPayload ?: if (fallbackLobbies.isNotEmpty()) {
            BackupPayload(1, System.currentTimeMillis(), AppSettings(), fallbackLobbies)
        } else null
        return base?.copy(
            lobbies = base.lobbies.map { lobby ->
                val relDir = ScoringAndAnalytics.relativeLobbyPath(lobby)
                lobby.copy(
                    matches = lobby.matches.map { m ->
                        val local = m.screenshotFileName?.let { File(File(internalRootDir, relDir), it) }
                        if (local != null && local.exists()) m.copy(screenshotLocalPath = local.absolutePath) else m
                    }
                )
            }
        )
    }

    suspend fun exportCsv(lobbies: List<ScrimLobby>, label: String, settings: AppSettings): File = withContext(Dispatchers.IO) {
        val safeLabel = ScoringAndAnalytics.sanitizeFolderName(label)
        val fileName = "FF_Scrim_Log_${safeLabel}.csv"
        val csvFile = File(internalShareDir, fileName)
        val sb = StringBuilder()
        sb.appendLine("Date,Lobby,TeamName,Players,Organizer,Slot,Time,Standing,MatchNo,Map,Rank,Kills,PlacementPts,KillPts,TotalPts,Notes")
        fun esc(s: String): String = "\"${s.replace("\"", "\"\"")}\""
        lobbies.sortedByDescending { it.dateIso }.forEach { lobby ->
            val players = lobby.playerNames.joinToString(" | ")
            if (lobby.matches.isEmpty()) {
                sb.appendLine(
                    listOf(
                        lobby.dateIso, esc(lobby.lobbyName), esc(lobby.teamName), esc(players),
                        esc(lobby.organizer), esc(lobby.slotNumber), esc(lobby.timeLabel), lobby.overallStanding ?: "",
                        "", "", "", "", "", "", "", ""
                    ).joinToString(",")
                )
            } else {
                lobby.matches.sortedBy { it.matchNumber }.forEach { m ->
                    sb.appendLine(
                        listOf(
                            lobby.dateIso, esc(lobby.lobbyName), esc(lobby.teamName), esc(players),
                            esc(lobby.organizer), esc(lobby.slotNumber), esc(lobby.timeLabel), lobby.overallStanding ?: "",
                            m.matchNumber, esc(m.mapName), m.rank, m.kills,
                            m.placementPoints, m.killPoints, m.totalPoints, esc(m.notes)
                        ).joinToString(",")
                    )
                }
            }
        }
        val content = sb.toString()
        csvFile.writeText(content)
        writeBinaryToPersistentVault("Backups", fileName, "text/csv", content.toByteArray(Charsets.UTF_8), settings.storageTreeUri)
        csvFile
    }

    suspend fun clearExportCache(): Long = withContext(Dispatchers.IO) {
        var bytesFreed = 0L
        listOf(internalShareDir, File(context.cacheDir, "exports")).forEach { dir ->
            if (dir.exists()) {
                dir.walkBottomUp().forEach { file ->
                    if (file.isFile) {
                        bytesFreed += file.length()
                        runCatching { file.delete() }
                    }
                }
            }
        }
        bytesFreed
    }

    private fun compressImageBytes(rawBytes: ByteArray, maxWidth: Int, quality: Int): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > maxWidth * 2) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null

        val scaled = if (decoded.width > maxWidth) {
            val ratio = maxWidth.toFloat() / decoded.width.toFloat()
            val newH = (decoded.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, maxWidth, newH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else decoded

        val out = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        scaled.compress(format, quality, out)
        scaled.recycle()
        return out.toByteArray()
    }

    private fun writeBinaryToPersistentVault(
        relativeDir: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        storageTreeUri: String?
    ) {
        // 1. Always write cleanly into Documents/FF_Scrim_Log/... using zero-permission MediaStore (API 29+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val fullRelPath = "Documents/FF_Scrim_Log/$relativeDir/"
                val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val existingUri = findMediaStoreFile(collection, fullRelPath, fileName)
                val targetUri = existingUri ?: run {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, fullRelPath)
                    }
                    context.contentResolver.insert(collection, values)
                }
                if (targetUri != null) {
                    context.contentResolver.openOutputStream(targetUri, "wt")?.use { it.write(bytes) }
                }
            }
        } else {
            runCatching {
                val targetDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                    "FF_Scrim_Log/$relativeDir"
                ).apply { mkdirs() }
                FileOutputStream(File(targetDir, fileName)).use { it.write(bytes) }
            }
        }

        // 2. Also mirror to SAF folder if user selected a custom directory
        if (!storageTreeUri.isNullOrBlank()) {
            runCatching {
                val treeUri = Uri.parse(storageTreeUri)
                var parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
                relativeDir.split("/").filter { it.isNotBlank() }.forEach { segment ->
                    parentDocId = findOrCreateSafChild(
                        treeUri,
                        parentDocId,
                        segment,
                        DocumentsContract.Document.MIME_TYPE_DIR
                    ) ?: return
                }
                val fileDocId = findOrCreateSafChild(treeUri, parentDocId, fileName, mimeType) ?: return
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, fileDocId)
                context.contentResolver.openOutputStream(docUri, "wt")?.use { it.write(bytes) }
            }
        }
    }

    private fun findMediaStoreFile(collection: Uri, relPath: String, fileName: String): Uri? {
        return context.contentResolver.query(
            collection,
            arrayOf(MediaStore.Files.FileColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
            arrayOf(relPath, fileName),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                Uri.withAppendedPath(collection, cursor.getLong(0).toString())
            } else null
        }
    }

    private fun findOrCreateSafChild(
        treeUri: Uri,
        parentDocId: String,
        displayName: String,
        mimeType: String
    ): String? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        context.contentResolver.query(
            childrenUri,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == displayName) return cursor.getString(0)
            }
        }
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
        val createdUri = DocumentsContract.createDocument(context.contentResolver, parentUri, mimeType, displayName)
        return createdUri?.let { DocumentsContract.getDocumentId(it) }
    }
}
