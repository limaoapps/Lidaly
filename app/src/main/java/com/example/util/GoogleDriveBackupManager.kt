package com.example.util

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class DriveBackupInfo(
    val fileId: String,
    val fileName: String,
    val modifiedTimeIso: String,
    val sizeBytes: Long,
)

data class DriveBackupResult(
    val sizeBytes: Long,
    val filesCount: Int,
    val timestampMillis: Long,
)

data class DriveRestoreResult(
    val restoredFilesCount: Int,
    val backupModifiedIso: String,
    val backupOwnerEmail: String,
)

sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome
    data class NeedsResolution(val intentSender: IntentSender) : DriveAuthOutcome
    data class Error(val message: String) : DriveAuthOutcome
}

object GoogleDriveBackupManager {
    const val DRIVE_APP_DATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    const val BACKUP_FILE_NAME = "lidaly_backup.zip"
    private const val MANIFEST_NAME = "manifest.json"
    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"

    val MEDIA_DIRS = listOf(
        "os_photos",
        "quote_requests",
        "receipts",
        "signatures",
        "logos",
        "client_photos",
    )

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    suspend fun authorize(context: Context): DriveAuthOutcome {
        return runCatching {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_APP_DATA_SCOPE)))
                .build()
            val result = Identity.getAuthorizationClient(context)
                .authorize(request)
                .awaitResult()
            when {
                result.hasResolution() && result.pendingIntent != null ->
                    DriveAuthOutcome.NeedsResolution(result.pendingIntent!!.intentSender)
                !result.accessToken.isNullOrBlank() ->
                    DriveAuthOutcome.Authorized(result.accessToken!!)
                else ->
                    DriveAuthOutcome.Error("Não foi possível obter permissão do Google Drive.")
            }
        }.getOrElse { e ->
            DriveAuthOutcome.Error(e.localizedMessage ?: "Erro ao conectar ao Google Drive.")
        }
    }

    fun authorizeResultFromIntent(context: Context, data: Intent?): DriveAuthOutcome {
        return runCatching {
            if (data == null) {
                return DriveAuthOutcome.Error("Autorização do Google Drive cancelada.")
            }
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                DriveAuthOutcome.Authorized(token)
            } else {
                DriveAuthOutcome.Error("Permissão do Google Drive não concedida.")
            }
        }.getOrElse { e ->
            DriveAuthOutcome.Error(e.localizedMessage ?: "Falha ao concluir autorização do Google Drive.")
        }
    }

    suspend fun clearToken(context: Context, token: String) {
        if (token.isBlank()) return
        withContext(Dispatchers.IO) {
            runCatching {
                GoogleAuthUtil.clearToken(context, token)
            }
        }
    }

    fun hasLocalMediaFiles(context: Context): Boolean {
        val baseDir = context.filesDir
        return MEDIA_DIRS.any { dirName ->
            val dir = File(baseDir, dirName)
            dir.exists() && dir.isDirectory && dir.walkTopDown().any { it.isFile }
        }
    }

    fun calculateLocalMediaSizeBytes(context: Context): Long {
        val baseDir = context.filesDir
        return MEDIA_DIRS.sumOf { dirName ->
            val dir = File(baseDir, dirName)
            if (dir.exists() && dir.isDirectory) {
                dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            } else 0L
        }
    }

    fun countLocalMediaFiles(context: Context): Int {
        val baseDir = context.filesDir
        return MEDIA_DIRS.sumOf { dirName ->
            val dir = File(baseDir, dirName)
            if (dir.exists() && dir.isDirectory) {
                dir.walkTopDown().count { it.isFile }
            } else 0
        }
    }

    fun createLocalBackupZip(context: Context, userEmail: String): Pair<File, Int> {
        val baseDir = context.filesDir
        val zipFile = File(context.cacheDir, "lidaly_backup_tmp.zip")
        if (zipFile.exists()) zipFile.delete()

        val now = System.currentTimeMillis()
        var filesCount = 0

        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
            val buffer = ByteArray(8192)
            MEDIA_DIRS.forEach { dirName ->
                val dir = File(baseDir, dirName)
                if (!dir.exists() || !dir.isDirectory) return@forEach
                dir.walkTopDown()
                    .filter { it.isFile }
                    .forEach { file ->
                        val relPath = file.relativeTo(baseDir).path.replace(File.separatorChar, '/')
                        val entry = ZipEntry(relPath)
                        zos.putNextEntry(entry)
                        BufferedInputStream(FileInputStream(file)).use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                zos.write(buffer, 0, read)
                            }
                        }
                        zos.closeEntry()
                        filesCount++
                    }
            }

            val manifest = JSONObject().apply {
                put("version", 1)
                put("app", "Lidaly")
                put("ownerEmail", userEmail.trim())
                put("createdAtMillis", now)
                put("filesCount", filesCount)
            }
            zos.putNextEntry(ZipEntry(MANIFEST_NAME))
            zos.write(manifest.toString().toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return zipFile to filesCount
    }

    suspend fun findExistingBackup(accessToken: String): Result<DriveBackupInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "$DRIVE_FILES_URL?spaces=appDataFolder&pageSize=10" +
                    "&q=name%3D'$BACKUP_FILE_NAME'%20and%20trashed%3Dfalse" +
                    "&fields=files(id,name,modifiedTime,size)"
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw DriveHttpException(resp.code, parseDriveErrorMessage(resp.code, bodyStr))
                    }
                    val files = JSONObject(bodyStr).optJSONArray("files") ?: return@use null
                    if (files.length() == 0) return@use null
                    val f = files.getJSONObject(0)
                    DriveBackupInfo(
                        fileId = f.optString("id"),
                        fileName = f.optString("name", BACKUP_FILE_NAME),
                        modifiedTimeIso = f.optString("modifiedTime"),
                        sizeBytes = f.optString("size").toLongOrNull() ?: 0L,
                    )
                }
            }
        }

    suspend fun uploadBackup(
        context: Context,
        accessToken: String,
        userEmail: String,
    ): Result<DriveBackupResult> = withContext(Dispatchers.IO) {
        var tmpZip: File? = null
        try {
            val (zipFile, filesCount) = createLocalBackupZip(context, userEmail)
            tmpZip = zipFile
            val sizeBytes = zipFile.length()

            val existing = findExistingBackup(accessToken).getOrThrow()
            val metadataJson = if (existing == null) {
                JSONObject().apply {
                    put("name", BACKUP_FILE_NAME)
                    put("parents", org.json.JSONArray().put("appDataFolder"))
                    put("mimeType", "application/zip")
                }
            } else {
                JSONObject().apply {
                    put("name", BACKUP_FILE_NAME)
                    put("mimeType", "application/zip")
                }
            }

            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(
                    metadataJson.toString()
                        .toRequestBody("application/json; charset=UTF-8".toMediaType())
                )
                .addPart(
                    zipFile.asRequestBody("application/zip".toMediaType())
                )
                .build()

            val uploadReq = if (existing == null) {
                Request.Builder()
                    .url("$DRIVE_UPLOAD_URL?uploadType=multipart&fields=id,name,modifiedTime,size")
                    .header("Authorization", "Bearer $accessToken")
                    .post(multipartBody)
                    .build()
            } else {
                Request.Builder()
                    .url("$DRIVE_UPLOAD_URL/${existing.fileId}?uploadType=multipart&fields=id,name,modifiedTime,size")
                    .header("Authorization", "Bearer $accessToken")
                    .patch(multipartBody)
                    .build()
            }

            httpClient.newCall(uploadReq).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw DriveHttpException(resp.code, parseDriveErrorMessage(resp.code, bodyStr))
                }
            }

            Result.success(
                DriveBackupResult(
                    sizeBytes = sizeBytes,
                    filesCount = filesCount,
                    timestampMillis = System.currentTimeMillis(),
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tmpZip?.takeIf { it.exists() }?.delete()
        }
    }

    suspend fun restoreBackup(
        context: Context,
        accessToken: String,
    ): Result<DriveRestoreResult> = withContext(Dispatchers.IO) {
        var tmpZip: File? = null
        try {
            val backupInfo = findExistingBackup(accessToken).getOrThrow()
                ?: return@withContext Result.failure(
                    IllegalStateException("Nenhum backup encontrado no Google Drive desta conta.")
                )

            val downloadReq = Request.Builder()
                .url("$DRIVE_FILES_URL/${backupInfo.fileId}?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            tmpZip = File(context.cacheDir, "lidaly_restore_tmp.zip")
            if (tmpZip.exists()) tmpZip.delete()

            httpClient.newCall(downloadReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val bodyStr = resp.body?.string().orEmpty()
                    throw DriveHttpException(resp.code, parseDriveErrorMessage(resp.code, bodyStr))
                }
                val bodyStream = resp.body?.byteStream()
                    ?: throw IllegalStateException("Resposta vazia ao baixar backup do Google Drive.")
                BufferedOutputStream(FileOutputStream(tmpZip)).use { out ->
                    bodyStream.copyTo(out)
                }
            }

            val baseDir = context.filesDir.canonicalFile
            val basePrefix = baseDir.path + File.separator
            var restoredCount = 0
            var ownerEmail = ""

            ZipInputStream(BufferedInputStream(FileInputStream(tmpZip))).use { zis ->
                val buffer = ByteArray(8192)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val rawName = entry.name.replace('\\', '/').trimStart('/')
                    if (entry.isDirectory || rawName.isBlank() || rawName.contains("..")) {
                        zis.closeEntry()
                        continue
                    }

                    if (rawName == MANIFEST_NAME) {
                        val manifestBytes = zis.readBytes()
                        runCatching {
                            ownerEmail = JSONObject(String(manifestBytes, Charsets.UTF_8))
                                .optString("ownerEmail")
                        }
                        zis.closeEntry()
                        continue
                    }

                    val topDir = rawName.substringBefore('/', missingDelimiterValue = "")
                    if (topDir !in MEDIA_DIRS) {
                        zis.closeEntry()
                        continue
                    }

                    val targetFile = File(baseDir, rawName).canonicalFile
                    if (!targetFile.path.startsWith(basePrefix)) {
                        zis.closeEntry()
                        throw SecurityException("Caminho inválido encontrado no arquivo de backup.")
                    }

                    targetFile.parentFile?.mkdirs()
                    BufferedOutputStream(FileOutputStream(targetFile)).use { out ->
                        while (true) {
                            val read = zis.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                        }
                    }
                    restoredCount++
                    zis.closeEntry()
                }
            }

            Result.success(
                DriveRestoreResult(
                    restoredFilesCount = restoredCount,
                    backupModifiedIso = backupInfo.modifiedTimeIso,
                    backupOwnerEmail = ownerEmail,
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tmpZip?.takeIf { it.exists() }?.delete()
        }
    }

    private fun parseDriveErrorMessage(code: Int, body: String): String {
        return when (code) {
            401 -> "Sessão do Google Drive expirada. Tente novamente."
            403 -> {
                if (body.contains("accessNotConfigured", ignoreCase = true) ||
                    body.contains("has not been used in project", ignoreCase = true)
                ) {
                    "A API do Google Drive ainda não foi ativada no projeto. Ative no Google Cloud Console e tente novamente."
                } else {
                    "Sem permissão para acessar a pasta oculta do Google Drive."
                }
            }
            404 -> "Backup não encontrado no Google Drive."
            507 -> "Seu Google Drive está sem espaço disponível."
            else -> "Erro ao comunicar com o Google Drive (HTTP $code)."
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) {
            String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f MB", mb)
        } else {
            String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.0f KB", kb.coerceAtLeast(1.0))
        }
    }
}

class DriveHttpException(val statusCode: Int, message: String) : Exception(message)

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { exc ->
        if (cont.isActive) cont.resumeWithException(exc)
    }
    addOnCanceledListener {
        cont.cancel()
    }
}
