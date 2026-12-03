package com.jusu.drive

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.concurrent.thread

/** Encrypts a user-owned Pinata JWT with a non-exportable Android Keystore key. */
class PinataCredentialStore(context: Context) {
    private val prefs = context.getSharedPreferences("jusu_drive_secure", Context.MODE_PRIVATE)
    private val alias = "jusu_drive_pinata_key_v1"

    fun save(token: String) {
        require(token.isNotBlank()) { "Enter a Pinata API key." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val packed = cipher.iv + encrypted
        check(prefs.edit().putString("pinata_token", Base64.encodeToString(packed, Base64.NO_WRAP)).commit()) {
            "Could not save the encrypted credential."
        }
    }

    fun read(): String? {
        val packedText = prefs.getString("pinata_token", null) ?: return null
        val packed = Base64.decode(packedText, Base64.NO_WRAP)
        require(packed.size > 12) { "Saved credential is damaged. Please reconnect Pinata." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, packed.copyOfRange(0, 12)))
        return cipher.doFinal(packed.copyOfRange(12, packed.size)).toString(Charsets.UTF_8)
    }

    fun clear() {
        prefs.edit().remove("pinata_token").apply()
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }
}

/** Direct Pinata V3 API check. The token and response body are never logged or displayed. */
object PinataApi {
    fun verify(token: String): Result<Unit> = runCatching {
        val connection = (URL("https://api.pinata.cloud/v3/files/private?limit=1").openConnection()
            as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            if (code == 401 || code == 403) {
                error("Pinata rejected this key. Check the key and its file-read permission.")
            }
            if (code !in 200..299) error("Pinata connection failed (HTTP $code).")
            connection.inputStream.use { stream ->
                val buffer = ByteArray(1024)
                while (stream.read(buffer) != -1) { /* drain response */ }
            }
        } finally {
            connection.disconnect()
        }
    }
}

@Composable
fun PinataConnectionScreen(store: PinataCredentialStore) {
    var token by remember { mutableStateOf("") }
    var connected by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Connect your own Pinata account for direct cloud storage.") }

    LaunchedEffect(Unit) {
        connected = runCatching { !store.read().isNullOrBlank() }.getOrDefault(false)
        if (connected) message = "A Pinata key is saved on this device. Verify it to check access."
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Pinata connection", style = MaterialTheme.typography.titleLarge)
            Text("Use your own dedicated API key with file read and write permissions (org:files:read and org:files:write). JUSU DRIVE never uses the JTT account key.")
            OutlinedTextField(
                value = token, onValueChange = { token = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Your Pinata API key (JWT)") },
                visualTransformation = PasswordVisualTransformation(), singleLine = true
            )
            Button(
                onClick = {
                    val candidate = token.trim()
                    busy = true
                    message = "Checking Pinata access…"
                    thread(name = "pinata-verify") {
                        val result = PinataApi.verify(candidate)
                        if (result.isSuccess) {
                            runCatching { store.save(candidate) }
                                .onSuccess {
                                    connected = true
                                    message = "Connected. Your key is encrypted with Android Keystore."
                                    token = ""
                                }
                                .onFailure { message = it.message ?: "Could not save the key." }
                        } else {
                            message = result.exceptionOrNull()?.message ?: "Could not connect to Pinata."
                        }
                        busy = false
                    }
                },
                enabled = !busy && token.isNotBlank(), modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) CircularProgressIndicator() else Text("Verify and save securely")
            }
            Text(message, style = MaterialTheme.typography.bodySmall)
            if (connected) {
                Button(onClick = {
                    store.clear()
                    connected = false
                    message = "Pinata key removed from this device."
                }, modifier = Modifier.fillMaxWidth()) { Text("Disconnect Pinata") }
            }
            Text(
                "A key stored on a device can still be exposed if that device is compromised. " +
                    "Create a dedicated restricted key and revoke it if the device is lost.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
