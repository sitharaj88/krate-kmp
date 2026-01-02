package `in`.sitharaj.krate.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.sitharaj.krate.*
import kotlinx.coroutines.launch

/**
 * Storage location with metadata
 */
data class StorageLocation(
    val name: String,
    val path: KratePath,
    val icon: String,
    val requiresPermission: Boolean = false,
    val description: String = ""
)

/**
 * Get all available storage locations
 */
@Composable
fun getStorageLocations(): List<StorageLocation> {
    val needsPermission = platformRequiresStoragePermission
    return listOf(
        StorageLocation("App Data", KrateLocation.appData, "🔒", false, "Private app storage"),
        StorageLocation("Cache", KrateLocation.cache, "💾", false, "Temporary cache"),
        StorageLocation("Documents", KrateLocation.documents, "📄", false, "User documents"),
        StorageLocation("Temp", KrateLocation.temp, "⏳", false, "Temporary files"),
        StorageLocation("Downloads", KrateLocation.downloads, "⬇️", needsPermission, "Downloads folder"),
        StorageLocation("Pictures", KrateLocation.pictures, "🖼️", needsPermission, "Images"),
        StorageLocation("Music", KrateLocation.music, "🎵", needsPermission, "Audio files"),
        StorageLocation("Movies", KrateLocation.movies, "🎬", needsPermission, "Video files"),
        StorageLocation("Home", KrateLocation.home, "🏠", false, "Home directory")
    )
}

