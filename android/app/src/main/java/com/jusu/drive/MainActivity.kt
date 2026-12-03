package com.jusu.drive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("JUSU DRIVE")
                            Text("JUSU TECH TEAM", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                )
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
                item {
                    Text(
                        if (selected == "Home") "Your files, all in one place." else selected,
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                if (selected == "Settings") {
                    item { PinataConnectionScreen(pinataStore) }
                    item {
                        Text(
                            "Direct mode: your own Pinata account connects straight to JUSU DRIVE. " +
                                "No JUSU-hosted server is required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Cloud storage", style = MaterialTheme.typography.titleMedium)
                                Text("Connect your Pinata account in Settings to enable cloud storage.")
                                LinearProgressIndicator(progress = { 0f }, modifier = Modifier.fillMaxWidth())
                                Text("Cloud files are not loaded yet", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    item { Text("Quick access", style = MaterialTheme.typography.titleMedium) }
                    items(listOf("Documents", "Images", "Videos", "Audio", "Other files")) { name ->
                        Card(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(16.dp)) {
                                Text(name, modifier = Modifier.weight(1f))
                                Text("›")
                            }
                        }
                    }
                    item {
                        Text(
                            "Cloud listing and encrypted file transfers are still under development.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
