package io.summerwarrior.loreweaver.data.repository

import android.content.Context
import android.util.Log
import io.summerwarrior.loreweaver.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

/**
 * Centralized Firestore initialization and instance provider for LoreWeaver.
 * Always binds to the provisioned named database ID from R.string.firestore_database_id.
 */
object FirestoreInitializer {
    private const val TAG = "FirestoreInitializer"

    @Volatile
    private var configuredDatabaseId: String? = null

    fun getDatabaseId(context: Context): String {
        val appContext = context.applicationContext
        return appContext.getString(R.string.firestore_database_id)
    }

    fun getInstance(context: Context): FirebaseFirestore {
        val appContext = context.applicationContext
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        val databaseId = getDatabaseId(appContext)
        val firestore = FirebaseFirestore.getInstance(databaseId)

        if (configuredDatabaseId != databaseId) {
            synchronized(this) {
                if (configuredDatabaseId != databaseId) {
                    try {
                        val settings = FirebaseFirestoreSettings.Builder(firestore.firestoreSettings)
                            .setLocalCacheSettings(
                                PersistentCacheSettings.newBuilder()
                                    .build()
                            )
                            .build()
                        firestore.firestoreSettings = settings
                        configuredDatabaseId = databaseId
                        Log.d(TAG, "Initialized Firestore instance for database: $databaseId")
                    } catch (e: IllegalStateException) {
                        // Firestore instance was already started; safe to continue using existing settings
                        configuredDatabaseId = databaseId
                        Log.d(TAG, "Firestore instance already active for database: $databaseId")
                    } catch (e: Exception) {
                        Log.w(TAG, "Could not apply custom cache settings for $databaseId: ${e.message}")
                    }
                }
            }
        }
        return firestore
    }
}
