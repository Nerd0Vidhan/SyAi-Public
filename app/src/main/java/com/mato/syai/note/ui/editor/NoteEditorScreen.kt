package com.mato.syai.note.ui.editor

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke as CanvasStroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.mato.syai.note.domain.editor.EditorState
import com.mato.syai.note.domain.editor.OfflineModelDownloadState
import com.mato.syai.note.domain.editor.PageViewportState
import com.mato.syai.note.domain.local.model.*
import com.mato.syai.utils.GlassEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import com.mato.syai.note.utils.SliderStyled
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlin.math.roundToInt
import java.io.File


private fun getLocalImageModel(context: Context, uriString: String?): Any? {
    if (uriString == null) return null
    if (uriString.startsWith("file:///")) {
        val fileName = uriString.substringAfterLast("/")
        val file = if (uriString.contains("/generated-images/")) {
            File(File(context.filesDir, "generated-images"), fileName)
        } else {
            File(context.filesDir, fileName)
        }
        if (file.exists()) {
            return file
        }
    }
    return uriString
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun NoteEditorScreen(
    noteId: Long,
    viewModel: NoteEditorViewModel = hiltViewModel(),
    onBack: () -> Unit,
    parentNavController: NavController? = null
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val noteTitle by viewModel.noteTitle.collectAsState()
    val listState = rememberLazyListState()
    val imagePicker = rememberImagePicker { uri ->
        val pageIndex = state.currentPageIndex
        viewModel.addImageFromUri(context, pageIndex, uri)
    }
    var showAI by remember { mutableStateOf(false) }
    val modelTargetHandle = remember(noteId) { parentNavController?.currentBackStackEntry?.savedStateHandle }
    val modelTargetFlow = remember(modelTargetHandle) { modelTargetHandle?.getStateFlow("modelTarget", emptyList<String>()) }
    val modelTarget = modelTargetFlow?.collectAsState()?.value.orEmpty()
    var dashboardAction by androidx.compose.runtime.saveable.rememberSaveable(noteId) {
        mutableStateOf(modelTargetHandle?.remove<String>("dashboardAction"))
    }
    LaunchedEffect(dashboardAction) { if (dashboardAction != null) showAI = true }
    var focusedJob by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(modelTarget, state.isLoading, state.noteId, state.content.pages) {
        if (modelTarget.size == 2 && !state.isLoading && state.noteId == noteId) {
            val index = state.content.pages.indexOfFirst { it.pageId == modelTarget[0] }
            if (index >= 0) {
                viewModel.openModelPage(index)
            }
            focusedJob = modelTarget[1]
            showAI = true
            modelTargetHandle?.set("modelTarget", emptyList<String>())
        }
    }
    var showPageSettings by remember { mutableStateOf(false) }
    var showCustomPageDialog by remember { mutableStateOf(false) }
    var expandedInsertIndex by remember { mutableStateOf<Int?>(null) }
    var showToolbar by remember { mutableStateOf(true) }
    var lastInteractionTime by remember {
        mutableLongStateOf(System.currentTimeMillis())
    }

    LaunchedEffect(state.activeTool) {
        if (state.activeTool == ActiveTool.AI_TOOL) {
            showAI = true
        }
    }

    LaunchedEffect(lastInteractionTime, showAI) {

        if (showAI) return@LaunchedEffect

        showToolbar = true

        delay(5000)

        val isStillInactive =
            System.currentTimeMillis() - lastInteractionTime >= 5000

        if (isStillInactive) {
            showToolbar = false
        }
    }


    val pages = state.content.pages
    val current = state.currentPageIndex

    val isImeVisible = WindowInsets.isImeVisible

    var titleField by remember { mutableStateOf(TextFieldValue("")) }

    LaunchedEffect(noteId) {
        viewModel.loadNote(noteId)
    }


    LaunchedEffect(noteTitle) {
        titleField = titleField.copy(
            text = noteTitle,
            selection = TextRange(noteTitle.length)
        )
    }

    LaunchedEffect(state.offlineModelStatusMessage) {
        val message = state.offlineModelStatusMessage ?: return@LaunchedEffect
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(listState, pages.size) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .filter { it.index in pages.indices }
                .minByOrNull { item ->
                    val itemCenter = item.offset + (item.size / 2)
                    val viewportCenter =
                        (listState.layoutInfo.viewportStartOffset + listState.layoutInfo.viewportEndOffset) / 2
                    kotlin.math.abs(itemCenter - viewportCenter)
                }?.index
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect(viewModel::updateCurrentPageIndex)
    }

    LaunchedEffect(state.pendingViewportPageIndex, state.content.pages.size) {
        val targetPage = state.pendingViewportPageIndex ?: return@LaunchedEffect
        if (targetPage !in state.content.pages.indices) return@LaunchedEffect
        listState.animateScrollToItem(targetPage)
        val viewportHeight = listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset
        if (viewportHeight > 0) {
            listState.animateScrollBy(-(viewportHeight * 0.3f))
        }
        viewModel.consumeViewportRequest()
    }

    DisposableEffect(noteId) {
        onDispose {
            viewModel.persistToDisk()
            Log.d("GeneratePreview","Preview Sucess:")
            viewModel.savePreview(noteId = noteId, context = context, content = state.content)
        }
    }

    Scaffold(
        topBar = {
            EditorTopBar(
                titleField = titleField,
                onTitleChange = {
                    titleField = it
                    viewModel.updateTitle(it.text)
                },
                currentPage = state.content.pages.getOrNull(state.currentPageIndex),
                selectedObjectId = state.selectedObjectId,
                isViewOnly = state.isViewOnly,
                onBack = onBack,
                onSelectLayer = viewModel::selectObject,
                onDeleteLayer = { objectId -> viewModel.deleteLayer(state.currentPageIndex, objectId) },
                onToggleViewOnly = { viewModel.toggleViewOnly() },
                onExportPdf = {viewModel.exportToPdf(context)},
                onPageSettings = { showPageSettings = true },
                onPagePreview = { parentNavController?.navigate("page_preview/$noteId") },
                onReorderLayer = { from, to ->
                    viewModel.reorderLayers(state.currentPageIndex, from, to)
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->

        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {

                                awaitPointerEvent()

                                lastInteractionTime = System.currentTimeMillis()

                                if (!showToolbar) {
                                    showToolbar = true
                                }
                            }
                        }
                    }
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .background(MaterialTheme.colorScheme.surface),
                    state = listState,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    contentPadding = PaddingValues(top = 24.dp, bottom = 220.dp)
                ) {
                    itemsIndexed(
                        items = pages,
                        key = { _, page -> page.pageId },
                        contentType = { _, _ -> "note_page" }
                    ) { pageIndex, page ->
                        NotePage(
                            pageIndex = pageIndex,
                            page = page,
                            state = state,
                            viewModel = viewModel,
                            onAnyInteraction = { expandedInsertIndex = null }
                        )

                        val isExpanded = expandedInsertIndex == pageIndex + 1
                        BetweenPagesInsertBar(
                            expanded = isExpanded,
                            onExpand = { expandedInsertIndex = pageIndex + 1 },
                            onDismiss = { expandedInsertIndex = null },
                            onAddA4 = {
                                viewModel.addPageAt(pageIndex + 1, PageSize.A4)
                                expandedInsertIndex = null
                            },
                            onAddA3 = {
                                viewModel.addPageAt(pageIndex + 1, PageSize.A3)
                                expandedInsertIndex = null
                            },
                            onAddCustom = {
                                showCustomPageDialog = true
                                expandedInsertIndex = pageIndex + 1
                            }
                        )
                    }
                }

                val isScrollInProgress = listState.isScrollInProgress
                var showScrollbar by remember { mutableStateOf(false) }

                LaunchedEffect(isScrollInProgress) {
                    if (isScrollInProgress) {
                        showScrollbar = true
                    } else {
                        kotlinx.coroutines.delay(1500)
                        showScrollbar = false
                    }
                }

                if (showScrollbar && pages.isNotEmpty()) {
                    val firstVisible = listState.firstVisibleItemIndex.coerceIn(0, pages.size - 1)
                    val totalPages = pages.size
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 16.dp, top = padding.calculateTopPadding() + 64.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${firstVisible + 1} / $totalPages",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                
                if (isImeVisible && (state.activeTool == ActiveTool.LINEAR_TEXT || state.activeTool == ActiveTool.TEXT)) {
                    HoveringTextToolbar(
                        style = state.textStyle,
                        onColorChange = viewModel::updateTextColor,
                        onStyleChange = viewModel::updateTextStyle,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .imePadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }

                AnimatedVisibility(
                    visible = !showAI,
                    enter = fadeIn() + slideInHorizontally(
                        initialOffsetX = { it },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    ),
                    exit = fadeOut() + slideOutHorizontally(
                        targetOffsetX = { it },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .zIndex(12f)
                ) {
                    FloatingEditorActionColumn(
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(end = 16.dp, bottom = 132.dp)
                    )
                }

                AnimatedVisibility(
                    visible = !showAI && showToolbar,
                    enter = fadeIn() + slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    ),
                    exit = fadeOut() + slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    EditorBottomToolbar(
                        state = state,
                        onToolSelect = viewModel::setTool,
                        onTextStyleChange = viewModel::updateTextStyle,
                        onDrawColorChange = viewModel::updateDrawColor,
                        onDrawWidthChange = viewModel::updateDrawWidth,
                        onBrushStyleChange = viewModel::updateBrushStyle,
                        onImagePicker = { imagePicker() },
                        onTextColorChange = { int ->
                            viewModel.updateTextColor(int)
                        },
                        onCheckListSelect = {
                            viewModel.addChecklist(
                                state.currentPageIndex,
                                200f,
                                200f
                            )
                        },
                        onDelete = {
                            viewModel.deleteSelectedObjects()
                        },
                        onListSelection = { marker, orderedStyle, bulletStyle ->
                            viewModel.handleListInsertion(
                                marker,
                                orderedStyle,
                                bulletStyle
                            )
                        },
                        onListIndentChange = viewModel::changeCurrentLinearListDepth,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    )
                }

            }
        }
    }

    if (showPageSettings) {
        PageSettingsDialog(
            isNoteLevel = true,
            page = pages.getOrNull(current),
            offlineModelDownloadState = state.offlineModelDownloadState,
            offlineModelStatusMessage = state.offlineModelStatusMessage,
            onOfflineModelDownload = viewModel::startOfflineModelDownload,
            onDismiss = { showPageSettings = false },
            onApply = { textSize, background, padding, border, textColor, drawColor->
                viewModel.updateGlobalPageStyle(textSize, background, padding, border)
                showPageSettings = false
            },
            /*onApply = { textSize, background, padding, border, textColor, drawColor ->
                viewModel.updateNoteLevelDefaults(
                    textSize = textSize,
                    background = background,
                    padding = padding,
                    border = border,
                    textColor = textColor,
                    drawColor = drawColor
                )
                showPageSettings = false
            }*/
        )
    }

    if (showCustomPageDialog) {
        CustomPageSizeDialog(
            onDismiss = { showCustomPageDialog = false },
            onCreate = { width, height ->
                viewModel.addPageAt(
                    insertIndex = expandedInsertIndex ?: (state.currentPageIndex + 1),
                    pageSize = PageSize.CUSTOM,
                    customDimensions = PageDimensions(widthPoints = width, heightPoints = height)
                )
                showCustomPageDialog = false
                expandedInsertIndex = null
            }
        )
    }

    if (showAI) {
        ModalBottomSheet(
            onDismissRequest = {
                dashboardAction = null
                showAI = false
                viewModel.setTool(ActiveTool.SELECT)
            },
            containerColor = Color.Transparent
        ) {
            GlassEffect{
                state.content.pages.getOrNull(state.currentPageIndex)?.let { page ->
                    AIToolSheet(noteId, page, focusedJob,
                        initialAction = com.mato.syai.note.ai.ModelAction.entries.find { it.name == dashboardAction }
                            ?: com.mato.syai.note.ai.ModelAction.SUMMARY, onInsert = { id, target ->
                        viewModel.insertModelResult(context, id, target)
                        showAI = false
                        viewModel.setTool(ActiveTool.SELECT)
                    })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorTopBar(
    titleField: TextFieldValue,
    onTitleChange: (TextFieldValue) -> Unit,
    currentPage: PageData?,
    selectedObjectId: String?,
    isViewOnly: Boolean,
    onBack: () -> Unit,
    onSelectLayer: (String) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onToggleViewOnly: () -> Unit,
    onExportPdf: () -> Unit,
    onPageSettings: () -> Unit,
    onPagePreview: () -> Unit,
    onReorderLayer: (Int, Int) -> Unit
) {
    TopAppBar(
        title = {
            OutlinedTextField(
                value = titleField,
                onValueChange = onTitleChange,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(0.9f),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    cursorColor = MaterialTheme.colorScheme.secondary
                )
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBackIosNew, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
            }
        },
        actions = {
            var menuExpanded by remember { mutableStateOf(false) }
            var layerMenuExpanded by remember { mutableStateOf(false) }
            var showLayerReorderSheet by remember { mutableStateOf(false) }

            IconButton(
                onClick = { layerMenuExpanded = true },
                modifier = Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = { showLayerReorderSheet = true },
                        onTap = { layerMenuExpanded = true }
                    )
                }
            ) {
                Icon(Icons.Default.Layers, contentDescription = "Layers", tint = MaterialTheme.colorScheme.onSurface)
            }
            IconButton(onClick = onToggleViewOnly) {
                Icon(
                    imageVector = if (isViewOnly) Icons.Default.Visibility else Icons.Default.Edit,
                    contentDescription = "View only toggle",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Options", tint = MaterialTheme.colorScheme.onSurface)
            }
            DropdownMenu(
                expanded = layerMenuExpanded,
                onDismissRequest = { layerMenuExpanded = false },
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(0.1f))
            ) {
                val layerItems = currentPage?.renderableItems?.sortedByDescending { obj ->
                    currentPage.linearContent.find { it.objectId == obj.id }?.layer ?: obj.layer
                }.orEmpty()
                if (layerItems.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("No layers", color = MaterialTheme.colorScheme.onSurface) },
                        onClick = { layerMenuExpanded = false }
                    )
                } else {
                    layerItems.forEach { item ->
                        DropdownMenuItem(
                            text = {
                                val effectiveLayer = currentPage?.linearContent?.find { it.objectId == item.id }?.layer ?: item.layer
                                LayerMenuRow(
                                    obj = item,
                                    effectiveLayer = effectiveLayer,
                                    isSelected = selectedObjectId == item.id,
                                    onDelete = {
                                        onDeleteLayer(item.id)
                                        layerMenuExpanded = false
                                    },
                                    onClick = {
                                        showLayerReorderSheet = true
                                        layerMenuExpanded = false
                                    }
                                )
                            },
                            onClick = {
                                showLayerReorderSheet = true
                                layerMenuExpanded = false
                            }
                        )
                    }
                }
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(0.1f))
            ) {
                DropdownMenuItem(
                    text = { Text("Page Settings", color = MaterialTheme.colorScheme.onSurface) },
                    onClick = {
                        menuExpanded = false
                        onPageSettings()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Page Preview", color = MaterialTheme.colorScheme.onSurface) },
                    onClick = {
                        menuExpanded = false
                        onPagePreview()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Export PDF", color = MaterialTheme.colorScheme.onSurface) },
                    onClick = {
                        menuExpanded = false
                        onExportPdf()
                    }
                )
            }

            if (showLayerReorderSheet) {
                LayerReorderBottomSheet(
                    currentPage = currentPage,
                    selectedObjectId = selectedObjectId,
                    onDismiss = { showLayerReorderSheet = false },
                    onReorder = onReorderLayer,
                    onSelect = {
                        onSelectLayer(it)
                        showLayerReorderSheet = false
                    }
                )
            }

        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
fun PageSettingsDialog(
    isNoteLevel: Boolean = false,
    page: PageData? = null,
    noteMetadata: NoteMetadata? = null,
    offlineModelDownloadState: OfflineModelDownloadState,
    offlineModelStatusMessage: String?,
    onOfflineModelDownload: () -> Unit,
    onDismiss: () -> Unit,
    onApply: (Float, Int, PagePadding, PageBorderStyle, Int, Int) -> Unit
) {
    if (!isNoteLevel && page == null) return

    var textSize by remember { mutableStateOf(if (isNoteLevel) noteMetadata?.textSize ?: 16f else page?.linearTextStyle?.fontSize ?: 16f) }
    var padding by remember { mutableStateOf(if (isNoteLevel) 24f else page?.pagePadding?.startPoints ?: 24f) }
    var borderVisible by remember { mutableStateOf(if (isNoteLevel) false else page?.borderStyle?.isVisible ?: false) }
    
    var backgroundColor by remember { 
        mutableStateOf(
            if (isNoteLevel) {
                try {
                    android.graphics.Color.parseColor(noteMetadata?.background ?: "#FFFFFF")
                } catch (e: Exception) {
                    0xFFFFFFFF.toInt()
                }
            } else {
                page?.backgroundColor ?: 0xFFFFFFFF.toInt()
            }
        ) 
    }
    
    var textColor by remember { mutableStateOf(noteMetadata?.colorHex ?: 0xFF000000.toInt()) }
    var drawColor by remember { mutableStateOf(0xFF000000.toInt()) }

    var activeColorPicker by remember { mutableStateOf<String?>(null) }

    if (activeColorPicker != null) {
        val initialColor = when (activeColorPicker) {
            "background" -> backgroundColor
            "text" -> textColor
            "draw" -> drawColor
            else -> 0xFFFFFFFF.toInt()
        }
        ColorPickerBottomSheet(
            initialColor = initialColor,
            onColorSelected = { color ->
                when (activeColorPicker) {
                    "background" -> backgroundColor = color
                    "text" -> textColor = color
                    "draw" -> drawColor = color
                }
                activeColorPicker = null
            },
            onDismissRequest = { activeColorPicker = null }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    onApply(
                        textSize,
                        backgroundColor,
                        PagePadding(padding, padding, padding, padding),
                        page?.borderStyle?.copy(isVisible = borderVisible) ?: PageBorderStyle(isVisible = borderVisible),
                        textColor,
                        drawColor
                    )
                }
            ) { Text("Apply") }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(
                    width = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("Cancel",color = MaterialTheme.colorScheme.primary)
            }
        },
        title = { Text(if (isNoteLevel) "Note Settings" else "Page Settings",color = MaterialTheme.colorScheme.primary) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("Default text size: ${textSize.toInt()} pt",color = MaterialTheme.colorScheme.primary)
                Slider(value = textSize, onValueChange = { textSize = it }, valueRange = 10f..36f)

                if (!isNoteLevel || true) {
                    Text("Default page padding: ${padding.toInt()} pt")
                    SliderStyled(
                        value = padding,
                        onValueChange = { padding = it },
                        valueRange = 12f..72f
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Background Color")
                    ColorCircle(
                        color = Color(backgroundColor),
                        selected = false,
                        onClick = { activeColorPicker = "background" }
                    )
                }

                if (isNoteLevel) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Default Text Color")
                        ColorCircle(
                            color = Color(textColor),
                            selected = false,
                            onClick = { activeColorPicker = "text" }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Default Draw Color")
                        ColorCircle(
                            color = Color(drawColor),
                            selected = false,
                            onClick = { activeColorPicker = "draw" }
                        )
                    }
                }

                if (!isNoteLevel) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = borderVisible, onCheckedChange = { borderVisible = it })
                        Text("Show page border")
                    }
                }

                /*HorizontalDivider()

                Text("Offline Image Model")
                Text(
                    text = when (offlineModelDownloadState) {
                        OfflineModelDownloadState.NOT_DOWNLOADED -> "Not downloaded"
                        OfflineModelDownloadState.DOWNLOADING -> "Downloading"
                        OfflineModelDownloadState.DOWNLOADED -> "Downloaded"
                        OfflineModelDownloadState.FAILED -> "Unavailable"
                    },
                    color = Color.Gray
                )
                offlineModelStatusMessage?.let {
                    Text(
                        text = it,
                        color = Color.Gray,
                        fontSize = 12.sp
                    )
                }
                Button(
                    onClick = onOfflineModelDownload,
                    enabled = offlineModelDownloadState != OfflineModelDownloadState.DOWNLOADING
                ) {
                    Text(
                        when (offlineModelDownloadState) {
                            OfflineModelDownloadState.NOT_DOWNLOADED -> "Download Model"
                            OfflineModelDownloadState.DOWNLOADING -> "Downloading..."
                            OfflineModelDownloadState.DOWNLOADED -> "Redownload Model"
                            OfflineModelDownloadState.FAILED -> "Retry Download"
                        }
                    )
                }*/
            }
        }
    )
}

