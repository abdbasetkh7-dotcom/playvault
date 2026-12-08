package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.GameRepository
import com.example.model.Game
import com.example.model.GameCategory
import com.example.model.GameDraft
import com.example.model.UiState
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassTopBar
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IridescentViolet
import com.example.viewmodel.AdminActionState
import com.example.viewmodel.StoreViewModel

@Composable
fun AdminDashboardScreen(
    viewModel: StoreViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gamesState by viewModel.gamesState.collectAsStateWithLifecycle()
    val adminActionState by viewModel.adminActionState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var editingGame by remember { mutableStateOf<Game?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var gamePendingDelete by remember { mutableStateOf<Game?>(null) }

    LaunchedEffect(adminActionState) {
        when (val state = adminActionState) {
            is AdminActionState.Success -> {
                showCreateDialog = false
                editingGame = null
                snackbarHostState.showSnackbar(state.message)
                viewModel.clearAdminActionState()
            }
            is AdminActionState.Error -> {
                snackbarHostState.showSnackbar(state.message)
                viewModel.clearAdminActionState()
            }
            else -> Unit
        }
    }

    LiquidGlassBackdrop(modifier = modifier) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                LiquidGlassTopBar(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                    navigationIcon = {
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.testTag("admin_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to store",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.admin_dashboard),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                )
            },
            floatingActionButton = {
                if (viewModel.isAdmin) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(ElectricCyan, IridescentViolet)
                                )
                            )
                            .border(
                                width = 1.5.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.78f),
                                        Color.White.copy(alpha = 0.20f)
                                    )
                                ),
                                shape = RoundedCornerShape(22.dp)
                            )
                            .clickable { showCreateDialog = true }
                            .testTag("admin_add_game_fab"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.add_game),
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        ) { innerPadding ->
            if (!viewModel.isAdmin) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassCard(shape = RoundedCornerShape(28.dp)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "Admin access is restricted.",
                                style = MaterialTheme.typography.titleMedium
                            )
                            LiquidGlassButton(onClick = onBackClick) {
                                Text("Return to Store", color = Color.White)
                            }
                        }
                    }
                }
                return@Scaffold
            }

            val games = (gamesState as? UiState.Success)?.data.orEmpty()

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    LiquidGlassCard(
                        shape = RoundedCornerShape(26.dp),
                        elevated = true,
                        tintColor = ElectricCyan,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .border(
                                        1.dp,
                                        Color.White.copy(alpha = 0.40f),
                                        RoundedCornerShape(16.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Catalog Manager",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${games.size} published ${if (games.size == 1) "game" else "games"} • ${viewModel.currentUserEmail.orEmpty()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                when (gamesState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Text(
                                text = (gamesState as UiState.Error).message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (games.isEmpty()) {
                            item {
                                LiquidGlassCard(
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    contentPadding = PaddingValues(24.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "No games in catalog yet",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Tap the + button to publish your first Android game APK.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else {
                            items(games, key = { it.id }) { game ->
                                AdminGameRowCard(
                                    game = game,
                                    onEditClick = { editingGame = game },
                                    onDeleteClick = { gamePendingDelete = game }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        GameEditorDialog(
            initialGame = null,
            isSaving = adminActionState is AdminActionState.Saving,
            onDismiss = { showCreateDialog = false },
            onSave = { draft -> viewModel.addGame(draft) }
        )
    }

    editingGame?.let { target ->
        GameEditorDialog(
            initialGame = target,
            isSaving = adminActionState is AdminActionState.Saving,
            onDismiss = { editingGame = null },
            onSave = { draft -> viewModel.updateGame(target.id, draft) }
        )
    }

    gamePendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { gamePendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.confirm_delete_title)) },
            text = {
                Text(stringResource(R.string.confirm_delete_message, target.title))
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteGame(target)
                        gamePendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.delete_game))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { gamePendingDelete = null },
                    modifier = Modifier.testTag("cancel_delete_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminGameRowCard(
    game: Game,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_game_row_${game.id}"),
        shape = RoundedCornerShape(22.dp),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GameIconThumbnail(
                iconUrl = game.iconUrl,
                title = game.title,
                sizeDp = 52
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = game.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                CircleShape
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = game.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "v${game.version} • ${game.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(
                onClick = onEditClick,
                modifier = Modifier.testTag("edit_game_${game.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.edit_game),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.testTag("delete_game_${game.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.delete_game),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameEditorDialog(
    initialGame: Game?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (GameDraft) -> Unit,
) {
    val isDark = isSystemInDarkTheme()
    var title by remember(initialGame) { mutableStateOf(initialGame?.title.orEmpty()) }
    var category by remember(initialGame) {
        mutableStateOf(
            initialGame?.let { GameCategory.fromLabel(it.category) } ?: GameCategory.ACTION
        )
    }
    var version by remember(initialGame) { mutableStateOf(initialGame?.version.orEmpty()) }
    var size by remember(initialGame) { mutableStateOf(initialGame?.size.orEmpty()) }
    var description by remember(initialGame) { mutableStateOf(initialGame?.description.orEmpty()) }
    var iconUrl by remember(initialGame) { mutableStateOf(initialGame?.iconUrl.orEmpty()) }
    var screenshotsText by remember(initialGame) {
        mutableStateOf(initialGame?.screenshotUrls?.joinToString("\n").orEmpty())
    }
    var apkUrl by remember(initialGame) { mutableStateOf(initialGame?.apkDownloadUrl.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.White.copy(alpha = if (isDark) 0.08f else 0.72f),
        unfocusedContainerColor = Color.White.copy(alpha = if (isDark) 0.05f else 0.55f),
        focusedBorderColor = ElectricCyan,
        unfocusedBorderColor = Color.White.copy(alpha = if (isDark) 0.25f else 0.75f)
    )

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogShape = RoundedCornerShape(30.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .widthIn(max = 560.dp)
                .clip(dialogShape)
                .background(
                    Brush.verticalGradient(
                        colors = if (isDark) {
                            listOf(
                                Color(0xEB15203B),
                                Color(0xF20B1224)
                            )
                        } else {
                            listOf(
                                Color(0xF5FFFFFF),
                                Color(0xEBEDF4FF)
                            )
                        }
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.45f else 0.95f),
                            ElectricCyan.copy(alpha = 0.30f)
                        )
                    ),
                    shape = dialogShape
                )
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (initialGame == null) stringResource(R.string.add_game)
                    else stringResource(R.string.edit_game),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Game Title *") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_input_title")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Category *",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GameCategory.entries.forEach { entry ->
                            LiquidGlassPill(
                                selected = category == entry,
                                onClick = { category = entry },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("admin_category_${entry.label.lowercase()}")
                            ) {
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = version,
                        onValueChange = { version = it; validationError = null },
                        label = { Text("Version *") },
                        placeholder = { Text("1.0.0") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_input_version")
                    )
                    OutlinedTextField(
                        value = size,
                        onValueChange = { size = it; validationError = null },
                        label = { Text("APK Size *") },
                        placeholder = { Text("42.5 MB") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("admin_input_size")
                    )
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; validationError = null },
                    label = { Text("Description *") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_input_description")
                )

                OutlinedTextField(
                    value = iconUrl,
                    onValueChange = { iconUrl = it; validationError = null },
                    label = { Text("Icon URL (https://...) *") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_input_icon_url")
                )

                OutlinedTextField(
                    value = screenshotsText,
                    onValueChange = { screenshotsText = it; validationError = null },
                    label = { Text("Screenshot URLs (one per line, max 10)") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_input_screenshots")
                )

                OutlinedTextField(
                    value = apkUrl,
                    onValueChange = { apkUrl = it; validationError = null },
                    label = { Text("APK Download URL (https://...) *") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_input_apk_url")
                )

                validationError?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("admin_form_error")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    LiquidGlassButton(
                        onClick = {
                            val screenshotList = screenshotsText
                                .split('\n', ',')
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }

                            val draft = GameDraft(
                                title = title,
                                category = category,
                                version = version,
                                size = size,
                                description = description,
                                iconUrl = iconUrl,
                                screenshotUrls = screenshotList,
                                apkDownloadUrl = apkUrl
                            )
                            try {
                                val validated = GameRepository.validateDraft(draft)
                                onSave(validated)
                            } catch (e: IllegalArgumentException) {
                                validationError = e.message ?: "Please check all required fields."
                            }
                        },
                        enabled = !isSaving,
                        height = 48.dp,
                        modifier = Modifier.testTag("admin_save_game_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = if (initialGame == null) "Publish Game" else "Save Changes",
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
