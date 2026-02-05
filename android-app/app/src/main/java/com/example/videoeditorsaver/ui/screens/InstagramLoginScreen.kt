package com.example.videoeditorsaver.ui.screens

import android.annotation.SuppressLint
import android.util.Log

import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api

import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.videoeditorsaver.auth.AuthManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstagramLoginScreen(
    authManager: AuthManager,
    onLoggedIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var statusText by remember { mutableStateOf("Login to Instagram to access private posts you’re allowed to view.") }
    var checkpointDetected by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Ensure cookies are enabled for WebView session detection
        withContext(Dispatchers.Main) {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Instagram Login") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            )

            if (checkpointDetected) {
                Text(
                    text = "Checkpoint detected. Complete verification in your browser/app, then try again.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            var isLoginSuccessful by remember { mutableStateOf(false) }

            InstagramWebView(
                modifier = Modifier.weight(1f),
                onPageState = { url, cookieHeader ->
                    val lower = url.lowercase()
                    checkpointDetected = lower.contains("checkpoint")

                    // Success heuristic: session cookie exists and we are not on login page
                    val hasSession = cookieHeader?.contains("sessionid=") == true
                    val onLoginPage = lower.contains("accounts/login")

                    if (hasSession && !onLoginPage && !checkpointDetected) {
                        isLoginSuccessful = true
                        statusText = "Login successful. Tap Continue"
                    }
                },
                onStatus = { statusText = it }
            )

            Button(
                onClick = {
                    // Only navigate if login was successful
                    if (isLoginSuccessful) {
                        scope.launch {
                            authManager.setLoggedIn(true)
                            onLoggedIn()
                        }
                    } else {
                        // Check cookie as fallback
                        val cookie = authManager.getInstagramCookieHeader()
                        if (cookie?.contains("sessionid=") == true) {
                            scope.launch {
                                authManager.setLoggedIn(true)
                                onLoggedIn()
                            }
                        } else {
                            statusText = "Still not logged in. Please complete login in the WebView."
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text("Continue")
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun InstagramWebView(
    modifier: Modifier = Modifier,
    onPageState: (url: String, cookieHeader: String?) -> Unit,
    onStatus: (String) -> Unit
) {
    val context = LocalContext.current
    val startUrl = remember { "https://www.instagram.com/accounts/login/" }
    val cookieManager = remember { CookieManager.getInstance() }
    var loginDetected by remember { mutableStateOf(false) }

    // Track if WebView has been initialized to prevent multiple loads
    val webView = remember {
        WebView(context).apply {
            // Ensure WebView is visible and properly sized
            setBackgroundColor(0xFFFFFFFF.toInt())
            
            // Enable JavaScript and DOM storage (required for Instagram login)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            
            // Cookie settings (critical for session detection)
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            
            // Viewport and rendering settings
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.userAgentString = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
            
            // Disable zoom controls
            settings.builtInZoomControls = false
            settings.displayZoomControls = false
            
            // Ensure WebView can receive touch events
            isFocusable = true
            isFocusableInTouchMode = true

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    // Allow WebView to handle all URLs - don't override
                    return false
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    Log.d("WEBVIEW_CHECK", "Page started: $url")
                    if (!loginDetected) {
                        onStatus("Loading Instagram login page…")
                    }
                    super.onPageStarted(view, url, favicon)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (loginDetected) return // Don't process if already navigating away
                    
                    val safeUrl = url ?: ""
                    // Get cookies for instagram.com domain
                    val cookies = cookieManager.getCookie("https://www.instagram.com/")
                    onPageState(safeUrl, cookies)

                    val hasSession = cookies?.contains("sessionid=") == true
                    val lower = safeUrl.lowercase()
                    val onLogin = lower.contains("accounts/login")
                    val onCheckpoint = lower.contains("checkpoint") || lower.contains("challenge")
                    
                    // Check if we're on Instagram home/feed (logged in)
                    val onInstagramHome = lower.contains("instagram.com") && 
                                        !onLogin && 
                                        !onCheckpoint &&
                                        !lower.contains("accounts/")

                    if (hasSession && onInstagramHome) {
                        loginDetected = true
                        onStatus("Login successful. Tap Continue")
                    } else if (onCheckpoint) {
                        onStatus("Checkpoint/verification required. Please complete it in the WebView.")
                    } else if (onLogin) {
                        onStatus("Please enter your Instagram credentials to login.")
                    } else {
                        onStatus("Loading…")
                    }
                    super.onPageFinished(view, safeUrl)
                }
            }
        }
    }

    // Load URL only once when composable is first created
    LaunchedEffect(Unit) {
        if (webView.url.isNullOrEmpty()) {
            webView.loadUrl(startUrl)
        }
    }

    // Cleanup WebView when composable is disposed
    DisposableEffect(Unit) {
        onDispose {
            // Don't destroy WebView here - let it persist
            // Only pause if not logged in to preserve state
            if (!loginDetected) {
                webView.onPause()
            }
        }
    }

    AndroidView(
        modifier = modifier.fillMaxWidth().fillMaxHeight(),
        factory = { webView },
        update = { /* No update needed - WebView persists */ }
    )
}


