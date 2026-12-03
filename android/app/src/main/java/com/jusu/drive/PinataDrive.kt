package com.jusu.drive

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class DriveFile(
    val id: String, val cid: String, val name: String, val mimeType: String,
    val size: Long, val wrappedKey: String
)

/** Encrypted local index; per-file AES keys are wrapped by Android Keystore. */
class DriveVault(context: Context) {
    private val prefs = context.getSharedPreferences("jusu_drive_vault", Context.MODE_PRIVATE)
    private val alias = "jusu_drive_vault_master_v1"

    @Synchronized fun save(file: DriveFile) {
        val items = readAll().filterNot { it.cid == file.cid } + file
        val array = JSONArray()
        items.forEach { item ->
            array.put(JSONObject().apply {
                put("id", item.id); put("cid", item.cid); put("name", item.name)
                put("mime", item.mimeType); put("size", item.size); put("key", item.wrappedKey)
            })
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey())
        val packed = cipher.iv + cipher.doFinal(array.toString().toByteArray(Charsets.UTF_8))
        check(prefs.edit().putString("index", Base64.encodeToString(packed, Base64.NO_WRAP)).commit())
    }

    @Synchronized fun readAll(): List<DriveFile> {
        val encoded = prefs.getString("index", null) ?: return emptyList()
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        require(packed.size > 12) { "Local drive index is damaged." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, masterKey(), GCMParameterSpec(128, packed.copyOfRange(0, 12)))
        val json = JSONArray(cipher.doFinal(packed.copyOfRange(12, packed.size)).toString(Charsets.UTF_8))
        return (0 until json.length()).map { i ->
            val item = json.getJSONObject(i)
            DriveFile(item.getString("id"), item.getString("cid"), item.getString("name"),
                item.optString("mime", "application/octet-stream"), item.optLong("size"), item.getString("key"))
        }
    }

    fun wrapFileKey(raw: ByteArray): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(raw), Base64.NO_WRAP)
    }

    fun unwrapFileKey(encoded: String): ByteArray {
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        require(packed.size > 12) { "Local file key is damaged." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, masterKey(), GCMParameterSpec(128, packed.copyOfRange(0, 12)))
        return cipher.doFinal(packed.copyOfRange(12, packed.size))
    }

    private fun masterKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance("AES", "AndroidKeyStore")
        generator.init(android.security.keystore.KeyGenParameterSpec.Builder(
            alias, android.security.keystore.KeyProperties.PURPOSE_ENCRYPT or
                android.security.keystore.KeyProperties.PURPOSE_DECRYPT
        ).setKeySize(256)
            .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
}

object PinataDriveApi {
    private const val UPLOAD_URL = "https://uploads.pinata.cloud/v3/files"
    private const val API_URL = "https://api.pinata.cloud/v3"

