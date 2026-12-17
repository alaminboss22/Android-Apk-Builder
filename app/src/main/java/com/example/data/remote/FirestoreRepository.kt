package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val BOOTSTRAP_ADMIN_EMAIL = "alaminboss2274@gmail.com"

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required for cloud operations.")
    }

    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        return try {
            val doc = db.collection("admins").document(user.uid).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/${user.uid}")
            false
        }
    }

    fun observeGlobalProviders(): Flow<List<FirestoreProviderConfig>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("providers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreProviderConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, "providers", uid)
                    throw error
                }
        )
    }

    fun observeGlobalModels(): Flow<List<FirestoreAiModel>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("models")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreAiModel::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, "models", uid)
                    throw error
                }
        )
    }

    fun observeAppSettings(): Flow<FirestoreAppSettings?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("app_settings").document("global")
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        FirestoreAppSettings::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, "app_settings/global", uid)
                    throw error
                }
        )
    }

    fun observeUserApiConfigs(userId: String): Flow<List<FirestoreUserApiConfig>> = flow {
        require(userId.isNotBlank()) { "User ID required" }
        val path = "users/$userId/user_api_configs"
        emitAll(
            db.collection("users").document(userId).collection("user_api_configs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreUserApiConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUserConversations(userId: String): Flow<List<FirestoreCloudConversation>> = flow {
        require(userId.isNotBlank()) { "User ID required" }
        val path = "users/$userId/conversations"
        emitAll(
            db.collection("users").document(userId).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreCloudConversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUsageLogs(isAdmin: Boolean, userId: String): Flow<List<FirestoreUsageLog>> = flow {
        require(userId.isNotBlank()) { "User ID required" }
        val query = if (isAdmin) {
            db.collection("usage_logs").orderBy("createdAt", Query.Direction.DESCENDING).limit(100)
        } else {
            db.collection("usage_logs")
                .whereEqualTo("userId", userId)
                .limit(100)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreUsageLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, "usage_logs", userId)
                    throw error
                }
        )
    }

    suspend fun recordUsageLog(
        module: String,
        provider: String,
        model: String,
        estimatedTokens: Int,
        status: String,
        latencyMs: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val docRef = db.collection("usage_logs").document()
        return try {
            val payload = mapOf(
                "userId" to uid,
                "module" to module.take(20),
                "provider" to provider.take(60),
                "model" to model.take(100),
                "estimatedTokens" to estimatedTokens.coerceIn(0, 500_000),
                "status" to if (status == "ERROR") "ERROR" else "SUCCESS",
                "latencyMs" to latencyMs.coerceIn(0L, 300_000L),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncUserApiConfig(
        configId: String,
        providerName: String,
        providerType: String,
        baseUrl: String,
        modelName: String,
        maskedKey: String,
        enabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val safeId = sanitizeDocId(configId)
        val docRef = db.collection("users").document(uid)
            .collection("user_api_configs").document(safeId)
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "providerName" to providerName.take(60).ifBlank { "Custom Provider" },
                        "providerType" to providerType.take(40).ifBlank { "CUSTOM" },
                        "baseUrl" to baseUrl.take(300).ifBlank { "https://api.example.com/v1" },
                        "modelName" to modelName.take(100).ifBlank { "default-model" },
                        "maskedKey" to maskedKey.take(40).ifBlank { "****" },
                        "enabled" to enabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "providerName" to providerName.take(60).ifBlank { "Custom Provider" },
                        "providerType" to providerType.take(40).ifBlank { "CUSTOM" },
                        "baseUrl" to baseUrl.take(300).ifBlank { "https://api.example.com/v1" },
                        "modelName" to modelName.take(100).ifBlank { "default-model" },
                        "maskedKey" to maskedKey.take(40).ifBlank { "****" },
                        "enabled" to enabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserApiConfig(configId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val docRef = db.collection("users").document(uid)
            .collection("user_api_configs").document(sanitizeDocId(configId))
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncConversation(
        conversationId: String,
        title: String,
        modelId: String,
        providerName: String,
        previewText: String,
        messageCount: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val docRef = db.collection("users").document(uid)
            .collection("conversations").document(sanitizeDocId(conversationId))
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to title.take(120).ifBlank { "AI Chat" },
                        "modelId" to modelId.take(100).ifBlank { "gemini-4-hydrogen" },
                        "providerName" to providerName.take(60).ifBlank { "Google Gemini" },
                        "previewText" to previewText.take(500),
                        "messageCount" to messageCount.coerceIn(0, 5000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to title.take(120).ifBlank { "AI Chat" },
                        "modelId" to modelId.take(100).ifBlank { "gemini-4-hydrogen" },
                        "providerName" to providerName.take(60).ifBlank { "Google Gemini" },
                        "previewText" to previewText.take(500),
                        "messageCount" to messageCount.coerceIn(0, 5000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- ADMIN MUTATIONS ---

    suspend fun upsertGlobalProvider(
        providerId: String,
        name: String,
        providerType: String,
        baseUrl: String,
        enabled: Boolean,
        defaultProvider: Boolean
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("providers").document(sanitizeDocId(providerId))
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "name" to name.take(60).ifBlank { "Provider" },
                        "providerType" to providerType,
                        "baseUrl" to baseUrl.take(300),
                        "enabled" to enabled,
                        "defaultProvider" to defaultProvider,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "name" to name.take(60).ifBlank { "Provider" },
                        "providerType" to providerType,
                        "baseUrl" to baseUrl.take(300),
                        "enabled" to enabled,
                        "defaultProvider" to defaultProvider,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteGlobalProvider(providerId: String): Result<Unit> {
        val docRef = db.collection("providers").document(sanitizeDocId(providerId))
        return try {
            requireUserId()
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun upsertGlobalModel(
        docId: String,
        providerId: String,
        modelId: String,
        displayName: String,
        category: String,
        enabled: Boolean,
        supportsVision: Boolean,
        supportsThinking: Boolean
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("models").document(sanitizeDocId(docId))
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "providerId" to providerId.take(128),
                        "modelId" to modelId.take(100),
                        "displayName" to displayName.take(80),
                        "category" to category,
                        "enabled" to enabled,
                        "supportsVision" to supportsVision,
                        "supportsThinking" to supportsThinking,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "providerId" to providerId.take(128),
                        "modelId" to modelId.take(100),
                        "displayName" to displayName.take(80),
                        "category" to category,
                        "enabled" to enabled,
                        "supportsVision" to supportsVision,
                        "supportsThinking" to supportsThinking,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveAppSettings(
        appName: String,
        tagline: String,
        defaultProviderId: String,
        defaultModelId: String,
        maintenanceMode: Boolean,
        allowGuestMode: Boolean,
        rateLimitPerMinute: Int
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("app_settings").document("global")
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "appName" to appName.take(60).ifBlank { "AI MATRIX" },
                        "tagline" to tagline.take(120).ifBlank { "One Matrix. Many Possibilities." },
                        "defaultProviderId" to defaultProviderId.take(128).ifBlank { "prov_gemini" },
                        "defaultModelId" to defaultModelId.take(100).ifBlank { "gemini-4-hydrogen" },
                        "maintenanceMode" to maintenanceMode,
                        "allowGuestMode" to allowGuestMode,
                        "rateLimitPerMinute" to rateLimitPerMinute.coerceIn(1, 1000),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "appName" to appName.take(60).ifBlank { "AI MATRIX" },
                        "tagline" to tagline.take(120).ifBlank { "One Matrix. Many Possibilities." },
                        "defaultProviderId" to defaultProviderId.take(128).ifBlank { "prov_gemini" },
                        "defaultModelId" to defaultModelId.take(100).ifBlank { "gemini-4-hydrogen" },
                        "maintenanceMode" to maintenanceMode,
                        "allowGuestMode" to allowGuestMode,
                        "rateLimitPerMinute" to rateLimitPerMinute.coerceIn(1, 1000),
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(128)
        return cleaned.ifBlank { "item_${System.currentTimeMillis()}" }
    }
}
