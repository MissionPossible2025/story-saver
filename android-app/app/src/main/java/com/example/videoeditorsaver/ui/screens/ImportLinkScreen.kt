package com.example.videoeditorsaver.ui.screens

import androidx.compose.foundation.Image
import android.util.Log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.videoeditorsaver.auth.AuthManager
import com.example.videoeditorsaver.data.VideoMetadataRepository
import com.example.videoeditorsaver.model.VideoMetadata
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportLinkScreen(
    onBack: () -> Unit,
    authManager: AuthManager,
    onAuthExpired: () -> Unit
) {

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val repository = remember { VideoMetadataRepository(authManager = authManager) }

    var urlInput by remember { mutableStateOf(TextFieldValue("")) }
    var isLoading by remember { mutableStateOf(false) }
    var metadata by remember { mutableStateOf<VideoMetadata?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(validationError) {
        validationError?.let { message ->
            scope.launch {
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Import Public Video") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Paste a public Instagram video link to fetch a safe preview.",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = urlInput,
                onValueChange = {
                    urlInput = it
                    validationError = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Public video URL") },
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (isLoading) return@Button

                    val validationResult = repository.validatePublicVideoUrl(urlInput.text)
                    validationResult
                        .onSuccess { url ->
                            isLoading = true
                            metadata = null
                            scope.launch {
                                val result = repository.fetchMetadata(url)
                                isLoading = false
                                result
                                    .onSuccess { data ->
                                        metadata = data
                                    }
                                    .onFailure { error ->
                                        if (error is VideoMetadataRepository.AuthExpiredException) {
                                            scope.launch {
                                                authManager.logout()
                                                snackbarHostState.showSnackbar("Instagram login expired. Please login again.")
                                                onAuthExpired()
                                            }
                                            return@launch
                                        }
                                        snackbarHostState.showSnackbar(
                                            error.message ?: "Failed to fetch video metadata."
                                        )
                                    }
                            }
                        }
                        .onFailure { error ->
                            validationError = error.message
                        }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .height(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(text = "Fetch & Preview")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (metadata != null) {
                MetadataSummary(metadata = metadata!!)
            }
        }
    }
}

@Composable
private fun MetadataSummary(metadata: VideoMetadata) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Video details",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(8.dp))

        val durationText = metadata.durationSeconds?.let { "$it seconds" } ?: "Unknown duration"
        val resolutionText = if (metadata.width != null && metadata.height != null) {
            "${metadata.width} x ${metadata.height}"
        } else {
            "Unknown resolution"
        }
        val videoUrlText = metadata.videoUrl ?: "Unresolved video URL"

        Text(text = "Duration: $durationText")
        Text(text = "Resolution: $resolutionText")
        Text(text = "Video URL: $videoUrlText", style = MaterialTheme.typography.bodySmall)

        Spacer(modifier = Modifier.height(12.dp))

        if (metadata.thumbnailUrl != null) {
            AsyncImage(
                model = metadata.thumbnailUrl,
                contentDescription = "Thumbnail preview",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = "Thumbnail preview unavailable.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}