@Composable
fun App() {
    val krate = rememberKrate()
    val scope = rememberCoroutineScope()
    val locations = getStorageLocations()
    val permissionHelper = rememberStoragePermissionHelper()
    
    var files by remember { mutableStateOf<List<KrateEntry>>(emptyList()) }
    var selectedLocation by remember { mutableStateOf(locations[0]) }
    var statusMessage by remember { mutableStateOf("Ready") }
    var fileName by remember { mutableStateOf("") }
    var fileContent by remember { mutableStateOf("") }
    var showLocationPicker by remember { mutableStateOf(false) }
    var hasPermission by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(false) }
    var permissionChecked by remember { mutableStateOf(false) }
    
    // Check permission and load files when location changes
    LaunchedEffect(selectedLocation, permissionChecked) {
        isLoading = true
        
        // Check if this location needs permission
        if (selectedLocation.requiresPermission) {
            val permState = permissionHelper.checkPermission()
            hasPermission = permState == PermissionState.GRANTED
            
            if (!hasPermission) {
                statusMessage = "🔒 Permission required for ${selectedLocation.name}"
                files = emptyList()
                isLoading = false
                return@LaunchedEffect
            }
        } else {
            hasPermission = true
        }
        
        // Try to load files
        try {
            krate.createDirectory(selectedLocation.path)
            files = krate.list(selectedLocation.path)
            statusMessage = "📂 ${selectedLocation.name}: ${files.size} items"
        } catch (e: Exception) {
            files = emptyList()
            hasPermission = false
            statusMessage = "❌ Error: ${e.message}"
        }
        isLoading = false
    }
    
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF6200EE),
            surface = Color(0xFF1E1E1E),
            background = Color(0xFF121212)
        )
    ) {
        Scaffold(
            topBar = { TopBar() },
            containerColor = MaterialTheme.colorScheme.background
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp)
            ) {
                // Location Selector
                LocationSelector(
                    currentLocation = selectedLocation,
                    hasPermission = hasPermission,
                    onClick = { showLocationPicker = true }
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Status Card
                StatusCard(statusMessage, isLoading)
                
                Spacer(modifier = Modifier.height(12.dp))
                
                // Permission Warning / Content
                if (!hasPermission && selectedLocation.requiresPermission) {
                    PermissionWarningCard(
                        locationName = selectedLocation.name,
                        onRequestPermission = {
                            permissionHelper.requestPermission { granted ->
                                if (granted) {
                                    hasPermission = true
                                    permissionChecked = !permissionChecked // Trigger reload
                                    statusMessage = "✅ Permission granted!"
                                } else {
                                    statusMessage = "🔒 Permission denied. Go to Settings to grant access."
                                }
                            }
                        }
                    )
                } else {
                    // Create File Section
                    CreateFileSection(
                        fileName = fileName,
                        onFileNameChange = { fileName = it },
                        fileContent = fileContent,
                        onFileContentChange = { fileContent = it },
                        onCreateFile = {
                            scope.launch {
                                try {
                                    if (fileName.isNotBlank()) {
                                        val path = selectedLocation.path / fileName
                                        krate.writeText(path, fileContent.ifBlank { "Created by Krate" })
                                        files = krate.list(selectedLocation.path)
                                        statusMessage = "✅ Created: $fileName in ${selectedLocation.name}"
                                        fileName = ""
                                        fileContent = ""
                                    }
                                } catch (e: Exception) {
                                    statusMessage = "❌ Error: ${e.message}"
                                }
                            }
                        }
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    // Files List Header
                    Text(
                        "${selectedLocation.icon} Files in ${selectedLocation.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Files List
                    if (files.isEmpty()) {
                        EmptyFilesPlaceholder()
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(files) { entry ->
                                FileItem(
                                    entry = entry,
                                    onRead = {
                                        scope.launch {
                                            try {
                                                val content = krate.readText(entry.path)
                                                statusMessage = "📄 ${entry.name}: $content"
                                            } catch (e: Exception) {
                                                statusMessage = "❌ Read error: ${e.message}"
                                            }
                                        }
                                    },
                                    onDelete = {
                                        scope.launch {
                                            try {
                                                when (entry) {
                                                    is KrateEntry.File -> krate.delete(entry.path)
                                                    is KrateEntry.Directory -> krate.deleteDirectory(entry.path, true)
                                                }
                                                files = krate.list(selectedLocation.path)
                                                statusMessage = "🗑️ Deleted: ${entry.name}"
                                            } catch (e: Exception) {
                                                statusMessage = "❌ Delete error: ${e.message}"
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        
        // Location Picker Dialog
        if (showLocationPicker) {
            LocationPickerDialog(
                locations = locations,
                currentLocation = selectedLocation,
                onLocationSelected = { location ->
                    selectedLocation = location
                    showLocationPicker = false
                },
                onDismiss = { showLocationPicker = false }
            )
        }
    }
}

@Composable
fun LocationSelector(
    currentLocation: StorageLocation,
    hasPermission: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(currentLocation.icon, style = MaterialTheme.typography.headlineMedium)
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        currentLocation.name,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (currentLocation.requiresPermission) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (hasPermission) "✅" else "🔒",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Text(
                    currentLocation.description,
                    color = Color.Gray,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            
            Text("▼", color = Color.Gray)
        }
    }
}

@Composable
fun LocationPickerDialog(
    locations: List<StorageLocation>,
    currentLocation: StorageLocation,
    onLocationSelected: (StorageLocation) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Storage Location", color = Color.White) },
        containerColor = Color(0xFF2D2D2D),
        text = {
            LazyColumn {
                items(locations) { location ->
                    val isSelected = location.name == currentLocation.name
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLocationSelected(location) }
                            .background(
                                if (isSelected) Color(0xFF6200EE).copy(alpha = 0.3f) 
                                else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(location.icon, style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(location.name, color = Color.White, fontWeight = FontWeight.Medium)
                            Text(location.description, color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                        }
                        if (location.requiresPermission) {
                            Text("🔐", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF6200EE))
            }
        }
    )
}

@Composable
fun PermissionWarningCard(
    locationName: String,
    onRequestPermission: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF4A1C1C))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("🔒", style = MaterialTheme.typography.displayMedium)
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                "Permission Required",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                "Access to $locationName requires storage permission.\n" +
                "Tap the button below to grant access.",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6200EE))
            ) {
                Text("🔓 Grant Permission")
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                "Tip: Use App Data or Cache for permission-free storage",
                color = Color.Gray,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun EmptyFilesPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
            .background(Color(0xFF2D2D2D), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text("No files yet. Create one above!", color = Color.Gray)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopBar() {
    TopAppBar(
        title = { Text("📦 Krate File Manager", fontWeight = FontWeight.Bold) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color(0xFF6200EE),
            titleContentColor = Color.White
        )
    )
}

@Composable
fun StatusCard(message: String, isLoading: Boolean = false) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = Color(0xFF6200EE)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text("Status: ", color = Color.Gray)
            Text(message, color = Color.White, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun CreateFileSection(
    fileName: String,
    onFileNameChange: (String) -> Unit,
    fileContent: String,
    onFileContentChange: (String) -> Unit,
    onCreateFile: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2D2D))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Create New File", style = MaterialTheme.typography.titleSmall, color = Color.White)
            
            Spacer(modifier = Modifier.height(8.dp))
            
            OutlinedTextField(
                value = fileName,
                onValueChange = onFileNameChange,
                label = { Text("File name") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            OutlinedTextField(
                value = fileContent,
                onValueChange = onFileContentChange,
                label = { Text("Content (optional)") },
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                )
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Button(
                onClick = onCreateFile,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6200EE))
            ) {
                Text("➕ Create File")
            }
        }
    }
}

@Composable
fun FileItem(
    entry: KrateEntry,
    onRead: () -> Unit,
    onDelete: () -> Unit
) {
    val icon = when (entry) {
        is KrateEntry.File -> "📄"
        is KrateEntry.Directory -> "📁"
    }
    
    val sizeText = when (entry) {
        is KrateEntry.File -> "${entry.size} bytes"
        is KrateEntry.Directory -> "Directory"
    }
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF3D3D3D))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(icon, style = MaterialTheme.typography.titleLarge)
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.name, color = Color.White, fontWeight = FontWeight.Medium)
                Text(sizeText, color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
            
            if (entry is KrateEntry.File) {
                IconButton(onClick = onRead) {
                    Text("👁️")
                }
            }
            
            IconButton(onClick = onDelete) {
                Text("🗑️")
            }
        }
    }
}
