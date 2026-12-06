package com.anjali.hapticlang.data.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings

/**
 * Safely accesses FirebaseApp / Auth / Firestore without crashing if google-services.json
 * was absent at build time or FirebaseApp failed to initialize.
 */
internal object FirebaseBridge {

    fun getAppOrNull(context: Context): FirebaseApp? = runCatching {
        val appContext = context.applicationContext
        val existing = FirebaseApp.getApps(appContext)
        if (existing.isNotEmpty()) {
            existing.first()
        } else {
            FirebaseApp.initializeApp(appContext)
        }
    }.getOrNull()

    fun getAuthOrNull(context: Context): FirebaseAuth? =
        getAppOrNull(context)?.let { app ->
            runCatching { FirebaseAuth.getInstance(app) }.getOrNull()
        }

    fun getFirestoreOrNull(context: Context): FirebaseFirestore? =
        getAppOrNull(context)?.let { app ->
            runCatching {
                FirebaseFirestore.getInstance(app).also { db ->
                    runCatching {
                        db.firestoreSettings = firestoreSettings {
                            setLocalCacheSettings(persistentCacheSettings {})
                        }
                    }
                }
            }.getOrNull()
        }

    fun isNetworkAvailable(context: Context): Boolean = runCatching {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)
}
