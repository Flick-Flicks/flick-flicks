package app.flickflicks.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.functions.FirebaseFunctions
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.tasks.await

internal class FirebaseServices(app: FirebaseApp, emulatorHost: String? = null) {
    val isLocal = emulatorHost != null
    val auth: FirebaseAuth = FirebaseAuth.getInstance(app).apply {
        emulatorHost?.let { useEmulator(it, 9099) }
    }
    val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(app).apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
        emulatorHost?.let { useEmulator(it, 8181) }
    }
    private val functions = FirebaseFunctions.getInstance(app, if (isLocal) "us-central1" else "asia-northeast3").apply {
        emulatorHost?.let { useEmulator(it, 5001) }
    }

    suspend fun call(name: String, data: Map<String, Any>, timeoutSeconds: Long? = null): Map<*, *> {
        val callable = functions.getHttpsCallable(name)
        if (timeoutSeconds != null) callable.setTimeout(timeoutSeconds, TimeUnit.SECONDS)
        return callable.call(data).await().data as Map<*, *>
    }

    companion object {
        const val EMULATOR_APP = "flick-local"
        const val EMULATOR_HOST = "10.0.2.2"

        fun localApp(context: Context, name: String): FirebaseApp {
            val options = FirebaseOptions.Builder()
                .setProjectId("demo-flick-flicks")
                .setApplicationId("1:1234567890:android:aaaaaaaaaaaaaaaa")
                .setApiKey("A" + "a".repeat(38))
                .build()
            return FirebaseApp.initializeApp(context, options, name)
        }
    }
}