@Composable
private fun LayerMenuRow(
    obj: NoteObject,
    effectiveLayer: Int,
    isSelected: Boolean,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.onSurface.copy(
                        alpha = 0.08f
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            when (val payload = obj.payload) {
                is ImagePayload -> {
                    val context = LocalContext.current
                    val imageModel = remember(payload.uri) { getLocalImageModel(context, payload.uri) }
                    AsyncImage(
                        model = imageModel,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                is DrawingPayload -> {
                    MiniDrawingThumbnail(payload = payload, modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp))
                }
                else -> {
                    Icon(
                        imageVector = when (obj.type) {
                            ObjectType.TEXT -> Icons.Default.TextFields
                            ObjectType.IMAGE -> Icons.Default.Image
                            ObjectType.DRAWING -> Icons.Default.Brush
                            ObjectType.LIST -> Icons.Default.Checklist
                            ObjectType.CHECKLIST -> Icons.Default.CheckBox
                            ObjectType.LINEAR_TEXT -> Icons.Default.EditNote
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        Text(
            text = "Layer $effectiveLayer",
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete layer", tint = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun MiniDrawingThumbnail(payload: DrawingPayload, modifier: Modifier = Modifier) {
    if (payload.strokes.isEmpty()) return
    
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = Float.MIN_VALUE
    var maxY = Float.MIN_VALUE
    
    payload.strokes.forEach { stroke ->
        stroke.points.forEach { p ->
            if (p.x < minX) minX = p.x
            if (p.y < minY) minY = p.y
            if (p.x > maxX) maxX = p.x
            if (p.y > maxY) maxY = p.y
        }
    }
    
    val width = (maxX - minX).coerceAtLeast(1f)
    val height = (maxY - minY).coerceAtLeast(1f)
    
    val thumbnailColor = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = modifier) {
        val scale = minOf(size.width / width, size.height / height)
        val dx = (size.width - width * scale) / 2f - minX * scale
        val dy = (size.height - height * scale) / 2f - minY * scale
        
        payload.strokes.forEach { stroke ->
            if (stroke.points.size >= 2) {
                for (i in 0 until stroke.points.lastIndex) {
                    val p1 = stroke.points[i]
                    val p2 = stroke.points[i+1]
                    drawLine(
                        color = thumbnailColor,
                        start = Offset(p1.x * scale + dx, p1.y * scale + dy),
                        end = Offset(p2.x * scale + dx, p2.y * scale + dy),
                        strokeWidth = 2f,
                        cap = StrokeCap.Round
                    )
                }
            } else if (stroke.points.size == 1) {
                val p = stroke.points[0]
                drawCircle(
                    color = thumbnailColor,
                    radius = 2f,
                    center = Offset(p.x * scale + dx, p.y * scale + dy)
                )
            }
        }
    }
}

@Composable
private fun FloatingEditorActionColumn(
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.End
    ) {
        SmallFloatingActionButton(
            onClick = onUndo,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Icon(Icons.Default.Undo, contentDescription = "Undo")
        }
        SmallFloatingActionButton(
            onClick = onRedo,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Icon(Icons.Default.Redo, contentDescription = "Redo")
        }
    }
}

@Composable
fun CustomPageSizeDialog(
    onDismiss: () -> Unit,
    onCreate: (Float, Float) -> Unit
) {
    var widthText by remember { mutableStateOf("595") }
    var heightText by remember { mutableStateOf("842") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val width = widthText.toFloatOrNull()?.coerceAtLeast(200f) ?: 595f
                    val height = heightText.toFloatOrNull()?.coerceAtLeast(200f) ?: 842f
                    onCreate(width, height)
                }
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        title = { Text("Custom Page") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = widthText,
                    onValueChange = { widthText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Width (pt)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Height (pt)") },
                    singleLine = true
                )
            }
        }
    )
}

@Composable
fun NotePage(
    pageIndex: Int,
    page: PageData,
    state: EditorState,
    viewModel: NoteEditorViewModel,
    onAnyInteraction: () -> Unit = {}
) {
    var pageHeightPx by remember { mutableStateOf(1) }
    var pageWidthPx by remember { mutableStateOf(1) }
    var selectionRect by remember { mutableStateOf<Rect?>(null) }
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val viewport = state.pageViewports[page.pageId] ?: PageViewportState()
    val pageScaleX = pageWidthPx / page.widthPoints.coerceAtLeast(1f)
    val pageScaleY = pageHeightPx / page.heightPoints.coerceAtLeast(1f)
    val effectivePageScaleX = pageScaleX * viewport.scale
    val effectivePageScaleY = pageScaleY * viewport.scale
    val contentWidthPoints = (page.widthPoints - page.pagePadding.startPoints - page.pagePadding.endPoints)
        .coerceAtLeast(80f)
    val contentHeightPoints = (page.heightPoints - page.pagePadding.topPoints - page.pagePadding.bottomPoints)
        .coerceAtLeast(40f)

    Box(
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .aspectRatio(1 / page.ratio)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(page.backgroundColor), RoundedCornerShape(6.dp))
            .border(
                width = if (page.borderStyle.isVisible) PageUnitConverter.pointsToDp(
                    page.borderStyle.widthPoints,
                    page.pageSize
                ).dp else 0.dp,
                color = if (page.borderStyle.isVisible) Color(page.borderStyle.color) else Color.Transparent,
                shape = RoundedCornerShape(6.dp)
            )
            .onSizeChanged {
                pageWidthPx = it.width
                pageHeightPx = it.height
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = viewport.scale
                    scaleY = viewport.scale
                    translationX = viewport.offsetX
                    translationY = viewport.offsetY
                }
                .pointerInput(page.pageId, viewport.scale, viewport.offsetX, viewport.offsetY) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var keepTracking = true
                        while (keepTracking) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pressed = event.changes.count { it.pressed }
                            if (pressed >= 2) {
                                val zoom = event.calculateZoom()
                                if (zoom != 1f) {
                                    val newScale = (viewport.scale * zoom).coerceIn(0.85f, 3f)
                                    viewModel.updatePageViewport(
                                        pageId = page.pageId,
                                        scale = newScale,
                                        offsetX = 0f,
                                        offsetY = 0f
                                    )
                                    onAnyInteraction()
                                }
                            }
                            keepTracking =
                                event.changes.any { it.pressed && !it.changedToUpIgnoreConsumed() }
                        }
                    }
                }
                .pointerInput(
                    state.activeTool,
                    state.isViewOnly,
                    viewport.scale,
                    viewport.offsetX,
                    viewport.offsetY
                ) {
                    detectTapGestures { offset ->
                        if (state.isViewOnly) return@detectTapGestures
                        onAnyInteraction()
                        viewModel.selectPage(pageIndex)
                        val docX =
                            ((offset.x - viewport.offsetX) / effectivePageScaleX).coerceAtLeast(0f)
                        val docY =
                            ((offset.y - viewport.offsetY) / effectivePageScaleY).coerceAtLeast(0f)

                        when (state.activeTool) {
                            ActiveTool.TEXT -> viewModel.addText(pageIndex, docX, docY)
                            ActiveTool.SELECT -> viewModel.clearEditorFocus()
                            ActiveTool.LINEAR_TEXT -> {
                                viewModel.handlePageTapForLinearText(pageIndex, docX, docY)
                                keyboardController?.show()
                            }

                            else -> Unit
                        }
                    }
                }
                .pointerInput(
                    state.activeTool,
                    state.isViewOnly,
                    viewport.scale,
                    viewport.offsetX,
                    viewport.offsetY
                ) {
                    if (state.activeTool != ActiveTool.SELECT || state.isViewOnly) return@pointerInput
                    detectDragGestures(
                        onDragStart = { start ->
                            onAnyInteraction()
                            selectionRect = Rect(start, start)
                        },
                        onDrag = { change, _ ->
                            val end = change.position
                            val start = selectionRect?.topLeft ?: end
                            selectionRect = normalizedRect(start, end)
                            change.consume()
                        },
                        onDragEnd = {
                            val rect = selectionRect
                            viewModel.selectObjectsInRect(
                                pageIndex,
                                rect?.let {
                                    Rect(
                                        left = (it.left - viewport.offsetX) / effectivePageScaleX,
                                        top = (it.top - viewport.offsetY) / effectivePageScaleY,
                                        right = (it.right - viewport.offsetX) / effectivePageScaleX,
                                        bottom = (it.bottom - viewport.offsetY) / effectivePageScaleY
                                    )
                                }
                            )
                            selectionRect = null
                        }
                    )
                }
        ) {
        if (viewport.scale > 1.01f) {
            ZoomedPageOverlay()
        }
        // Drawings will be rendered inline in the renderableItems loop to respect Z-index relative to other objects.

        Column(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (page.pagePadding.startPoints * pageScaleX).roundToInt(),
                        (page.pagePadding.topPoints * pageScaleY).roundToInt()
                    )
                }
                .width(
                    with(density) {
                        (contentWidthPoints * pageScaleX).toDp()
                    }
                )
        ) {
            var consumedHeightPoints = 0f
            page.linearContent.sortedBy { it.layer }.forEach { entry ->
                val remainingHeightPoints = (contentHeightPoints - consumedHeightPoints).coerceAtLeast(42f)
                when (entry.type) {
                    ObjectType.LINEAR_TEXT -> {
                        Box(modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)) {
                            ManualLinearTextEditor(
                                payload = TextPayload(
                                    text = entry.value,
                                    style = entry.style,
                                    spans = entry.spans
                                ),
                                widthPoints = contentWidthPoints,
                                uiScale = pageScaleX,
                                maxHeightPoints = remainingHeightPoints,
                                editingEnabled = !state.isViewOnly && state.activeTool == ActiveTool.LINEAR_TEXT,
                                isSelected = state.selectedLinearPageId == page.pageId && state.activeTool == ActiveTool.LINEAR_TEXT && !state.isViewOnly && state.activeLinearTextId == entry.id,
                                activeStyle = state.textStyle,
                                selection = state.globalSelection,
                                onHeightMeasured = { height ->
                                    viewModel.updateLinearEntryMeasuredHeight(pageIndex, entry.id, height)
                                },
                                onTextChange = { newText, newSpans ->
                                    viewModel.updateLinearTextValueById(pageIndex, entry.id, newText, newSpans)
                                },
                                onSelectionChange = { selection ->
                                    viewModel.selectPage(pageIndex)
                                    viewModel.selectLinearPage(page.pageId)
                                    viewModel.setActiveLinearTextId(entry.id)
                                    viewModel.updateGlobalSelection(selection)
                                    viewModel.setCursorPosition(selection.end)
                                },
                                onBackspaceAtStart = {
                                    viewModel.mergeWithPreviousBlock(pageIndex, entry.id)
                                },
                                onCheckboxToggle = { lineStart ->
                                    viewModel.toggleLinearCheckbox(pageIndex, entry.id, lineStart)
                                },
                                onOverflow = { visibleText, overflowText, visibleSpans, overflowSpans ->
                                    viewModel.handleLinearTextOverflow(
                                        pageIndex = pageIndex,
                                        entryId = entry.id,
                                        visibleText = visibleText,
                                        overflowText = overflowText,
                                        visibleSpans = visibleSpans,
                                        overflowSpans = overflowSpans
                                    )
                                },
                                onCopy = { copiedText, start, end ->
                                    val copiedSpans = entry.spans.mapNotNull {
                                        val overlapStart = kotlin.math.max(it.start, start)
                                        val overlapEnd = kotlin.math.min(it.end, end)
                                        if (overlapStart < overlapEnd) {
                                            it.copy(start = overlapStart - start, end = overlapEnd - start)
                                        } else null
                                    }
                                    viewModel.copyToInternalClipboard(copiedText, copiedSpans)
                                },
                                onPaste = { pasteIndex ->
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = clipboard.primaryClip
                                    if (clip != null && clip.itemCount > 0) {
                                        val textToPaste = clip.getItemAt(0).text?.toString() ?: ""
                                        val internalData = viewModel.getInternalClipboard(textToPaste)
                                        val newText = entry.value.take(pasteIndex) + textToPaste + entry.value.substring(pasteIndex)

                                        val shiftedSpans = entry.spans.map {
                                            if (it.start >= pasteIndex) it.copy(start = it.start + textToPaste.length, end = it.end + textToPaste.length)
                                            else if (it.end > pasteIndex) it.copy(end = it.end + textToPaste.length)
                                            else it
                                        }

                                        val combinedSpans = if (internalData != null) {
                                            shiftedSpans + internalData.second.map { it.copy(start = it.start + pasteIndex, end = it.end + pasteIndex) }
                                        } else {
                                            shiftedSpans
                                        }

                                        viewModel.updateLinearTextValueById(pageIndex, entry.id, newText, combinedSpans)
                                    }
                                }
                            )
                        }
                        consumedHeightPoints += estimateFlowEntryHeightPoints(entry, null, contentWidthPoints)
                    }
                    ObjectType.LIST -> {
                        val obj = page.items.find { it.id == entry.objectId }
                        if (obj != null) {
                            Box(modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)) {
                                val payload = obj.payload as? ListPayload ?: return@Box
                                RenderListRecursive(
                                    payload = payload,
                                    widthPoints = contentWidthPoints,
                                    uiScale = pageScaleX,
                                    maxHeightPoints = remainingHeightPoints,
                                    editingEnabled = !state.isViewOnly && state.activeTool.allowsListTyping(),
                                    isSelected = state.selectedObjectId == obj.id,
                                    activeItemId = state.activeListItemId,
                                    activeStyle = state.textStyle,
                                    selection = if (state.selectedObjectId == obj.id) state.globalSelection else null,
                                    onSelectionChange = { viewModel.updateSelection(it) },
                                    onItemSelect = { viewModel.selectListItem(obj.id, it) },
                                    onHeightMeasured = { height ->
                                        viewModel.updateLinearEntryMeasuredHeight(pageIndex, entry.id, height)
                                    },
                                    onUpdate = { newPayload ->
                                        viewModel.updateObjectPayload(pageIndex, obj.id, newPayload)
                                    },
                                    onBackspaceAtStart = { listItem ->
                                        viewModel.mergeListWithPreviousBlock(
                                            pageIndex,
                                            obj.id,
                                            listItem
                                        )
                                    }
                                )
                            }
                            consumedHeightPoints += estimateFlowEntryHeightPoints(entry, obj, contentWidthPoints)
                        }
                    }
                    else -> {}
                }
            }
        }

        selectionRect?.let { rect ->
            val selectionColor = MaterialTheme.colorScheme.primary
            Canvas(modifier = Modifier.fillMaxSize()) {
                val safeLeft = rect.left.coerceIn(0f, pageWidthPx.toFloat())
                val safeTop = rect.top.coerceIn(0f, pageHeightPx.toFloat())
                val safeRight = rect.right.coerceIn(0f, pageWidthPx.toFloat())
                val safeBottom = rect.bottom.coerceIn(0f, pageHeightPx.toFloat())
                drawRect(
                    color = selectionColor.copy(alpha = 0.10f),
                    topLeft = Offset(safeLeft, safeTop),
                    size = androidx.compose.ui.geometry.Size(safeRight - safeLeft, safeBottom - safeTop)
                )
                drawRect(
                    color = selectionColor,
                    topLeft = Offset(safeLeft, safeTop),
                    size = androidx.compose.ui.geometry.Size(safeRight - safeLeft, safeBottom - safeTop),
                    style = CanvasStroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            intervals = floatArrayOf(14f, 10f),
                            phase = 0f
                        )
                    )
                )
            }
        }
        page.renderableItems
            .filterNot { obj ->
                obj.type == ObjectType.LIST &&
                    page.linearContent.any { it.objectId == obj.id && it.type == ObjectType.LIST }
            }
            .sortedBy { obj ->
                page.linearContent.find { it.objectId == obj.id }?.layer ?: obj.layer
            }
            .forEach { obj ->
                if (obj.type == ObjectType.DRAWING) {
                    val effectiveLayer = page.linearContent.find { it.objectId == obj.id }?.layer ?: obj.layer
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(effectiveLayer.toFloat())
                    ) {
                        val payload = obj.payload as? DrawingPayload ?: return@Canvas
                        payload.strokes.forEach { stroke ->
                            if (stroke.points.size >= 2) {
                                for (i in 0 until stroke.points.lastIndex) {
                                    drawLine(
                                        color = when (stroke.brushStyle) {
                                            BrushStyle.PENCIL -> Color(stroke.color).copy(alpha = 0.65f)
                                            BrushStyle.MARKER -> Color(stroke.color).copy(alpha = 0.9f)
                                            BrushStyle.HIGHLIGHTER -> Color(stroke.color).copy(alpha = 0.35f)
                                            BrushStyle.PEN -> Color(stroke.color)
                                            BrushStyle.ERASER -> Color(stroke.color)
                                        },
                                        start = Offset(stroke.points[i].x * pageScaleX, stroke.points[i].y * pageScaleY),
                                        end = Offset(stroke.points[i + 1].x * pageScaleX, stroke.points[i + 1].y * pageScaleY),
                                        strokeWidth = when (stroke.brushStyle) {
                                            BrushStyle.PENCIL -> stroke.width * pageScaleX * 0.8f
                                            BrushStyle.MARKER -> stroke.width * pageScaleX * 1.2f
                                            BrushStyle.HIGHLIGHTER -> stroke.width * pageScaleX * 1.5f
                                            BrushStyle.PEN -> stroke.width * pageScaleX
                                            BrushStyle.ERASER -> stroke.width * pageScaleX
                                        },
                                        cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val effectiveLayer = page.linearContent.find { it.objectId == obj.id }?.layer ?: obj.layer
                    RenderObject(
                        pageIndex = pageIndex,
                        obj = obj,
                        effectiveLayer = effectiveLayer,
                        isSelected = state.selectedObjectId == obj.id,
                        activeTool = state.activeTool,
                        isViewOnly = state.isViewOnly,
                        viewModel = viewModel,
                        onAnyInteraction = onAnyInteraction,
                        pageWidth = pageWidthPx.toFloat(),
                        pageHeight = pageHeightPx.toFloat(),
                        pageScaleX = pageScaleX,
                        pageScaleY = pageScaleY
                    )
                }
            }

        // Layer 2 - Live drawing (moved to top to intercept touches)
        if (state.activeTool == ActiveTool.DRAW && !state.isViewOnly) {
            DrawingCanvas(
                pageIndex = pageIndex,
                drawColor = state.drawColor,
                drawWidth = state.drawWidth,
                brushStyle = state.brushStyle,
                pageScaleX = pageScaleX,
                pageScaleY = pageScaleY,
                onStrokeFinished = { stroke ->
                    onAnyInteraction()
                    viewModel.addStroke(pageIndex, stroke)
                },
                onErase = { point ->
                    onAnyInteraction()
                    viewModel.eraseStrokesAt(pageIndex, point)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1_000_000f)
            )
        }
        }

        if (state.generatingPageIds.contains(page.pageId)) {
            val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition()
            val alpha by infiniteTransition.animateFloat(
                initialValue = 0.3f,
                targetValue = 0.7f,
                animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                    animation = androidx.compose.animation.core.tween(1000),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
                )
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = alpha))
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                    .changes.forEach { it.consume() }
                            }
                        }
                    },
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                androidx.compose.material3.CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun DrawingCanvas(
    pageIndex: Int,
    drawColor: Int,
    drawWidth: Float,
    brushStyle: BrushStyle,
    pageScaleX: Float,
    pageScaleY: Float,
    onStrokeFinished: (com.mato.syai.note.domain.local.model.Stroke) -> Unit,
    onErase: (Point) -> Unit,
    modifier: Modifier = Modifier
) {
    var currentPoints by remember(pageIndex) { mutableStateOf<List<Point>>(emptyList()) }

    Canvas(
        modifier = modifier.pointerInput(drawColor, drawWidth, brushStyle) {
            detectDragGestures(
                onDragStart = { offset ->
                    val p = Point(x = offset.x / pageScaleX, y = offset.y / pageScaleY)
                    if (brushStyle == BrushStyle.ERASER) {
                        onErase(p)
                    } else {
                        currentPoints = listOf(p)
                    }
                },
                onDrag = { change, _ ->
                    change.consume()
                    val p = Point(x = change.position.x / pageScaleX, y = change.position.y / pageScaleY)
                    if (brushStyle == BrushStyle.ERASER) {
                        onErase(p)
                    } else {
                        currentPoints = currentPoints + p
                    }
                },
                onDragEnd = {
                    if (brushStyle != BrushStyle.ERASER && currentPoints.size > 1) {
                        onStrokeFinished(
                            Stroke(
                                color = drawColor,
                                width = drawWidth / pageScaleX,
                                points = currentPoints,
                                brushStyle = brushStyle
                            )
                        )
                    }
                    currentPoints = emptyList()
                }
            )
        }
    ) {
        if (currentPoints.size >= 2) {
            for (i in 0 until currentPoints.lastIndex) {
                drawLine(
                    color = Color(drawColor),
                    start = Offset(currentPoints[i].x * pageScaleX, currentPoints[i].y * pageScaleY),
                    end = Offset(currentPoints[i + 1].x * pageScaleX, currentPoints[i + 1].y * pageScaleY),
                    strokeWidth = drawWidth,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
fun RenderObject(
    pageIndex: Int,
    obj: NoteObject,
    effectiveLayer: Int,
    isSelected: Boolean,
    activeTool: ActiveTool,
    isViewOnly: Boolean,
    viewModel: NoteEditorViewModel,
    onAnyInteraction: () -> Unit = {},
    pageWidth: Float,
    pageHeight: Float,
    pageScaleX: Float,
    pageScaleY: Float
) {
    var isDragging by remember { mutableStateOf(false) }
    val frameWidthDp = with(LocalDensity.current) { (obj.bounds.width * pageScaleX).toDp() }
    val frameHeightDp = with(LocalDensity.current) { (obj.bounds.height * pageScaleY).toDp() }
    val selectionColor = MaterialTheme.colorScheme.primary
    val selectionInset = 8.dp


    val isDraggable = !obj.isLocked && !isViewOnly && activeTool == ActiveTool.SELECT

    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (obj.transform.x * pageScaleX).roundToInt(),
                    (obj.transform.y * pageScaleY).roundToInt()
                )
            }
            .width(frameWidthDp)
            .height(frameHeightDp)
            .clip(RoundedCornerShape(12.dp))
            .zIndex(effectiveLayer.toFloat())

            // 🔥 DRAG SYSTEM
            .pointerInput(isDraggable) {
                if (isDraggable) {
                    detectDragGestures(

                        onDragStart = {
                            isDragging = true
                            onAnyInteraction()

                            // ✅ select + bring front ONLY ONCE
//                            viewModel.selectObject(obj.id)
                            viewModel.selectObject(obj.id)
                            viewModel.bringToFront(pageIndex, obj.id)
                        },

                        onDragEnd = {
                            isDragging = false
                            viewModel.finalizeObjectMove()
                        }

                    ) { change, dragAmount ->

                        change.consume()

                        viewModel.updateObjectPosition(
                            pageIndex = pageIndex,
                            objectId = obj.id,
                            deltaX = dragAmount.x / pageScaleX,
                            deltaY = dragAmount.y / pageScaleY,
                            pageWidth = pageWidth.toFloat() / pageScaleX,
                            pageHeight = pageHeight.toFloat() / pageScaleY
                        )
                    }
                }
            }

            // 🔥 TAP SELECT (NO bringToFront here)
            .pointerInput(activeTool) {
                if (activeTool != ActiveTool.SELECT) return@pointerInput
                detectTapGestures(
                    onTap = {
                        onAnyInteraction()
                        viewModel.selectObject(obj.id)
                    },
                    onLongPress = {
                        onAnyInteraction()
                        viewModel.toggleSelection(obj.id)
                    }
                )
            }

            // 🔥 VISUAL FEEDBACK
            .graphicsLayer {
                scaleX = if (isDragging) 1.05f else 1f
                scaleY = if (isDragging) 1.05f else 1f
                alpha = if (isDragging) 0.6f else 1f
            }
            .drawBehind {
                if (isSelected) {
                    drawRoundRect(
                        color = selectionColor,
                        topLeft = Offset(selectionInset.toPx() / 2f, selectionInset.toPx() / 2f),
                        size = androidx.compose.ui.geometry.Size(
                            (size.width - selectionInset.toPx()).coerceAtLeast(0f),
                            (size.height - selectionInset.toPx()).coerceAtLeast(0f)
                        ),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                intervals = floatArrayOf(12f, 8f),
                                phase = 0f
                            )
                        ),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                    )
                }
            }
    ) {
        when (obj.type) {

            ObjectType.LINEAR_TEXT -> Unit

            ObjectType.LIST -> {
                val payload = obj.payload as? ListPayload ?: return@Box

                RenderListRecursive(
                    payload = payload,
                    widthPoints = obj.bounds.width - 30f,
                    editingEnabled = !isViewOnly && activeTool.allowsListTyping(),
                    uiScale = pageScaleX,
                    isSelected = isSelected && !isViewOnly,
                    activeStyle = viewModel.uiState.value.textStyle,
                    selection = viewModel.uiState.value.globalSelection,
                    onSelectionChange = { selection ->
                        viewModel.selectObject(obj.id)
                        viewModel.updateGlobalSelection(selection)
                        viewModel.setCursorPosition(selection.end)
                    },
                    onUpdate = { updatedPayload ->
                        // Use the ViewModel function we just created
                        viewModel.updateObjectPayload(pageIndex, obj.id, updatedPayload)
                    },
                    onBackspaceAtStart = {}
                )
            }

            ObjectType.DRAWING -> {
                Spacer(modifier = Modifier.fillMaxSize())
            }
            ObjectType.TEXT -> RenderTextBlock(
                pageIndex,
                obj,
                isSelected,
                !isViewOnly && activeTool == ActiveTool.TEXT,
                viewModel,
                pageScaleX
            )

            ObjectType.IMAGE -> {
                val payload = obj.payload as? ImagePayload
                val context = LocalContext.current
                val imageModel = remember(payload?.uri) { getLocalImageModel(context, payload?.uri) }

                AsyncImage(
                    model = imageModel,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
            }

            ObjectType.CHECKLIST -> {
                val payload = obj.payload as? ChecklistPayload
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    payload?.items?.forEach { item ->
                        Row(verticalAlignment = Alignment.Top) {
                            Checkbox(
                                checked = item.isChecked,
                                onCheckedChange = {
                                    viewModel.toggleChecklistItem(obj.id, item.id)
                                }
                            )
                            ManualLinearTextEditor(
                                payload = TextPayload(
                                    text = item.text,
                                    style = viewModel.uiState.value.textStyle
                                ),
                                widthPoints = obj.bounds.width - 36f,
                                editingEnabled = !isViewOnly && activeTool.allowsListTyping(),
                                uiScale = pageScaleX,
                                isSelected = isSelected && !isViewOnly,
                                activeStyle = viewModel.uiState.value.textStyle,
                                selection = viewModel.uiState.value.globalSelection,
                                onTextChange = { newText, _ ->
                                    viewModel.updateChecklistItem(obj.id, item.id, newText)
                                },
                                onSelectionChange = { selection ->
                                    viewModel.selectObject(obj.id)
                                    viewModel.updateGlobalSelection(selection)
                                    viewModel.setCursorPosition(selection.end)
                                }
                            )
                        }
                    }

                    TextButton(onClick = { viewModel.addChecklistItem(obj.id) }) {
                        Text("+ Add Item", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            else -> Unit
        }
        if (isSelected && activeTool == ActiveTool.SELECT) {
            ResizeHandles(
                onResize = { dx, dy ->
                    viewModel.resizeObject(pageIndex, obj.id, dx, dy, pageWidth, pageHeight)
                }
            )
        }
    }
}

private fun ActiveTool.allowsListTyping() = this == ActiveTool.LINEAR_TEXT || this == ActiveTool.LIST || this == ActiveTool.TEXT

@Composable
fun RenderTextBlock(
    pageIndex: Int,
    obj: NoteObject,
    isSelected: Boolean,
    editingEnabled: Boolean,
    viewModel: NoteEditorViewModel,
    pageScale: Float
) {
    val payload = obj.payload as? TextPayload ?: return
    ManualLinearTextEditor(
        payload = payload,
        widthPoints = obj.bounds.width,
        uiScale = pageScale,
        editingEnabled = editingEnabled,
        isSelected = isSelected,
        activeStyle = viewModel.uiState.value.textStyle,
        selection = viewModel.uiState.value.globalSelection,
        onTextChange = { newText, newSpans ->
            val updatedPayload = payload.copy(text = newText, spans = newSpans.toMutableList())
            viewModel.updateObjectPayload(pageIndex, obj.id, updatedPayload)
        },
        onSelectionChange = { selection ->
            viewModel.selectObject(obj.id)
            viewModel.updateGlobalSelection(selection)
            viewModel.setCursorPosition(selection.end)
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorBottomToolbar(
    state: EditorState,
    onToolSelect: (ActiveTool) -> Unit,
    onTextStyleChange: (TextStyleData) -> Unit,
    onDrawColorChange: (Int) -> Unit,
    onDrawWidthChange: (Float) -> Unit,
    onBrushStyleChange: (BrushStyle) -> Unit,
    onImagePicker: () -> Unit,
    onTextColorChange: (Int) -> Unit,
    onCheckListSelect:()->Unit,
    onDelete:()-> Unit,
    onListSelection :(ListMarker, OrderedListStyle?, BulletListStyle?)-> Unit,
    onListIndentChange: (Int) -> Unit,
    modifier: Modifier = Modifier
){
    var showColorPicker by remember { mutableStateOf(false) }
    var showListOptions by remember { mutableStateOf(false) }
    val isImeVisible = WindowInsets.isImeVisible
    val currentColor = when (state.activeTool) {
        ActiveTool.DRAW -> state.drawColor
        else -> state.textStyle.color
    }

    if (showColorPicker) {
        ColorPickerBottomSheet(
            initialColor = currentColor,
            onColorSelected = { color ->
                when (state.activeTool) {
                    ActiveTool.DRAW -> onDrawColorChange(color)
                    ActiveTool.LINEAR_TEXT, ActiveTool.TEXT, ActiveTool.LIST -> onTextColorChange(color)
                    else -> onTextColorChange(color)
                }
            },
            onDismissRequest = { showColorPicker = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (state.activeTool) {
            ActiveTool.TEXT, ActiveTool.LINEAR_TEXT -> {
                if (!isImeVisible) {
                    HoveringTextToolbar(
                        style = state.textStyle,
                        onColorChange = onTextColorChange,
                        onStyleChange = onTextStyleChange
                    )
                }
            }

            ActiveTool.DRAW -> {
                DrawToolSubToolbar(
                    brushStyle = state.brushStyle,
                    color = state.drawColor,
                    width = state.drawWidth,
                    onColorChange = onDrawColorChange,
                    onWidthChange = onDrawWidthChange,
                    onBrushStyleChange = onBrushStyleChange
                )
            }

            ActiveTool.LIST -> {
                ListToolSubToolbar(
                    onMarkerSelect = { marker, orderedStyle, bulletStyle ->
                        onListSelection(marker, orderedStyle, bulletStyle)
                        showListOptions = false
                        onToolSelect(ActiveTool.LINEAR_TEXT)
                    },
                    onIndentChange = onListIndentChange
                )
            }

            else -> Unit
        }

        if (state.activeTool == ActiveTool.LINEAR_TEXT && showListOptions) {
            ListToolSubToolbar(
                onMarkerSelect = { marker, orderedStyle, bulletStyle ->
                    onListSelection(marker, orderedStyle, bulletStyle)
                    showListOptions = false
                },
                onIndentChange = onListIndentChange
            )
        }

        // Removed UniversalColorToolbar


        EditorGlassContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ColorCircle(
                    color = Color(currentColor),
                    selected = false,
                    onClick = { showColorPicker = true }
                )
                
                Spacer(modifier = Modifier.width(8.dp))
                
                ToolbarIcon(Icons.Default.EditNote, "Page writing", state.activeTool == ActiveTool.LINEAR_TEXT) {
                    onToolSelect(ActiveTool.LINEAR_TEXT)
                }
                ToolbarIcon(Icons.Default.NearMe, "Select objects", state.activeTool == ActiveTool.SELECT) {
                    onToolSelect(ActiveTool.SELECT)
                }
                ToolbarIcon(Icons.Default.TextFields, "Text block", state.activeTool == ActiveTool.TEXT) {
                    onToolSelect(ActiveTool.TEXT)
                }
                ToolbarIcon(Icons.Default.Brush, "Draw", state.activeTool == ActiveTool.DRAW) {
                    onToolSelect(ActiveTool.DRAW)
                }
                ToolbarIcon(Icons.Default.Image, "Insert image", state.activeTool == ActiveTool.IMAGE_PICKER) {
                    onToolSelect(ActiveTool.IMAGE_PICKER)
                    onImagePicker()
                }
                ToolbarIcon(Icons.Default.Checklist, "List options", state.activeTool == ActiveTool.LIST) {
                    if (state.activeTool == ActiveTool.LINEAR_TEXT) showListOptions = !showListOptions
                    else onToolSelect(ActiveTool.LIST)
                }
                ToolbarIcon(Icons.Default.AutoAwesome, "AI tools", state.activeTool == ActiveTool.AI_TOOL) {
                    onToolSelect(ActiveTool.AI_TOOL)
                }
                if (state.selectedObjectId != null) {

                    ToolbarIcon(Icons.Default.Delete, "Delete selection", false) {
                        onDelete()
                    }
                }
            }
        }
    }
}

@Composable
fun ToolbarIcon(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
    ) {
        IconButton(
            modifier = Modifier.focusProperties { canFocus = false },
            onClick = onClick
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
            )
        }
    }
}


@Composable
fun DrawToolSubToolbar(
    brushStyle: BrushStyle,
    color: Int,
    width: Float,
    onColorChange: (Int) -> Unit,
    onWidthChange: (Float) -> Unit,
    onBrushStyleChange: (BrushStyle) -> Unit
) {

    var showColorPicker by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    EditorGlassContainer(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            ColorCircle(
                color = Color(color),
                selected = false,
                onClick = { showColorPicker = true }
            )

            Spacer(modifier = Modifier.width(10.dp))

            VerticalDivider(modifier = Modifier
                .height(24.dp)
                .width(2.dp), color = MaterialTheme.colorScheme.onSurface)

            ToolbarIcon(Icons.Default.Remove, "Decrease stroke width", true) {
                onWidthChange((width - 1f).coerceAtLeast(2f))
            }
            Spacer(modifier=Modifier.width(6.dp))
            Box {
                OutlinedButton(
                    onClick = { expanded = true },
                    border = BorderStroke(width = 2.dp, color = MaterialTheme.colorScheme.secondary)
                ) {
                    Text(width.toInt().toString(), color = MaterialTheme.colorScheme.secondary)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    val sizes = listOf(2, 4, 6, 8, 10, 12, 14, 20, 30)
                    sizes.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.toString()) },
                            onClick = {
                                onWidthChange(s.toFloat().coerceAtLeast(2f).coerceAtMost(40f))
                                expanded = false
                            }
                        )
                    }
                }
            }
            Spacer(modifier=Modifier.width(6.dp))
            ToolbarIcon(Icons.Default.Add, "Increase stroke width", true) {
                onWidthChange((width + 1f).coerceAtMost(40f))
            }

            Spacer(modifier=Modifier.width(6.dp))

            VerticalDivider(modifier = Modifier
                .height(24.dp)
                .width(2.dp), color = MaterialTheme.colorScheme.onSurface)

            Spacer(modifier=Modifier.width(6.dp))

            ToolbarIcon(Icons.Default.Edit, "Pen", brushStyle == BrushStyle.PEN) {
                onBrushStyleChange(BrushStyle.PEN)
            }
            ToolbarIcon(Icons.Default.Create, "Pencil", brushStyle == BrushStyle.PENCIL) {
                onBrushStyleChange(BrushStyle.PENCIL)
            }
            ToolbarIcon(Icons.Default.Brush, "Marker", brushStyle == BrushStyle.MARKER) {
                onBrushStyleChange(BrushStyle.MARKER)
            }
            ToolbarIcon(Icons.Default.FormatPaint, "Highlighter", brushStyle == BrushStyle.HIGHLIGHTER) {
                onBrushStyleChange(BrushStyle.HIGHLIGHTER)
            }
            ToolbarIcon(Icons.Default.Clear, "Eraser", brushStyle == BrushStyle.ERASER) {
                onBrushStyleChange(BrushStyle.ERASER)
            }

            Spacer(modifier = Modifier.width(10.dp))
/*

            Slider(
                value = width,
                onValueChange = onWidthChange,
                valueRange = 2f..20f,
                modifier = Modifier.width(150.dp)
            )
*/
        }
    }
    if (showColorPicker) {
        ColorPickerBottomSheet(
            initialColor = color,
            onColorSelected = { color ->
                onColorChange(color)
            },
            onDismissRequest = { showColorPicker = false }
        )
    }
}

