package com.jusu.drive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JusuDriveApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JusuDriveApp() {
    MaterialTheme {
        var selected by remember { mutableStateOf("Home") }
        val context = LocalContext.current
        val pinataStore = remember(context) { PinataCredentialStore(context.applicationContext) }
        val vault = remember(context) { DriveVault(context.applicationContext) }
        val settings = remember(context) {
            context.getSharedPreferences("jusu_drive_settings", android.content.Context.MODE_PRIVATE)
        }
        var gatewayDomain by remember {
            mutableStateOf(settings.getString("gateway_domain", "") ?: "")
        }
        Scaffold(
            topBar = {
                TopAppBar(title = {
                    Column {
                        Text("JUSU DRIVE")
                        Text("JUSU TECH TEAM", style = MaterialTheme.typography.labelSmall)
                    }
                })
            },
            bottomBar = {
                NavigationBar {
                    listOf("Home", "My Drive", "Shared", "Settings").forEach { item ->
                        NavigationBarItem(
                            selected = selected == item,
                            onClick = { selected = item },
                            icon = { Text(item.take(1)) },
                            label = { Text(item) }
                        )
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (selected) {
                    "Settings" -> {
                        item { PinataConnectionScreen(pinataStore) }
                        item { GatewaySettings(onDomainChanged = { gatewayDomain = it }) }
                        item {
                            Text(
                                "Direct mode: your own Pinata account connects straight to JUSU DRIVE. " +
                                    "No JUSU-hosted server is required.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    "My Drive" -> {
                        item { DriveFilesScreen(pinataStore, vault, gatewayDomain) }
                    }
                    "Shared" -> {
                        item { Text("Shared files", style = MaterialTheme.typography.headlineSmall) }
                        item {
                            Text("Sharing and recipient key exchange are not implemented yet.")
                        }
                    }
                    else -> {
                        item {
                            Text("Your files, all in one place.", style = MaterialTheme.typography.headlineSmall)
                        }
                        item {
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Private cloud storage", style = MaterialTheme.typography.titleMedium)
                                    Text("Connect your Pinata account to upload encrypted files.")
                                    Button(onClick = { selected = "My Drive" }) { Text("Open My Drive") }
                                }
                            }
                        }
                        item { Text("Quick access", style = MaterialTheme.typography.titleMedium) }
                        item {
                            Text("Documents  •  Images  •  Videos  •  Audio  •  Other files")
                        }
                        item {
                            Text(
                                "Files are encrypted on your device before being sent to Pinata Private IPFS.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
