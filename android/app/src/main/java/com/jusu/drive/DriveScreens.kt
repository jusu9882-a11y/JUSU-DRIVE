package com.jusu.drive

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.concurrent.thread

@Composable
fun DriveFilesScreen(credentialStore: PinataCredentialStore, vault: DriveVault, gatewayDomain: String) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var files by remember { mutableStateOf(vault.readAll()) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Files uploaded from this device appear here.") }
    var remoteCount by remember { mutableStateOf<Int?>(null) }
    var downloadTarget by remember { mutableStateOf<DriveFile?>(null) }

    val downloadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destination: Uri? ->
        val selected = downloadTarget
        downloadTarget = null
        if (destination != null && selected != null) {
            busy = true
            status = "Downloading and decrypting " + selected.name + "…"
            thread(name = "jusu-drive-download") {
                val result = runCatching {
                    val token = credentialStore.read() ?: error("Connect Pinata in Settings first.")
                    PinataDriveApi.downloadAndDecrypt(selected, token, gatewayDomain, vault, destination, context.contentResolver, context.cacheDir)
                }
                mainHandler.post {
                    busy = false
                    status = result.fold({ "Downloaded and decrypted: " + selected.name }, { it.message ?: "Download failed." })
                }
            }
        }
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            busy = true
            status = "Encrypting and uploading file…"
            thread(name = "jusu-drive-upload") {
                val result = runCatching {
                    val token = credentialStore.read() ?: error("Connect Pinata in Settings first.")
                    val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    val name = cursor?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "JUSU-file"
                    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                    PinataDriveApi.uploadEncrypted(context.contentResolver, uri, token, name, mime, vault, context.cacheDir)
                }
                mainHandler.post {
                    busy = false
                    result.onSuccess {
                        files = vault.readAll()
                        status = "Encrypted and uploaded: " + it.name
                    }.onFailure { status = it.message ?: "Upload failed." }
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("My Drive", style = MaterialTheme.typography.headlineSmall)
        Text("Encrypted Pinata storage. Files are encrypted on this device before upload; public IPFS stores ciphertext.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { uploadLauncher.launch(arrayOf("*/*")) }, enabled = !busy) {
                Text("Upload file")
            }
            Button(
                onClick = {
                    busy = true
                    status = "Checking your Pinata private files…"
                    thread(name = "jusu-drive-list") {
                        val result = runCatching {
                            val token = credentialStore.read() ?: error("Connect Pinata in Settings first.")
                            PinataDriveApi.listCloudFiles(token).size
                        }
                        mainHandler.post {
                            busy = false
                            result.onSuccess {
                                remoteCount = it
                                status = "Pinata reports " + it + " private files in the first page."
                            }.onFailure { status = it.message ?: "Could not list Pinata files." }
                        }
                    }
                },
                enabled = !busy
            ) { Text("Refresh cloud") }
        }
        if (busy) Text("Working…", color = MaterialTheme.colorScheme.primary)
        Text(status, style = MaterialTheme.typography.bodySmall)
        remoteCount?.let { Text("Remote encrypted files (first page): " + it, style = MaterialTheme.typography.labelMedium) }
        Text("Available on this device", style = MaterialTheme.typography.titleMedium)
        if (files.isEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Text("No locally indexed files yet. Upload a file to get started.", Modifier.padding(16.dp))
            }
        } else {
            files.forEach { file ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(file.name, style = MaterialTheme.typography.titleMedium)
                        Text(file.size.toString() + " bytes • " + file.mimeType, style = MaterialTheme.typography.bodySmall)
                        Text("CID: " + file.cid, style = MaterialTheme.typography.bodySmall)
                        Button(
                            onClick = {
                                downloadTarget = file
                                downloadLauncher.launch(file.name)
                            },
                            enabled = !busy
                        ) { Text("Download and decrypt") }
                    }
                }
            }
        }
        Text(
            "The decryption keys and file index are protected by this device's Android Keystore. " +
                "This first version cannot restore files on a new phone unless an encrypted key backup is added.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun GatewaySettings(onDomainChanged: (String) -> Unit = {}) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("jusu_drive_settings", android.content.Context.MODE_PRIVATE) }
    var domain by remember { mutableStateOf(prefs.getString("gateway_domain", "") ?: "") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("IPFS gateway (optional)", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = domain,
            onValueChange = {
                domain = it
                onDomainChanged(it.trim())
                prefs.edit().putString("gateway_domain", it.trim()).apply()
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Dedicated gateway domain") },
            placeholder = { Text("example.mypinata.cloud") },
            singleLine = true
        )
        Text(
            "Optional: enter your dedicated gateway domain. Otherwise JUSU DRIVE uses the public Pinata gateway.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