@Composable
fun ColorCircle(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = color,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .size(28.dp)
            .border(width = 2.dp, color = MaterialTheme.colorScheme.onSurface, shape = CircleShape)
    ) {}
}

@Composable
private fun ZoomedPageOverlay() {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val handleRadius = 7.dp.toPx()
                drawRoundRect(
                    color = colors.primary,
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                    ),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
                listOf(
                    Offset(handleRadius, handleRadius),
                    Offset(size.width - handleRadius, handleRadius),
                    Offset(handleRadius, size.height - handleRadius),
                    Offset(size.width - handleRadius, size.height - handleRadius)
                ).forEach { center ->
                    drawCircle(color = colors.onPrimary, radius = handleRadius, center = center)
                    drawCircle(
                        color = colors.primary,
                        radius = handleRadius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
    )
}

@Composable
fun EditorGlassContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        GlassEffect(
            modifier = modifier,
            cornerRadius = 24.dp,
            content = content
        )
    } else {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
            modifier = modifier
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                content = content
            )
        }
    }
    /*if (showPageSettings) {
        PageSettingsDialog(
            isNoteLevel = true,
            page = state.content.pages.getOrNull(state.currentPageIndex),
            noteMetadata = state.noteMetadata,
            offlineModelDownloadState = state.offlineModelDownloadState,
            offlineModelStatusMessage = state.offlineModelStatusMessage,
            onOfflineModelDownload = { viewModel.downloadOfflineModel(context) },
            onDismiss = { showPageSettings = false },
            onApply = { textSize, background, padding, border, textColor, drawColor ->
                viewModel.updateNoteLevelDefaults(
                    textSize = textSize,
                    background = background,
                    padding = padding,
                    border = border,
                    textColor = textColor,
                    drawColor = drawColor
                )
                showPageSettings = false
            }
        )
    }*/
}