    fun uploadEncrypted(
        resolver: ContentResolver, source: Uri, token: String, displayName: String,
        mimeType: String, vault: DriveVault, cacheDir: File
    ): DriveFile {
        val input = resolver.openInputStream(source) ?: error("Cannot open selected file.")
        val encryptedTemp = File.createTempFile("jusu-drive-", ".enc", cacheDir)
        val fileKey = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, javax.crypto.spec.SecretKeySpec(fileKey, "AES"))
        try {
            input.use { sourceStream ->
                FileOutputStream(encryptedTemp).use { rawOutput ->
                    rawOutput.write(cipher.iv)
                    CipherOutputStream(BufferedOutputStream(rawOutput), cipher).use { encrypted ->
                        sourceStream.copyTo(encrypted, 64 * 1024)
                    }
                }
            }
            val remoteName = "jusu-" + UUID.randomUUID() + ".enc"
            val boundary = "JUSUDrive" + UUID.randomUUID().toString().replace("-", "")
            val connection = (URL(UPLOAD_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true
                connectTimeout = 30_000; readTimeout = 120_000
                setChunkedStreamingMode(64 * 1024)
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            val responseText: String
            try {
                DataOutputStream(BufferedOutputStream(connection.outputStream)).use { out ->
                    fun field(name: String, value: String) {
                        out.writeBytes("--$boundary\r\n")
                        out.writeBytes("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                        out.write(value.toByteArray(Charsets.UTF_8)); out.writeBytes("\r\n")
                    }
                    field("network", "public")
                    field("name", remoteName)
                    field("cid_version", "v1")
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"$remoteName\"\r\n")
                    out.writeBytes("Content-Type: application/octet-stream\r\n\r\n")
                    FileInputStream(encryptedTemp).use { it.copyTo(out, 64 * 1024) }
                    out.writeBytes("\r\n--$boundary--\r\n")
                    out.flush()
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status !in 200..299) error("Pinata upload failed (HTTP $status): " + safeMessage(responseText))
            } finally { connection.disconnect() }
            val data = JSONObject(responseText).getJSONObject("data")
            val record = DriveFile(data.getString("id"), data.getString("cid"), displayName,
                mimeType, data.optLong("size", encryptedTemp.length()), vault.wrapFileKey(fileKey))
            vault.save(record)
            return record
        } finally {
            encryptedTemp.delete()
            fileKey.fill(0)
        }
    }

    fun listCloudFiles(token: String): List<JSONObject> {
        val response = request("GET", $API_URL/files/public?limit=100, token)
        val files = JSONObject(response).getJSONObject("data").optJSONArray("files") ?: JSONArray()
        return (0 until files.length()).map { files.getJSONObject(it) }
    }

    fun downloadAndDecrypt(
        file: DriveFile, token: String, gatewayDomain: String, vault: DriveVault,
        destination: Uri, resolver: ContentResolver, cacheDir: File
    ) {
        val domain = gatewayDomain.trim().removePrefix("https://").removePrefix("http://").trimEnd('/')
        val gatewayHost = if (domain.isBlank()) "gateway.pinata.cloud" else domain
        require(!gatewayHost.contains("/") && !gatewayHost.contains("@")) { "Invalid gateway domain." }
        val downloadUrl = "https://" + gatewayHost + "/ipfs/" + file.cid
        val connection = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000; readTimeout = 120_000
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) error("File download failed (HTTP $status).")
            val encryptedInput = BufferedInputStream(connection.inputStream)
            val iv = ByteArray(12)
            var offset = 0
            while (offset < iv.size) {
                val count = encryptedInput.read(iv, offset, iv.size - offset)
                if (count < 0) error("Encrypted file is incomplete.")
                offset += count
            }
            val key = vault.unwrapFileKey(file.wrappedKey)
            val decryptedTemp = File.createTempFile("jusu-drive-plain-", ".tmp", cacheDir)
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, javax.crypto.spec.SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
                // Finish GCM authentication into a temporary file before exposing any plaintext to the chosen destination.
                CipherInputStream(encryptedInput, cipher).use { decrypted ->
                    FileOutputStream(decryptedTemp).use { target -> decrypted.copyTo(target, 64 * 1024) }
                }
                val destinationStream = resolver.openOutputStream(destination) ?: error("Cannot create destination file.")
                destinationStream.use { target -> FileInputStream(decryptedTemp).use { it.copyTo(target, 64 * 1024) } }
            } finally {
                key.fill(0)
                decryptedTemp.delete()
            }
        } finally { connection.disconnect() }
    }

    private fun request(method: String, url: String, token: String, body: String? = null): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method; connectTimeout = 20_000; readTimeout = 30_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
            if (body != null) { doOutput = true; setRequestProperty("Content-Type", "application/json") }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream: InputStream? = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) error("Pinata request failed (HTTP $status): " + safeMessage(text))
            return text
        } finally { connection.disconnect() }
    }

    private fun safeMessage(body: String): String =
        runCatching { JSONObject(body).optString("error", "Request was rejected.") }
            .getOrDefault("Request was rejected.").take(180)
}
