package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class GameCategory(val label: String) {
    ACTION("Action"),
    PUZZLE("Puzzle"),
    ARCADE("Arcade"),
    RACING("Racing"),
    STRATEGY("Strategy");

    companion object {
        fun fromLabel(raw: String): GameCategory =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: ACTION
    }
}

@Keep
@IgnoreExtraProperties
data class Game(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = GameCategory.ACTION.label,
    val version: String = "",
    val size: String = "",
    val description: String = "",
    val iconUrl: String = "",
    val screenshotUrls: List<String> = emptyList(),
    val apkDownloadUrl: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class GameDraft(
    val title: String = "",
    val category: GameCategory = GameCategory.ACTION,
    val version: String = "",
    val size: String = "",
    val description: String = "",
    val iconUrl: String = "",
    val screenshotUrls: List<String> = emptyList(),
    val apkDownloadUrl: String = "",
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
