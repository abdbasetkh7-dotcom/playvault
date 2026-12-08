package com.example.data

import android.content.Context
import com.example.R
import com.example.model.Game
import com.example.model.GameCategory
import com.example.model.GameDraft
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    private fun requireAdminUid(): String {
        val user = auth.currentUser
            ?: throw IllegalStateException("Admin must be signed in before modifying games.")
        check(isAdminUser(user)) { "Only verified admin $ADMIN_EMAIL can modify the game catalog." }
        return user.uid
    }

    fun observeGames(): Flow<List<Game>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(GAMES_COLLECTION)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Game::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, GAMES_COLLECTION)
                    }
                    throw error
                }
        )
    }

    suspend fun addGame(draft: GameDraft): Result<String> {
        var docPath = GAMES_COLLECTION
        return try {
            val uid = requireAdminUid()
            val validated = validateDraft(draft)
            val docRef = db.collection(GAMES_COLLECTION).document()
            docPath = docRef.path

            val payload = mapOf(
                "title" to validated.title,
                "category" to validated.category.label,
                "version" to validated.version,
                "size" to validated.size,
                "description" to validated.description,
                "iconUrl" to validated.iconUrl,
                "screenshotUrls" to validated.screenshotUrls,
                "apkDownloadUrl" to validated.apkDownloadUrl,
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateGame(gameId: String, draft: GameDraft): Result<Unit> {
        val docPath = "$GAMES_COLLECTION/$gameId"
        return try {
            requireAdminUid()
            require(gameId.isNotBlank() && ID_REGEX.matches(gameId)) { "Invalid game ID." }
            val validated = validateDraft(draft)

            val docRef = db.collection(GAMES_COLLECTION).document(gameId)
            docRef.update(
                mapOf(
                    "title" to validated.title,
                    "category" to validated.category.label,
                    "version" to validated.version,
                    "size" to validated.size,
                    "description" to validated.description,
                    "iconUrl" to validated.iconUrl,
                    "screenshotUrls" to validated.screenshotUrls,
                    "apkDownloadUrl" to validated.apkDownloadUrl,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteGame(gameId: String): Result<Unit> {
        val docPath = "$GAMES_COLLECTION/$gameId"
        return try {
            requireAdminUid()
            require(gameId.isNotBlank() && ID_REGEX.matches(gameId)) { "Invalid game ID." }
            db.collection(GAMES_COLLECTION).document(gameId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val GAMES_COLLECTION = "games"
        private val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
        private val URL_REGEX = Regex("^https?://.+")

        fun validateDraft(draft: GameDraft): GameDraft {
            val title = draft.title.trim()
            val version = draft.version.trim()
            val size = draft.size.trim()
            val description = draft.description.trim()
            val iconUrl = draft.iconUrl.trim()
            val apkUrl = draft.apkDownloadUrl.trim()
            val screenshots = draft.screenshotUrls.map { it.trim() }.filter { it.isNotEmpty() }

            require(title.length in 1..100) { "Title must be between 1 and 100 characters." }
            require(draft.category in GameCategory.entries) { "Invalid category." }
            require(version.length in 1..32) { "Version must be between 1 and 32 characters." }
            require(size.length in 1..32) { "Size must be between 1 and 32 characters." }
            require(description.length in 1..4000) { "Description must be between 1 and 4000 characters." }
            require(iconUrl.length in 8..1000 && URL_REGEX.matches(iconUrl)) {
                "Icon URL must start with http:// or https:// (max 1000 chars)."
            }
            require(screenshots.size <= 10) { "Maximum 10 screenshots allowed." }
            screenshots.forEachIndexed { idx, url ->
                require(url.length in 8..1000 && URL_REGEX.matches(url)) {
                    "Screenshot URL #${idx + 1} must start with http:// or https://."
                }
            }
            require(apkUrl.length in 8..1000 && URL_REGEX.matches(apkUrl)) {
                "APK Download URL must start with http:// or https:// (max 1000 chars)."
            }

            return draft.copy(
                title = title,
                version = version,
                size = size,
                description = description,
                iconUrl = iconUrl,
                screenshotUrls = screenshots,
                apkDownloadUrl = apkUrl
            )
        }
    }
}
