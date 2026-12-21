package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DateTimeUtil
import com.example.data.JournalPage
import com.example.data.MediaAttachment
import com.example.data.MediaAttachmentType
import com.example.data.PaperType
import com.example.data.SummaryUiState
import com.example.data.UserProfile
import com.example.ui.components.LocationPickerSheet
import com.example.ui.components.PhysicalPaperBackground
import com.example.ui.theme.LocalJournalColors
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.PaperInkDark
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebookScreen(
    profile: UserProfile?,
    pages: List<JournalPage>,
    activePageId: String?,
    isSaving: Boolean,
    summaryState: SummaryUiState,
    onCreateNewPage: (PaperType) -> Unit,
    onSelectPage: (String) -> Unit,
    onAutoSavePage: (JournalPage, String, String, PaperType, List<String>, List<MediaAttachment>) -> Unit,
    onSavePageImmediate: (JournalPage, String, String, PaperType, List<String>, List<MediaAttachment>, Boolean) -> Unit,
    onSaveLocation: (pageId: String, lat: Double, lng: Double, name: String, address: String) -> Unit,
    onDeletePage: (String) -> Unit,
    onSummarizePage: (JournalPage, String, String) -> Unit,
    onResetSummary: () -> Unit,
    onOpenDrawingForPage: (JournalPage) -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val journalColors = LocalJournalColors.current
    val scope = rememberCoroutineScope()

    // Realistic book-opening leather cover animation on entering Notebook
    var coverOpened by remember { mutableStateOf(false) }
    var showCoverOverlay by remember { mutableStateOf(true) }
    val coverRotation by animateFloatAsState(
        targetValue = if (coverOpened) -115f else 0f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "book_cover_open"
    )
    LaunchedEffect(Unit) {
        delay(120L)
        coverOpened = true
        delay(680L)
        showCoverOverlay = false
    }

    if (pages.isEmpty()) {
        EmptyNotebookState(
            remainingPages = profile?.remainingPages ?: 100L,
            onCreateFirstPage = { onCreateNewPage(PaperType.LINED) }
        )
        return
    }

    val initialIndex = remember(pages, activePageId) {
        val found = pages.indexOfFirst { it.id == activePageId }
        if (found >= 0) found else pages.lastIndex
    }
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { pages.size })

    LaunchedEffect(activePageId, pages.size) {
        if (activePageId != null) {
            val idx = pages.indexOfFirst { it.id == activePageId }
            if (idx >= 0 && idx != pagerState.currentPage) {
                pagerState.animateScrollToPage(idx)
            }
        }
    }

    LaunchedEffect(pagerState.currentPage, pages) {
        pages.getOrNull(pagerState.currentPage)?.let { current ->
            if (current.id != activePageId) {
                onSelectPage(current.id)
            }
        }
    }

    var showJumpDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showLocationSheet by remember { mutableStateOf(false) }
    var showSummarySheet by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var currentDraftTitle by remember { mutableStateOf("") }
    var currentDraftContent by remember { mutableStateOf("") }

    val currentPage = pages.getOrNull(pagerState.currentPage) ?: pages.first()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        journalColors.spineDark.copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Notebook Control Ribbon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = { showJumpDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, journalColors.gold.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("jump_to_page_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Numbers,
                                contentDescription = strings.goToPage,
                                tint = journalColors.gold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${strings.pageNumberLabel} ${currentPage.pageNumber} / ${pages.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isSaving) strings.savingStatus else "${strings.savedStatus} ✓",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSaving) journalColors.gold else journalColors.sage
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.testTag("delete_page_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = strings.deletePageTitle,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onCreateNewPage(currentPage.paperStyle) },
                        modifier = Modifier.testTag("notebook_add_page_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = strings.newPage,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Realistic HorizontalPager with 3D Page-Turn Perspective Transform
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("notebook_pager")
                ) { index ->
                    val page = pages[index]
                    val pageOffset = (pagerState.currentPage - index) + pagerState.currentPageOffsetFraction

                    PhysicalNotebookPageCard(
                        page = page,
                        isCurrent = index == pagerState.currentPage,
                        pageOffset = pageOffset,
                        onDraftChanged = { title, content ->
                            if (index == pagerState.currentPage) {
                                currentDraftTitle = title
                                currentDraftContent = content
                            }
                        },
                        onAutoSave = { title, content, paper, tags, media ->
                            onAutoSavePage(page, title, content, paper, tags, media)
                        },
                        onSaveImmediate = { title, content, paper, tags, media, photoAdded ->
                            onSavePageImmediate(page, title, content, paper, tags, media, photoAdded)
                        },
                        onOpenLocationPicker = { showLocationSheet = true },
                        onOpenTagDialog = { showTagDialog = true },
                        onOpenDrawingForPage = { onOpenDrawingForPage(page) }
                    )
                }

                // Side-Mounted AI Summary Button (Özet Tuşu) on Right Margin of Every Page
                Surface(
                    onClick = {
                        showSummarySheet = true
                        onSummarizePage(
                            currentPage,
                            currentDraftContent.ifBlank { currentPage.content },
                            currentDraftTitle.ifBlank { currentPage.title }
                        )
                    },
                    shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.5.dp, journalColors.gold),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(bottom = 24.dp)
                        .testTag("page_ai_summary_button")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = strings.aiSummaryButton,
                            tint = journalColors.gold,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.aiSummaryButton,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Bottom Page Turn Arrow Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (pagerState.currentPage > 0) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                    },
                    enabled = pagerState.currentPage > 0,
                    modifier = Modifier.testTag("prev_page_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Önceki Sayfa"
                    )
                }
                Text(
                    text = "${strings.statAvailablePages}: ${profile?.remainingPages ?: 0}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(
                    onClick = {
                        if (pagerState.currentPage < pages.lastIndex) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                    enabled = pagerState.currentPage < pages.lastIndex,
                    modifier = Modifier.testTag("next_page_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Sonraki Sayfa"
                    )
                }
            }
        }

        // 3D Leather Cover Opening Animation Overlay
        AnimatedVisibility(
            visible = showCoverOverlay,
            exit = fadeOut(tween(220))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationY = coverRotation
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        cameraDistance = 14f * density
                    }
                    .padding(12.dp)
                    .shadow(16.dp, RoundedCornerShape(24.dp))
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_journal_cover_1797868285505),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    // Direct Page Jump Dialog
    if (showJumpDialog) {
        var inputText by remember { mutableStateOf(currentPage.pageNumber.toString()) }
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text(strings.goToPage) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("1 - ${pages.size}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val targetNum = inputText.toIntOrNull()
                    if (targetNum != null) {
                        val byNumber = pages.indexOfFirst { it.pageNumber.toInt() == targetNum }
                        val idx = if (byNumber >= 0) byNumber else (targetNum - 1).coerceIn(0, pages.lastIndex)
                        scope.launch { pagerState.animateScrollToPage(idx) }
                    }
                    showJumpDialog = false
                }) {
                    Text(strings.goToPage)
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) { Text(strings.cancelAction) }
            }
        )
    }

    // Delete Page Confirmation
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(strings.deletePageTitle) },
            text = { Text(strings.deletePageWarning) },
            confirmButton = {
                Button(onClick = {
                    showDeleteDialog = false
                    onDeletePage(currentPage.id)
                }) {
                    Text(strings.deleteAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(strings.cancelAction) }
            }
        )
    }

    // Add Tag Dialog
    if (showTagDialog) {
        var newTag by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text(strings.addTag) },
            text = {
                OutlinedTextField(
                    value = newTag,
                    onValueChange = { newTag = it.take(28) },
                    placeholder = { Text("seyahat, anı, huzur...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val cleaned = newTag.trim()
                    if (cleaned.isNotEmpty()) {
                        val updatedTags = (currentPage.tags + cleaned).distinct().take(20)
                        onSavePageImmediate(
                            currentPage,
                            currentDraftTitle.ifBlank { currentPage.title },
                            currentDraftContent.ifBlank { currentPage.content },
                            currentPage.paperStyle,
                            updatedTags,
                            currentPage.parsedMedia,
                            false
                        )
                    }
                    showTagDialog = false
                }) {
                    Text(strings.saveAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTagDialog = false }) { Text(strings.cancelAction) }
            }
        )
    }

    // Google Maps Location Picker Bottom Sheet
    if (showLocationSheet) {
        LocationPickerSheet(
            initialLat = currentPage.locationLat,
            initialLng = currentPage.locationLng,
            initialName = currentPage.locationName,
            initialAddress = currentPage.locationAddress,
            onDismiss = { showLocationSheet = false },
            onLocationSelected = { lat, lng, name, address ->
                showLocationSheet = false
                onSaveLocation(currentPage.id, lat, lng, name, address)
            }
        )
    }

    // Low-Latency Single-Page AI Summary Bottom Sheet
    if (showSummarySheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showSummarySheet = false
                onResetSummary()
            },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = journalColors.gold
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${strings.aiSummaryTitle} • #${currentPage.pageNumber}",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    IconButton(onClick = {
                        onSummarizePage(
                            currentPage,
                            currentDraftContent.ifBlank { currentPage.content },
                            currentDraftTitle.ifBlank { currentPage.title }
                        )
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = strings.aiSummaryRetry)
                    }
                }

                when (summaryState) {
                    is SummaryUiState.Idle, is SummaryUiState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(strings.aiSummaryLoading, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    is SummaryUiState.Streaming -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, journalColors.gold.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = summaryState.text,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFontFamily),
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    is SummaryUiState.Success -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, journalColors.sage.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = summaryState.text,
                                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = LoraFontFamily),
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }

                    is SummaryUiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = summaryState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Button(onClick = {
                                    onSummarizePage(
                                        currentPage,
                                        currentDraftContent.ifBlank { currentPage.content },
                                        currentDraftTitle.ifBlank { currentPage.title }
                                    )
                                }) {
                                    Text(strings.aiSummaryRetry)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhysicalNotebookPageCard(
    page: JournalPage,
    isCurrent: Boolean,
    pageOffset: Float,
    onDraftChanged: (String, String) -> Unit,
    onAutoSave: (String, String, PaperType, List<String>, List<MediaAttachment>) -> Unit,
    onSaveImmediate: (String, String, PaperType, List<String>, List<MediaAttachment>, Boolean) -> Unit,
    onOpenLocationPicker: () -> Unit,
    onOpenTagDialog: () -> Unit,
    onOpenDrawingForPage: () -> Unit
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val journalColors = LocalJournalColors.current
    val context = LocalContext.current

    var title by remember(page.id) { mutableStateOf(page.title) }
    var content by remember(page.id) { mutableStateOf(page.content) }
    var paperType by remember(page.id) { mutableStateOf(page.paperStyle) }
    var tags by remember(page.id) { mutableStateOf(page.tags) }
    var mediaItems by remember(page.id) { mutableStateOf(page.parsedMedia) }

    LaunchedEffect(page.tags, page.mediaItems, page.paperType) {
        tags = page.tags
        mediaItems = page.parsedMedia
        paperType = page.paperStyle
    }

    LaunchedEffect(isCurrent, title, content) {
        if (isCurrent) onDraftChanged(title, content)
    }

    // Zero-permission Android Photo Picker (JPG, JPEG, PNG, WEBP, MP4 & supported Android video)
    val photoVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Non-persistable URI still viewable in current session
            }
            val mime = context.contentResolver.getType(uri).orEmpty()
            val type = if (mime.startsWith("video/")) MediaAttachmentType.VIDEO else MediaAttachmentType.PHOTO
            val name = queryFileName(context, uri) ?: if (type == MediaAttachmentType.VIDEO) "Video" else "Fotoğraf"
            val updated = mediaItems + MediaAttachment(
                type = type.name,
                uri = uri.toString(),
                name = name,
                addedAtMillis = System.currentTimeMillis()
            )
            mediaItems = updated
            onSaveImmediate(title, content, paperType, tags, updated, type == MediaAttachmentType.PHOTO)
        }
    }

    // Zero-permission Storage Access Framework document picker for attached files
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            val name = queryFileName(context, uri) ?: "Belge"
            val updated = mediaItems + MediaAttachment(
                type = MediaAttachmentType.FILE.name,
                uri = uri.toString(),
                name = name,
                addedAtMillis = System.currentTimeMillis()
            )
            mediaItems = updated
            onSaveImmediate(title, content, paperType, tags, updated, false)
        }
    }

    // 3D Page-Turning Perspective GraphicsLayer
    val clampedOffset = pageOffset.coerceIn(-1f, 1f)
    Card(
        shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 22.dp, bottomEnd = 22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = BorderStroke(1.dp, Color(0xFFBBA88E)),
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                cameraDistance = 16f * density
                transformOrigin = TransformOrigin(0f, 0.5f)
                rotationY = clampedOffset * -28f
                val scale = 1f - (abs(clampedOffset) * 0.04f)
                scaleX = scale
                scaleY = scale
                alpha = 1f - (abs(clampedOffset) * 0.18f)
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            PhysicalPaperBackground(paperType = paperType)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 40.dp, end = 48.dp, top = 16.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Automatic Date, Weekday, Time & Elapsed Years Stamp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = DateTimeUtil.formatFullDateTime(page.createdAtMillis, language),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF5A4634),
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = DateTimeUtil.formatElapsedYears(page.createdAtMillis, language),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8C5A3C),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF8C5A3C).copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "#${page.pageNumber}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF5A3722),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Paper Texture Switcher Ribbon
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val paperLabels = listOf(
                        PaperType.LINED to strings.paperLined,
                        PaperType.GRID to strings.paperGrid,
                        PaperType.DOTTED to strings.paperDotted,
                        PaperType.BLANK to strings.paperBlank,
                        PaperType.VINTAGE to strings.paperVintage
                    )
                    items(paperLabels) { (type, label) ->
                        FilterChip(
                            selected = paperType == type,
                            onClick = {
                                paperType = type
                                onSaveImmediate(title, content, type, tags, mediaItems, false)
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // Page Title Field (Editorial Serif Ink)
                BasicTextField(
                    value = title,
                    onValueChange = { next ->
                        title = next.take(200)
                        onAutoSave(title, content, paperType, tags, mediaItems)
                    },
                    textStyle = TextStyle(
                        fontFamily = PlayfairDisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        color = PaperInkDark
                    ),
                    cursorBrush = SolidColor(Color(0xFF8C5A3C)),
                    decorationBox = { inner ->
                        if (title.isEmpty()) {
                            Text(
                                text = strings.pageTitleHint,
                                style = TextStyle(
                                    fontFamily = PlayfairDisplayFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 24.sp,
                                    color = Color(0xFF9C8B78)
                                )
                            )
                        }
                        inner()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("page_title_input")
                )

                HorizontalDivider(color = Color(0xFFD3C3AC))

                // Saved Google Maps Location Badge (with timestamp & elapsed years!)
                if (page.hasLocation) {
                    Surface(
                        onClick = onOpenLocationPicker,
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1B2A4A).copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, Color(0xFF8C5A3C).copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF8C5A3C),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = page.locationName.orEmpty().ifBlank { "Kaydedilen Konum" },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PaperInkDark
                                )
                                if (!page.locationAddress.isNullOrBlank()) {
                                    Text(
                                        text = page.locationAddress,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF5A4634),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val locTime = page.locationSavedAtMillis ?: page.createdAtMillis
                                Text(
                                    text = "${DateTimeUtil.formatFullDateTime(locTime, language)} • ${DateTimeUtil.formatElapsedYears(locTime, language)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF8C5A3C)
                                )
                            }
                        }
                    }
                }

                // Journal Body Writing Surface
                BasicTextField(
                    value = content,
                    onValueChange = { next ->
                        content = next.take(50000)
                        onAutoSave(title, content, paperType, tags, mediaItems)
                    },
                    textStyle = TextStyle(
                        fontFamily = LoraFontFamily,
                        fontSize = 16.sp,
                        lineHeight = 28.sp,
                        color = PaperInkDark
                    ),
                    cursorBrush = SolidColor(Color(0xFF1B2A4A)),
                    decorationBox = { inner ->
                        Box(modifier = Modifier.height(220.dp)) {
                            if (content.isEmpty()) {
                                Text(
                                    text = strings.pageContentHint,
                                    style = TextStyle(
                                        fontFamily = LoraFontFamily,
                                        fontSize = 16.sp,
                                        lineHeight = 28.sp,
                                        color = Color(0xFF9C8B78)
                                    )
                                )
                            }
                            inner()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("page_content_input")
                )

                // Cached AI Summary Preview (if generated earlier)
                if (!page.lastAiSummary.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFC9A227).copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color(0xFFC9A227).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFF8C6D14),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = strings.aiSummaryTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF5A4634),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = page.lastAiSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = PaperInkDark
                            )
                        }
                    }
                }

                // Tags Strip
                if (tags.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(tags) { tag ->
                            AssistChip(
                                onClick = {
                                    val updated = tags - tag
                                    tags = updated
                                    onSaveImmediate(title, content, paperType, updated, mediaItems, false)
                                },
                                label = { Text("#$tag", color = PaperInkDark) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Etiketi Kaldır",
                                        modifier = Modifier.size(14.dp),
                                        tint = Color(0xFF5A4634)
                                    )
                                }
                            )
                        }
                    }
                }

                // Attached Media Strip (Photos, Videos, Drawings, Files)
                if (mediaItems.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(mediaItems) { item ->
                            MediaAttachmentCard(
                                attachment = item,
                                onRemove = {
                                    val updated = mediaItems.filterNot { it == item }
                                    mediaItems = updated
                                    onSaveImmediate(title, content, paperType, tags, updated, false)
                                }
                            )
                        }
                    }
                }

                // Page Attachment Toolbar
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    item {
                        AssistChip(
                            onClick = {
                                photoVideoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            label = { Text(strings.addPhotoVideo, color = PaperInkDark) },
                            leadingIcon = {
                                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp), tint = journalColors.leather)
                            },
                            modifier = Modifier.testTag("add_photo_video_chip")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onOpenDrawingForPage,
                            label = { Text(strings.addDrawing, color = PaperInkDark) },
                            leadingIcon = {
                                Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(18.dp), tint = journalColors.sage)
                            },
                            modifier = Modifier.testTag("add_drawing_chip")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onOpenLocationPicker,
                            label = { Text(strings.addLocation, color = PaperInkDark) },
                            leadingIcon = {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFFB33B2E))
                            },
                            modifier = Modifier.testTag("add_location_chip")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = { filePicker.launch(arrayOf("*/*")) },
                            label = { Text(strings.addFile, color = PaperInkDark) },
                            leadingIcon = {
                                Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFF1B2A4A))
                            },
                            modifier = Modifier.testTag("add_file_chip")
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onOpenTagDialog,
                            label = { Text(strings.addTag, color = PaperInkDark) },
                            leadingIcon = {
                                Icon(Icons.Filled.Sell, contentDescription = null, modifier = Modifier.size(18.dp), tint = journalColors.gold)
                            },
                            modifier = Modifier.testTag("add_tag_chip")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaAttachmentCard(
    attachment: MediaAttachment,
    onRemove: () -> Unit
) {
    val model: Any = remember(attachment.uri, attachment.attachmentType) {
        if (attachment.attachmentType == MediaAttachmentType.DRAWING && attachment.uri.startsWith("/")) {
            File(attachment.uri)
        } else {
            Uri.parse(attachment.uri)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFD3C3AC)),
        shadowElevation = 2.dp,
        modifier = Modifier.size(width = 112.dp, height = 112.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (attachment.attachmentType) {
                MediaAttachmentType.PHOTO, MediaAttachmentType.DRAWING -> {
                    AsyncImage(
                        model = model,
                        contentDescription = attachment.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                MediaAttachmentType.VIDEO -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF1B2A4A)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.PlayCircle,
                                contentDescription = attachment.name,
                                tint = Color(0xFFE5C76B),
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = attachment.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                        }
                    }
                }

                MediaAttachmentType.FILE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                            contentDescription = attachment.name,
                            tint = Color(0xFF8C5A3C),
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = attachment.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = PaperInkDark,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Kaldır",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyNotebookState(
    remainingPages: Long,
    onCreateFirstPage: () -> Unit
) {
    val strings = LocalAppStrings.current
    val journalColors = LocalJournalColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_journal_cover_1797868285505),
                contentDescription = strings.appTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 180.dp, height = 230.dp)
                    .shadow(12.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
            )
            Text(
                text = strings.noNotesYet,
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "${strings.statAvailablePages}: $remainingPages",
                style = MaterialTheme.typography.titleMedium,
                color = journalColors.gold
            )
            Button(
                onClick = onCreateFirstPage,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("empty_notebook_create_page_button")
            ) {
                Icon(Icons.Filled.MenuBook, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.newPage)
            }
        }
    }
}

private fun queryFileName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    } catch (_: Exception) {
        null
    }
}
