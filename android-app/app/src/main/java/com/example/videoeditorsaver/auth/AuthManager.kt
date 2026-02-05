package com.example.videoeditorsaver.auth

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auth")

class AuthManager(
    private val appContext: Context
) {
    private val keyLoggedIn = booleanPreferencesKey("instagram_logged_in")

    val isLoggedInFlow: Flow<Boolean> = appContext.dataStore.data.map { prefs ->
        prefs[keyLoggedIn] ?: false
    }

    suspend fun setLoggedIn(value: Boolean) {
        appContext.dataStore.edit { prefs ->
            prefs[keyLoggedIn] = value
        }
    }

    /**
     * Returns WebView-managed cookies for instagram.com (if any).
     * We do NOT persist cookies ourselves; this reads from CookieManager.
     */
    fun getInstagramCookieHeader(): String? {
        val cm = CookieManager.getInstance()
        return cm.getCookie("https://www.instagram.com/")
    }

    /**
     * Manual logout: clear the local login flag and clear WebView storage/cookies.
     * This avoids us storing Instagram credentials or cookies.
     */
    suspend fun logout() {
        setLoggedIn(false)

        val cm = CookieManager.getInstance()
        cm.removeAllCookies(null)
        cm.flush()
        WebStorage.getInstance().deleteAllData()
    }
}


