package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class DriveBackupMetadata(
    val fileId: String,
    val fileName: String,
    val modifiedTimeMillis: Long,
    val sizeBytes: Long
)

class GoogleDriveBackupRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    companion object {
        const val DRIVE_APP_DATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        const val BACKUP_FILE_NAME = "sothuchi_drive_backup.json"
        private const val FILES_ENDPOINT = "https://www.googleapis.com/drive/v3/files"
        private const val UPLOAD_ENDPOINT = "https://www.googleapis.com/upload/drive/v3/files"
    }

    suspend fun findLatestBackup(accessToken: String): Result<DriveBackupMetadata?> = withContext(Dispatchers.IO) {
        runCatching {
            val query = URLEncoder.encode("name='$BACKUP_FILE_NAME' and trashed=false", "UTF-8")
            val fields = URLEncoder.encode("files(id,name,modifiedTime,size)", "UTF-8")
            val orderBy = URLEncoder.encode("modifiedTime desc", "UTF-8")
            val url = "$FILES_ENDPOINT?spaces=appDataFolder&q=$query&fields=$fields&orderBy=$orderBy&pageSize=1"

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(formatDriveHttpError(response.code, body))
                }
                val files = JSONObject(body).optJSONArray("files") ?: return@use null
                if (files.length() == 0) return@use null
                parseMetadata(files.getJSONObject(0))
            }
        }
    }

    suspend fun uploadBackup(
        accessToken: String,
        jsonContent: String
    ): Result<DriveBackupMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = findLatestBackup(accessToken).getOrThrow()
            val jsonBytes = jsonContent.toByteArray(Charsets.UTF_8)
            val fields = URLEncoder.encode("id,name,modifiedTime,size", "UTF-8")

            val request = if (existing == null) {
                val boundary = "sothuchi_drive_${System.currentTimeMillis()}"
                val metadata = JSONObject().apply {
                    put("name", BACKUP_FILE_NAME)
                    put("parents", JSONArray().put("appDataFolder"))
                    put("mimeType", "application/json")
                }.toString()

                val multipartPayload = buildString {
                    append("--").append(boundary).append("\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(metadata)
                    append("\r\n--").append(boundary).append("\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(jsonContent)
                    append("\r\n--").append(boundary).append("--")
                }.toByteArray(Charsets.UTF_8)

                Request.Builder()
                    .url("$UPLOAD_ENDPOINT?uploadType=multipart&fields=$fields")
                    .header("Authorization", "Bearer $accessToken")
                    .post(multipartPayload.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
                    .build()
            } else {
                Request.Builder()
                    .url("$UPLOAD_ENDPOINT/${existing.fileId}?uploadType=media&fields=$fields")
                    .header("Authorization", "Bearer $accessToken")
                    .patch(jsonBytes.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                    .build()
            }

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(formatDriveHttpError(response.code, body))
                }
                val parsed = parseMetadata(JSONObject(body))
                if (parsed.sizeBytes <= 0L) {
                    parsed.copy(sizeBytes = jsonBytes.size.toLong())
                } else {
                    parsed
                }
            }
        }
    }

    suspend fun downloadBackup(
        accessToken: String
    ): Result<Pair<DriveBackupMetadata, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val latest = findLatestBackup(accessToken).getOrThrow()
                ?: throw IllegalStateException("Chưa có bản sao lưu nào trên Google Drive.")

            val request = Request.Builder()
                .url("$FILES_ENDPOINT/${latest.fileId}?alt=media")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(formatDriveHttpError(response.code, body))
                }
                if (body.isBlank()) {
                    throw IllegalStateException("File sao lưu trên Google Drive bị trống.")
                }
                latest to body
            }
        }
    }

    private fun parseMetadata(obj: JSONObject): DriveBackupMetadata {
        val modifiedStr = obj.optString("modifiedTime", "")
        val modifiedMillis = parseIsoTimestamp(modifiedStr)
        val sizeLong = obj.optString("size").toLongOrNull() ?: obj.optLong("size", 0L)
        return DriveBackupMetadata(
            fileId = obj.getString("id"),
            fileName = obj.optString("name", BACKUP_FILE_NAME),
            modifiedTimeMillis = if (modifiedMillis > 0L) modifiedMillis else System.currentTimeMillis(),
            sizeBytes = sizeLong
        )
    }

    private fun parseIsoTimestamp(iso: String): Long {
        if (iso.isBlank()) return 0L
        val utc = TimeZone.getTimeZone("UTC")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { timeZone = utc }
                val date = sdf.parse(iso)
                if (date != null) return date.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return 0L
    }

    private fun formatDriveHttpError(code: Int, rawBody: String): String {
        val apiMessage = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        return when (code) {
            401 -> "Phiên quyền Google Drive đã hết hạn. Vui lòng thử lại để cấp quyền."
            403 -> "Chưa có quyền truy cập Google Drive${if (apiMessage.isNotBlank()) " ($apiMessage)" else "."}"
            404 -> "Không tìm thấy bản sao lưu trên Google Drive."
            else -> if (apiMessage.isNotBlank()) "Lỗi Google Drive ($code): $apiMessage" else "Lỗi kết nối Google Drive ($code)."
        }
    }
}