private fun normalizedRect(start: Offset, end: Offset): Rect {
    return Rect(
        left = minOf(start.x, end.x),
        top = minOf(start.y, end.y),
        right = maxOf(start.x, end.x),
        bottom = maxOf(start.y, end.y)
    )
}

private fun estimateFlowEntryHeightPoints(
    entry: LinearContentEntry,
    obj: NoteObject?,
    contentWidthPoints: Float
): Float {
    return when (entry.type) {
        ObjectType.LINEAR_TEXT -> {
            val fontSize = entry.style.fontSize.coerceAtLeast(8f)
            val charsPerLine = (contentWidthPoints / (fontSize * 0.58f)).toInt().coerceAtLeast(8)
            val wrappedLines = entry.value
                .ifBlank { " " }
                .split('\n')
                .sumOf { line -> maxOf(1, (line.length + charsPerLine - 1) / charsPerLine) }
            (wrappedLines * fontSize * 1.45f + 16f).coerceAtLeast(42f)
        }
        ObjectType.LIST -> {
            val payload = obj?.payload as? ListPayload
            val items = payload?.items.orEmpty()
            if (items.isEmpty()) {
                42f
            } else {
                items.sumOf { item ->
                    val fontSize = item.style.fontSize.coerceAtLeast(8f)
                    val textWidth = (contentWidthPoints - 42f).coerceAtLeast(80f)
                    val charsPerLine = (textWidth / (fontSize * 0.58f)).toInt().coerceAtLeast(8)
                    val lineCount = item.text
                        .ifBlank { " " }
                        .split('\n')
                        .sumOf { line -> maxOf(1, (line.length + charsPerLine - 1) / charsPerLine) }
                    (lineCount * fontSize * 1.45f + 12f).toDouble()
                }.toFloat().coerceAtLeast(42f)
            }
        }
        ObjectType.IMAGE, ObjectType.DRAWING, ObjectType.TEXT, ObjectType.CHECKLIST -> entry.bounds.height.coerceAtLeast(42f)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayerReorderBottomSheet(
    currentPage: PageData?,
    selectedObjectId: String?,
    onDismiss: () -> Unit,
    onReorder: (Int, Int) -> Unit,
    onSelect: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    val layerItems = remember(currentPage) { 
        currentPage?.renderableItems?.sortedByDescending { obj ->
            currentPage.linearContent.find { it.objectId == obj.id }?.layer ?: obj.layer
        }.orEmpty() 
    }

    val currentOnReorder by rememberUpdatedState(onReorder)

    var draggedItemIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val listState = rememberLazyListState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp)
        ) {
            Text(
                "Reorder Layers",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                val item = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                                    offset.y >= it.offset && offset.y <= it.offset + it.size
                                }
                                if (item != null) {
                                    draggedItemIndex = item.index
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffset += Offset(0f, dragAmount.y)

                                val currentDraggedIndex =
                                    draggedItemIndex ?: return@detectDragGesturesAfterLongPress
                                val draggedItemInfo =
                                    listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == currentDraggedIndex }
                                if (draggedItemInfo != null) {
                                    val centerY =
                                        draggedItemInfo.offset + (draggedItemInfo.size / 2f) + dragOffset.y
                                    val targetItem = listState.layoutInfo.visibleItemsInfo.find {
                                        centerY >= it.offset && centerY <= it.offset + it.size && it.index != currentDraggedIndex
                                    }

                                    if (targetItem != null) {
                                        val oldPos = draggedItemInfo.offset.toFloat()
                                        val newPos = targetItem.offset.toFloat()

                                        // Reorder in UI state (Note: layers are sortedByDescending, so reorder mapping might be inverted if not careful)
                                        // But here we reorder the list we derived.
                                        currentOnReorder(currentDraggedIndex, targetItem.index)
                                        draggedItemIndex = targetItem.index
                                        dragOffset += Offset(0f, oldPos - newPos)
                                    }
                                }
                            },
                            onDragEnd = {
                                draggedItemIndex = null
                                dragOffset = Offset.Zero
                            },
                            onDragCancel = {
                                draggedItemIndex = null
                                dragOffset = Offset.Zero
                            }
                        )
                    }
            ) {
                itemsIndexed(layerItems, key = { _, item -> item.id }) { index, item ->
                    val isDragged = index == draggedItemIndex
                    val scale by animateFloatAsState(if (isDragged) 1.05f else 1f)
                    
                    val effectiveLayer = currentPage?.linearContent?.find { it.objectId == item.id }?.layer ?: item.layer
                    LayerReorderItem(
                        obj = item,
                        effectiveLayer = effectiveLayer,
                        isSelected = selectedObjectId == item.id,
                        isDragged = isDragged,
                        dragOffset = dragOffset.y,
                        modifier = Modifier
                            .animateItem()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                if (isDragged) {
                                    translationY = dragOffset.y
                                }
                            }
                            .zIndex(if (isDragged) 10f else 1f),
                        onSelect = { onSelect(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
fun LayerReorderItem(
    obj: NoteObject,
    effectiveLayer: Int,
    isSelected: Boolean,
    isDragged: Boolean,
    dragOffset: Float,
    modifier: Modifier = Modifier,
    onSelect: () -> Unit
) {
    Surface(
        onClick = onSelect,
        color = if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f) else Color.Transparent,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                when (val payload = obj.payload) {
                    is ImagePayload -> {
                        val context = LocalContext.current
                        val imageModel = remember(payload.uri) { getLocalImageModel(context, payload.uri) }
                        AsyncImage(
                            model = imageModel,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    is DrawingPayload -> {
                        MiniDrawingThumbnail(payload = payload, modifier = Modifier
                            .fillMaxSize()
                            .padding(2.dp))
                    }
                    else -> {
                        Icon(
                            imageVector = when (obj.type) {
                                ObjectType.TEXT -> Icons.Default.TextFields
                                ObjectType.IMAGE -> Icons.Default.Image
                                ObjectType.DRAWING -> Icons.Default.Brush
                                ObjectType.LIST -> Icons.Default.Checklist
                                ObjectType.CHECKLIST -> Icons.Default.CheckBox
                                ObjectType.LINEAR_TEXT -> Icons.Default.EditNote
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (obj.type) {
                        ObjectType.DRAWING -> "Drawing Layer"
                        ObjectType.IMAGE -> "Image Layer"
                        ObjectType.TEXT -> "Text Block"
                        ObjectType.LIST -> "List Object"
                        else -> "Object"
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Layer $effectiveLayer",
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
            }

            Icon(
                imageVector = Icons.Default.DragHandle,
                contentDescription = "Reorder",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            )
        }
    }
}
