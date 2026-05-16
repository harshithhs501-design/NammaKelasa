package com.example.nammakelasa

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Sign in anonymously to get a unique UID for profile management
        FirebaseAuth.getInstance().signInAnonymously()

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NammaKelasaApp()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NammaKelasaApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Hire Worker", "My Profile")

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Namma-Kelasa") },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        label = { Text(title) },
                        icon = {
                            if (index == 0) Icon(Icons.Default.Search, contentDescription = null)
                            else Icon(Icons.Default.Person, contentDescription = null)
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> WorkerListScreen()
                1 -> ProfileScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkerListScreen() {
    val db = FirebaseFirestore.getInstance()
    var workers by remember { mutableStateOf(listOf<Worker>()) }
    var selectedSkill by remember { mutableStateOf("All") }
    var locationSearch by remember { mutableStateOf("") }
    val skills = listOf("All", "Painter", "Tiler", "Gardener", "Plumber", "Electrician")

    LaunchedEffect(Unit) {
        db.collection("workers")
            .whereEqualTo("available", true)
            .addSnapshotListener { value, error ->
                if (error != null) return@addSnapshotListener
                val list = value?.documents?.mapNotNull { doc ->
                    doc.toObject(Worker::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                workers = list
            }
    }

    val filteredWorkers = workers.filter { worker ->
        val matchesSkill = selectedSkill == "All" || worker.skills.contains(selectedSkill)
        val matchesLocation = locationSearch.isEmpty() || worker.location.contains(locationSearch, ignoreCase = true)
        matchesSkill && matchesLocation
    }

    Column {
        Column(modifier = Modifier.padding(16.dp)) {
            OutlinedTextField(
                value = locationSearch,
                onValueChange = { locationSearch = it },
                label = { Text("Search by Area/Location") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                singleLine = true
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text("Filter by Skill:", style = MaterialTheme.typography.labelLarge)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                items(skills) { skill ->
                    FilterChip(
                        selected = selectedSkill == skill,
                        onClick = { selectedSkill = skill },
                        label = { Text(skill) }
                    )
                }
            }
        }

        if (filteredWorkers.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No workers found. Try changing filters.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(filteredWorkers) { worker ->
                    WorkerCard(worker)
                }
            }
        }
    }
}

@Composable
fun WorkerCard(worker: Worker) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = worker.profileImageUrl.ifEmpty { "https://via.placeholder.com/150" },
                    contentDescription = "Profile Photo",
                    modifier = Modifier
                        .size(64.dp)
                        .padding(4.dp),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(worker.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        worker.skills.joinToString(", "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                FilledIconButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${worker.phone}"))
                        context.startActivity(intent)
                    }
                ) {
                    Icon(Icons.Default.Call, contentDescription = "Call")
                }
            }
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Rate: ₹${worker.rate}/day", style = MaterialTheme.typography.bodyLarge)
                Text("📍 ${worker.location}", style = MaterialTheme.typography.bodyLarge)
            }
            
            if (worker.workGalleryUrls.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text("Recent Work Gallery:", style = MaterialTheme.typography.labelLarge)
                LazyRow(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(worker.workGalleryUrls) { url ->
                        Card {
                            AsyncImage(
                                model = url,
                                contentDescription = "Work Image",
                                modifier = Modifier.size(100.dp),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen() {
    val db = FirebaseFirestore.getInstance()
    val storage = FirebaseStorage.getInstance()
    val auth = FirebaseAuth.getInstance()
    val context = LocalContext.current
    val uid = auth.currentUser?.uid ?: ""

    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var available by remember { mutableStateOf(false) }
    var selectedSkills by remember { mutableStateOf(setOf<String>()) }
    var profileImageUri by remember { mutableStateOf<Uri?>(null) }
    var existingProfileImageUrl by remember { mutableStateOf("") }
    var galleryUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var existingGalleryUrls by remember { mutableStateOf<List<String>>(emptyList()) }
    var isUploading by remember { mutableStateOf(false) }

    val skillsList = listOf("Painter", "Tiler", "Gardener", "Plumber", "Electrician")

    // Load existing profile details
    LaunchedEffect(uid) {
        if (uid.isNotEmpty()) {
            db.collection("workers").document(uid).get().addOnSuccessListener { doc ->
                doc.toObject(Worker::class.java)?.let { worker ->
                    name = worker.name
                    phone = worker.phone
                    rate = worker.rate
                    location = worker.location
                    available = worker.available
                    selectedSkills = worker.skills.toSet()
                    existingProfileImageUrl = worker.profileImageUrl
                    existingGalleryUrls = worker.workGalleryUrls
                }
            }
        }
    }

    val profilePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { profileImageUri = it }
    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(3)) { galleryUris = it }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("My Worker Profile", style = MaterialTheme.typography.headlineSmall)
        Text("Build your digital portfolio to reach more customers directly.", style = MaterialTheme.typography.bodyMedium)
        
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = phone, onValueChange = { if (it.all { char -> char.isDigit() }) phone = it }, label = { Text("Phone Number") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
        OutlinedTextField(value = rate, onValueChange = { if (it.all { char -> char.isDigit() }) rate = it }, label = { Text("Daily Rate (₹)") }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Work Location (e.g. Hebbal)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

        Text("Select Your Skills", style = MaterialTheme.typography.titleMedium)
        FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            skillsList.forEach { skill ->
                FilterChip(
                    selected = selectedSkills.contains(skill),
                    onClick = { selectedSkills = if (selectedSkills.contains(skill)) selectedSkills - skill else selectedSkills + skill },
                    label = { Text(skill) }
                )
            }
        }

        ListItem(
            headlineContent = { Text("Available for Work Today") },
            supportingContent = { Text("Switching this on makes you visible to customers.") },
            trailingContent = { Switch(checked = available, onCheckedChange = { available = it }) }
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { profilePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                Text(if (profileImageUri == null) "Select Photo" else "Photo Added")
            }
            OutlinedButton(onClick = { galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                Text("Add Gallery (${galleryUris.size}/3)")
            }
        }

        if (isUploading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

        Button(
            onClick = {
                if (uid.isEmpty()) { Toast.makeText(context, "Authenticating...", Toast.LENGTH_SHORT).show(); return@Button }
                if (name.isBlank() || phone.isBlank() || selectedSkills.isEmpty()) { Toast.makeText(context, "Please complete your profile", Toast.LENGTH_SHORT).show(); return@Button }
                
                isUploading = true
                
                if (profileImageUri != null) {
                    val profileRef = storage.reference.child("profiles/$uid")
                    profileRef.putFile(profileImageUri!!).addOnSuccessListener {
                        profileRef.downloadUrl.addOnSuccessListener { profileUrl ->
                            uploadGalleryAndSave(db, storage, context, uid, name, phone, selectedSkills.toList(), rate, available, profileUrl.toString(), galleryUris, existingGalleryUrls, location) { isUploading = false }
                        }
                    }.addOnFailureListener { isUploading = false; Toast.makeText(context, "Photo upload failed", Toast.LENGTH_SHORT).show() }
                } else {
                    uploadGalleryAndSave(db, storage, context, uid, name, phone, selectedSkills.toList(), rate, available, existingProfileImageUrl, galleryUris, existingGalleryUrls, location) { isUploading = false }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isUploading
        ) {
            Text("Publish Digital Identity")
        }
        
        Spacer(modifier = Modifier.height(24.dp))
    }
}

private fun uploadGalleryAndSave(
    db: FirebaseFirestore,
    storage: FirebaseStorage,
    context: android.content.Context,
    uid: String,
    name: String,
    phone: String,
    skills: List<String>,
    rate: String,
    available: Boolean,
    profileUrl: String,
    galleryUris: List<Uri>,
    existingGalleryUrls: List<String>,
    location: String,
    onComplete: () -> Unit
) {
    val galleryUrls = if (galleryUris.isEmpty()) existingGalleryUrls.toMutableList() else mutableListOf<String>()
    
    if (galleryUris.isEmpty()) {
        saveWorkerToFirestore(db, context, uid, name, phone, skills, rate, available, profileUrl, galleryUrls, location, onComplete)
    } else {
        var uploadedCount = 0
        galleryUris.forEachIndexed { index, uri ->
            val gRef = storage.reference.child("gallery/${uid}_$index")
            gRef.putFile(uri).addOnSuccessListener {
                gRef.downloadUrl.addOnSuccessListener { gUrl ->
                    galleryUrls.add(gUrl.toString())
                    uploadedCount++
                    if (uploadedCount == galleryUris.size) {
                        saveWorkerToFirestore(db, context, uid, name, phone, skills, rate, available, profileUrl, galleryUrls, location, onComplete)
                    }
                }
            }.addOnFailureListener {
                uploadedCount++
                if (uploadedCount == galleryUris.size) {
                    saveWorkerToFirestore(db, context, uid, name, phone, skills, rate, available, profileUrl, galleryUrls, location, onComplete)
                }
            }
        }
    }
}

private fun saveWorkerToFirestore(
    db: FirebaseFirestore,
    context: android.content.Context,
    uid: String,
    name: String,
    phone: String,
    skills: List<String>,
    rate: String,
    available: Boolean,
    profileUrl: String,
    galleryUrls: List<String>,
    location: String,
    onComplete: () -> Unit
) {
    val worker = Worker(
        id = uid,
        name = name,
        phone = phone,
        skills = skills,
        rate = rate,
        available = available,
        profileImageUrl = profileUrl,
        workGalleryUrls = galleryUrls,
        location = location
    )
    db.collection("workers").document(uid).set(worker).addOnSuccessListener {
        Toast.makeText(context, "Profile Saved!", Toast.LENGTH_SHORT).show()
        onComplete()
    }.addOnFailureListener {
        Toast.makeText(context, "Error saving profile.", Toast.LENGTH_SHORT).show()
        onComplete()
    }
}
