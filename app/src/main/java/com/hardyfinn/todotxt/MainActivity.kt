@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)

package com.hardyfinn.todotxt

import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.content.SharedPreferences
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

private val Ink = Color(0xFF111827)
private val Grey = Color(0xFF4B5563)
private val Faint = Color(0xFF6B7280)
private val Line = Color(0xFFE5E7EB)
private val Bar = Color(0xFFF9FAFB)
private val Blue = Color(0xFF1D4ED8)
private val TagInk = Color(0xFF1E40AF)
private val TagBg = Color(0xFFEFF6FF)
private val Red = Color(0xFFB91C1C)

class MainActivity : ComponentActivity() {
    private lateinit var store: Store
    /** Bumped by the "Add item" app-icon shortcut; the list then focuses the add bar. */
    private val addRequests = androidx.compose.runtime.mutableIntStateOf(0)

    private fun handleIntent(intent: Intent?) {
        if (intent?.action == ACTION_ADD) {
            addRequests.intValue++
            intent.action = null
        } else {
            takeShared(intent)
        }
    }

    /** Text shared from another app (Keep's Send): every line becomes an item at the top. */
    private fun takeShared(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        var text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        // Keep puts the note title on the first line; drop it when it matches the subject.
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
        val lines = text.lines()
        if (subject.isNotEmpty() && lines.firstOrNull()?.trim() == subject) {
            text = lines.drop(1).joinToString("\n")
        }
        val n = store.import(text)
        Toast.makeText(this, "Added $n item" + (if (n == 1) "" else "s"), Toast.LENGTH_SHORT).show()
        intent.action = null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        store = Store(File(filesDir, "todo.txt"))
        store.load()
        store.clearDone(prefs.getInt(KEY_CLEAR, 7))
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Blue, onPrimary = Color.White,
                    background = Color.White, surface = Color.White,
                    onBackground = Ink, onSurface = Ink,
                    surfaceContainerLow = Color.White,
                ),
            ) {
                App(store, prefs, addRequests.intValue)
            }
        }
    }
}

// Tick feedback (Hardy 2026-12-13): each step can be switched off on its own.
private const val TICK_HAPTIC = true      // tiny vibration on tap
private const val TICK_HOLD_MS = 600L     // struck-through row stays this long (0 = move at once)
private const val TICK_FADE_MS = 250      // then fades and shrinks away (0 = no animation)

private const val ACTION_ADD = "com.hardyfinn.todotxt.ADD"
private const val KEY_CLEAR = "clearDays"
private const val KEY_SIZE = "textSize"
private const val KEY_LINES = "rowLines"

@Composable
fun App(store: Store, prefs: SharedPreferences, addRequest: Int) {
    var onSettings by remember { mutableStateOf(false) }
    var textSize by remember { mutableIntStateOf(prefs.getInt(KEY_SIZE, 1)) }
    var rowLines by remember { mutableStateOf(prefs.getBoolean(KEY_LINES, false)) }
    var clearDays by remember { mutableIntStateOf(prefs.getInt(KEY_CLEAR, 7)) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(addRequest) { if (addRequest > 0) onSettings = false }

    Scaffold(
        containerColor = Color.White,
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            if (onSettings) {
                BackHandler { onSettings = false }
                SettingsScreen(
                    store = store,
                    textSize = textSize,
                    clearDays = clearDays,
                    onTextSize = { textSize = it; prefs.edit().putInt(KEY_SIZE, it).apply() },
                    rowLines = rowLines,
                    onRowLines = { rowLines = it; prefs.edit().putBoolean(KEY_LINES, it).apply() },
                    onClearDays = {
                        clearDays = it
                        prefs.edit().putInt(KEY_CLEAR, it).apply()
                        store.clearDone(it)
                    },
                    onBack = { onSettings = false },
                    say = { msg -> scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(msg) } },
                )
            } else {
                ListScreen(store, textSize, rowLines, snack, scope, addRequest, onSettings = { onSettings = true })
            }
        }
    }
}

/** Shows a message with UNDO; UNDO puts the list back exactly as it was. */
private fun undoable(scope: CoroutineScope, snack: SnackbarHostState, store: Store, msg: String, snap: List<Item>) {
    scope.launch {
        snack.currentSnackbarData?.dismiss()
        val r = snack.showSnackbar(msg, actionLabel = "UNDO", duration = SnackbarDuration.Short)
        if (r == SnackbarResult.ActionPerformed) store.restore(snap)
    }
}

@Composable
fun ListScreen(
    store: Store,
    textSize: Int,
    rowLines: Boolean,
    snack: SnackbarHostState,
    scope: CoroutineScope,
    addRequest: Int,
    onSettings: () -> Unit,
) {
    val addFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(addRequest) {
        if (addRequest > 0) {
            delay(150)
            runCatching { addFocus.requestFocus() }
            keyboard?.show()
        }
    }
    val fs: TextUnit = listOf(13, 14, 16)[textSize].sp
    val rowH: Dp = listOf(30, 32, 36)[textSize].dp
    val rowPx = with(LocalDensity.current) { rowH.toPx() }

    var draft by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showDone by remember { mutableStateOf(true) }
    var editing by remember { mutableStateOf<Item?>(null) }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableMapOf<Long, Int>() }
    val listState = rememberLazyListState()

    var tagFilter by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    if (searching) BackHandler { searching = false; query = "" }
    if (tagFilter != null && !searching) BackHandler { tagFilter = null }
    val pickTag: (String) -> Unit = { t -> tagFilter = if (tagFilter == t) null else t }

    fun matches(i: Item) = (tagFilter == null || i.tag == tagFilter) && (query.isBlank() ||
        i.text.contains(query.trim(), ignoreCase = true) || i.tag.contains(query.trim().removePrefix("#"), ignoreCase = true))

    val open = store.items.filter { !it.done && matches(it) }
    val done = store.items.filter { it.done && matches(it) }
    val totalOpen = store.items.count { !it.done }
    val totalDone = store.items.size - totalOpen

    // Ticking: box fills and text is struck through, then the row fades and shrinks, then moves to Done.
    // Tapping the box again during the hold cancels it.
    val view = LocalView.current
    val ticking = remember { mutableStateMapOf<Long, Int>() }   // 1 = struck, 2 = leaving
    val tickJobs = remember { mutableMapOf<Long, Job>() }
    val tick: (Item) -> Unit = { item ->
        if (TICK_HAPTIC) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (item.done) {
            store.toggle(item.id)
        } else if (ticking.containsKey(item.id)) {
            tickJobs.remove(item.id)?.cancel()
            ticking.remove(item.id)
        } else {
            ticking[item.id] = 1
            tickJobs[item.id] = scope.launch {
                delay(TICK_HOLD_MS)
                if (TICK_FADE_MS > 0) {
                    ticking[item.id] = 2
                    delay(TICK_FADE_MS + 20L)
                }
                tickJobs.remove(item.id)
                ticking.remove(item.id)
                if (store.items.none { it.id == item.id }) return@launch
                val snap = store.snapshot()
                store.toggle(item.id)
                undoable(scope, snack, store, "Done: ${item.text}", snap)
            }
        }
    }
    val remove: (Item) -> Unit = { item ->
        val snap = store.snapshot()
        store.delete(item.id)
        undoable(scope, snack, store, "Deleted: ${item.text}", snap)
    }
    // Dragging: swap with a neighbour once the row passes half of it. List positions equal store positions
    // here because drag is only on when nothing is filtered.
    fun trySwap(id: Long) {
        val idx = store.items.indexOfFirst { it.id == id }
        if (idx < 0) return
        val nextH = store.items.getOrNull(idx + 1)?.let { heights[it.id] }?.toFloat() ?: rowPx
        val prevH = store.items.getOrNull(idx - 1)?.let { heights[it.id] }?.toFloat() ?: rowPx
        val target = when {
            dragOffset > nextH / 2 && idx + 1 < store.firstDoneIndex() -> idx + 1
            dragOffset < -prevH / 2 && idx > 0 -> idx - 1
            else -> return
        }
        // The list holds on to its first visible row; keep the view still when that row takes part in the swap.
        val first = listState.firstVisibleItemIndex
        val firstOffset = listState.firstVisibleItemScrollOffset
        store.swap(idx, target)
        dragOffset += if (target > idx) -nextH else prevH
        if (idx == first || target == first) scope.launch { listState.scrollToItem(first, firstOffset) }
    }

    // Auto-scroll while a dragged row is held near the top or bottom edge; faster the closer it gets.
    val edgePx = with(LocalDensity.current) { 56.dp.toPx() }
    val maxStep = with(LocalDensity.current) { 14.dp.toPx() }
    LaunchedEffect(draggingId) {
        val id = draggingId ?: return@LaunchedEffect
        while (isActive && draggingId == id) {
            val info = listState.layoutInfo
            val row = info.visibleItemsInfo.firstOrNull { it.key == id }
            if (row != null) {
                val top = row.offset + dragOffset - info.viewportStartOffset
                val bottom = row.offset + row.size + dragOffset
                val step = when {
                    top < edgePx -> -maxStep * ((edgePx - top) / edgePx).coerceIn(0f, 1f)
                    bottom > info.viewportEndOffset - edgePx ->
                        maxStep * ((bottom - (info.viewportEndOffset - edgePx)) / edgePx).coerceIn(0f, 1f)
                    else -> 0f
                }
                if (step != 0f) {
                    val used = listState.scrollBy(step)
                    dragOffset += used
                    trySwap(id)
                }
            }
            withFrameNanos { }
        }
    }

    // After adding: jump to the top so the new item is in view, and flash it briefly.
    // (A list keeps its place when something is added above, so without this the new row can sit just out of sight.)
    var flashId by remember { mutableStateOf<Long?>(null) }
    fun showNew(id: Long?) {
        if (id == null) return
        if (query.isNotBlank()) query = ""
        flashId = id
        scope.launch {
            listState.animateScrollToItem(0)
            delay(900)
            if (flashId == id) flashId = null
        }
    }

    // Duplicate warning: same text (ignoring case and spaces) already open -> not added unless "ADD ANYWAY";
    // already in Done -> offer to bring it back instead.
    fun addDraft() {
        if (draft.isBlank()) return
        val raw = draft
        val key = Store.splitTag(raw).first.lowercase().replace(Regex("""\s+"""), " ")
        val twin = store.items.firstOrNull { it.text.lowercase().replace(Regex("""\s+"""), " ") == key }
        draft = ""
        if (twin == null) {
            showNew(store.add(raw, tagFilter.orEmpty()))
            return
        }
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            val r = snack.showSnackbar(
                if (twin.done) "In Done: ${twin.text}" else "Already on the list: ${twin.text}",
                actionLabel = if (twin.done) "BRING BACK" else "ADD ANYWAY",
                duration = SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) {
                if (twin.done) { store.toggle(twin.id); showNew(twin.id) } else showNew(store.add(raw, tagFilter.orEmpty()))
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        // Header
        Row(
            Modifier.fillMaxWidth().height(48.dp).padding(start = 12.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (searching) {
                SmallField(
                    value = query,
                    onChange = { query = it },
                    hint = "Search",
                    fs = 15.sp,
                    modifier = Modifier.weight(1f),
                    autoCaps = false,
                )
                IconButton(onClick = { searching = false; query = "" }) {
                    Icon(Icons.Filled.Close, contentDescription = "Close search", tint = Ink)
                }
            } else {
                // Tap the title to jump to the top of the list.
                Row(
                    Modifier.fillMaxHeight().clickable { scope.launch { listState.animateScrollToItem(0) } },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("todo.txt", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Spacer(Modifier.width(8.dp))
                    Text("$totalOpen · $totalDone done", fontSize = 12.sp, color = Grey)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { searching = true }) {
                    Icon(Icons.Filled.Search, contentDescription = "Search", tint = Ink)
                }
                IconButton(onClick = onSettings) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Settings", tint = Ink)
                }
            }
        }
        HorizontalDivider(color = Line)
        tagFilter?.let { t ->
            Row(
                Modifier.fillMaxWidth().height(40.dp).background(TagBg).padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("#$t only", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TagInk, modifier = Modifier.weight(1f))
                // Share or email the open items with this tag (☐ lines, so they import back into todo.txt too).
                TextButton(onClick = {
                    val lines = store.items.filter { !it.done && it.tag == t }.joinToString("\n") { "☐ " + it.text }
                    shareText(context, "#$t", lines)
                }) { Text("Share", color = TagInk, fontWeight = FontWeight.SemiBold) }
                TextButton(onClick = { tagFilter = null }) { Text("Show all ✕", color = TagInk) }
            }
            HorizontalDivider(color = Line)
        }

        // Add bar: new items go to the top, right under it.
        Row(
            Modifier.fillMaxWidth().height(40.dp).background(Bar).padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("+", fontSize = 18.sp, color = Grey)
            Spacer(Modifier.width(8.dp))
            SmallField(
                value = draft,
                onChange = { draft = it },
                hint = "Add item  (#tag optional)",
                fs = fs,
                modifier = Modifier.weight(1f).focusRequester(addFocus),
                onDone = { addDraft() },
            )
            TextButton(onClick = { addDraft() }) { Text("Add", fontWeight = FontWeight.SemiBold) }
        }
        HorizontalDivider(color = Line)

        LazyColumn(Modifier.weight(1f).fillMaxWidth().imePadding(), state = listState) {
            items(open, key = { it.id }) { item ->
                val dragging = draggingId == item.id
                val handle = if (searching || tagFilter != null) null else Modifier.pointerInput(item.id, rowPx) {
                    detectDragGestures(
                        onDragStart = { draggingId = item.id; dragOffset = 0f },
                        onDragEnd = { draggingId = null; dragOffset = 0f; store.save() },
                        onDragCancel = { draggingId = null; dragOffset = 0f; store.save() },
                        onDrag = { change, amount ->
                            change.consume()
                            dragOffset += amount.y
                            trySwap(item.id)
                        },
                    )
                }
                Box(
                    Modifier
                        .onSizeChanged { heights[item.id] = it.height }
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (dragging) dragOffset else 0f
                            shadowElevation = if (dragging) 6f else 0f
                        },
                ) {
                    val phase = ticking[item.id] ?: 0
                    androidx.compose.animation.AnimatedVisibility(
                        visible = phase < 2,
                        exit = fadeOut(tween(TICK_FADE_MS)) + shrinkVertically(tween(TICK_FADE_MS)),
                    ) {
                        SwipeRow(onDelete = { remove(item) }) {
                            ItemRow(
                                item = if (phase > 0) item.copy(done = true) else item,
                                lines = rowLines,
                                flash = flashId == item.id,
                                fs = fs, rowH = rowH,
                                onTick = { tick(item) },
                                onOpen = { editing = item },
                                menu = listOf(
                                    "Move to top" to { store.moveToTop(item.id) },
                                    "Move to bottom" to { store.moveToBottom(item.id) },
                                    "Share" to { shareText(context, item.text, item.text) },
                                ),
                                handle = handle,
                                onTag = pickTag,
                            )
                        }
                    }
                }
            }
            if (open.isEmpty()) {
                item(key = "empty") {
                    Text(
                        if (query.isNotBlank() || tagFilter != null) "No matches" else "Nothing to do 🎉",
                        fontSize = 15.sp, color = Grey,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            item(key = "done-header") {
                Row(
                    Modifier.fillMaxWidth().background(Bar).clickable { showDone = !showDone }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        "DONE ${done.size} " + if (showDone) "▾" else "▸",
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Grey, letterSpacing = 0.6.sp,
                    )
                }
            }
            if (showDone) {
                items(done, key = { it.id }) { item ->
                    SwipeRow(onDelete = { remove(item) }) {
                        ItemRow(
                            item = item, fs = (fs.value - 1).sp, rowH = rowH - 2.dp,
                            lines = rowLines,
                            onTick = { tick(item) },
                            onOpen = { editing = item },
                            menu = listOf("Share" to { shareText(context, item.text, item.text) }),
                            handle = null,
                            onTag = pickTag,
                        )
                    }
                }
            }
        }
    }

    editing?.let { item ->
        EditSheet(
            item = item,
            tags = store.allTags,
            onDismiss = { editing = null },
            onSave = { text, tag ->
                val (t, inlineTag) = Store.splitTag(text)
                store.update(item.id, t, if (inlineTag.isNotEmpty()) inlineTag else tag)
                editing = null
            },
            onDelete = { editing = null; remove(item) },
        )
    }
}

@Composable
fun SwipeRow(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false
        },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(Color(0xFFFEE2E2)).padding(end = 16.dp),
                contentAlignment = Alignment.CenterEnd,
            ) { Text("Delete", color = Red, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        },
    ) { content() }
}

@Composable
fun ItemRow(
    item: Item,
    fs: TextUnit,
    rowH: Dp,
    onTick: () -> Unit,
    onOpen: () -> Unit,
    handle: Modifier?,
    onTag: (String) -> Unit = {},
    menu: List<Pair<String, () -> Unit>> = emptyList(),
    flash: Boolean = false,
    lines: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(if (flash) Color(0xFFFEF3C7) else Color.White, tween(if (flash) 120 else 700), label = "flash")
    var menuOpen by remember { mutableStateOf(false) }
    // Long text wraps; the box, tag and handle stay lined up with the first line.
    val lineH = fs * 1.4f
    val linePx = with(LocalDensity.current) { lineH.toDp() }
    val padV = ((rowH - linePx) / 2).coerceAtLeast(2.dp)
    Row(
        modifier.fillMaxWidth().heightIn(min = rowH).background(bg)
            .then(
                if (lines) Modifier.drawBehind {
                    val y = size.height - 0.5f
                    drawLine(Color(0xFFF0F1F3), Offset(12.dp.toPx(), y), Offset(size.width, y), strokeWidth = 1f)
                } else Modifier,
            ).combinedClickable(
            onClick = onOpen,
            onLongClick = if (menu.isEmpty()) null else ({ menuOpen = true }),
        ),
        verticalAlignment = Alignment.Top,
    ) {
        // Long-press menu (Move to top / bottom, Share).
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            for ((label, action) in menu) {
                DropdownMenuItem(text = { Text(label) }, onClick = { menuOpen = false; action() })
            }
        }
        Box(
            Modifier.width(48.dp).height(rowH).clickable(onClick = onTick),
            contentAlignment = Alignment.Center,
        ) {
            if (item.done) {
                Box(
                    Modifier.size(15.dp).background(Color(0xFF9CA3AF), RoundedCornerShape(3.dp)),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, contentDescription = "Untick", tint = Color.White, modifier = Modifier.size(12.dp)) }
            } else {
                Box(Modifier.size(15.dp).border(1.5.dp, Faint, RoundedCornerShape(3.dp)))
            }
        }
        Text(
            item.text,
            fontSize = fs,
            color = if (item.done) Faint else Ink,
            textDecoration = if (item.done) TextDecoration.LineThrough else null,
            lineHeight = lineH,
            modifier = Modifier.weight(1f).padding(vertical = padV),
        )
        if (item.tag.isNotEmpty()) {
            // Tap the tag to show only items with that tag; tap again (or the bar at the top) to show all.
            Box(Modifier.height(rowH).clickable { onTag(item.tag) }, contentAlignment = Alignment.Center) {
            Text(
                item.tag,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (item.done) Faint else TagInk,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp)
                    .background(if (item.done) Bar else TagBg, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
            }
        }
        if (handle != null) {
            Icon(
                Icons.Filled.Menu,
                contentDescription = "Drag to reorder",
                tint = Color(0xFFC4C8CF),
                modifier = handle.width(36.dp).height(rowH).padding(horizontal = 10.dp, vertical = 6.dp),
            )
        } else {
            Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
fun SmallField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    fs: TextUnit,
    modifier: Modifier = Modifier,
    autoCaps: Boolean = true,
    onDone: (() -> Unit)? = null,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(fontSize = fs, color = Ink),
        cursorBrush = SolidColor(Blue),
        keyboardOptions = KeyboardOptions(
            capitalization = if (autoCaps) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
            imeAction = ImeAction.Done,
        ),
        // A custom onDone keeps the keyboard open, so several items can be added in a row.
        keyboardActions = if (onDone != null) KeyboardActions(onDone = { onDone() }) else KeyboardActions.Default,
        modifier = modifier,
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(hint, fontSize = fs, color = Faint)
                inner()
            }
        },
    )
}

@Composable
fun EditSheet(
    item: Item,
    tags: List<String>,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
) {
    var text by remember(item.id) { mutableStateOf(item.text) }
    var tag by remember(item.id) { mutableStateOf(item.tag) }
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = Color.White) {
        Column(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Item") },
                minLines = 1,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Tag", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Grey)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = tag.isEmpty(), onClick = { tag = "" }, label = { Text("none") })
                for (t in tags) {
                    FilterChip(selected = tag == t, onClick = { tag = t }, label = { Text(t) })
                }
            }
            OutlinedTextField(
                value = tag,
                onValueChange = { tag = Store.cleanTag(it) },
                label = { Text("New tag") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDelete) { Text("Delete", color = Red, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onSave(text, tag) },
                    enabled = text.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Blue),
                    shape = RoundedCornerShape(8.dp),
                ) { Text("Save") }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    store: Store,
    textSize: Int,
    clearDays: Int,
    onTextSize: (Int) -> Unit,
    rowLines: Boolean,
    onRowLines: (Boolean) -> Unit,
    onClearDays: (Int) -> Unit,
    onBack: () -> Unit,
    say: (String) -> Unit,
) {
    val context = LocalContext.current
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(store.asText().toByteArray()) }
            }.onSuccess { say("Exported ${store.items.size} items") }.onFailure { say("Export failed") }
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
            }.onSuccess { say("Imported ${store.import(it)} items") }.onFailure { say("Import failed") }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Ink) }
            Text("Settings", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
        }
        HorizontalDivider(color = Line)

        Section("Clear done items") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = clearDays == 1, onClick = { onClearDays(1) }, label = { Text("After 1 day") })
                FilterChip(selected = clearDays == 7, onClick = { onClearDays(7) }, label = { Text("After 7 days") })
                FilterChip(selected = clearDays < 0, onClick = { onClearDays(-1) }, label = { Text("Never") })
                TextButton(onClick = { store.clearDone(0); say("Done items cleared") }) { Text("Clear now") }
            }
        }
        Section("Text size") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Small", "Normal", "Large").forEachIndexed { i, name ->
                    FilterChip(selected = textSize == i, onClick = { onTextSize(i) }, label = { Text(name) })
                }
            }
        }
        Section("Row lines") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = !rowLines, onClick = { onRowLines(false) }, label = { Text("Off") })
                FilterChip(selected = rowLines, onClick = { onRowLines(true) }, label = { Text("Faint lines") })
            }
        }
        ActionRow("Export to file", "Saves the list as a .txt file wherever you choose") { exporter.launch("todo.txt") }
        ActionRow("Import from file", "Adds the lines of a .txt file to the top of the list") {
            importer.launch(arrayOf("text/*"))
        }
        Spacer(Modifier.weight(1f))
        Text(
            "Stored only on this phone. No account, no sync, no internet permission.",
            fontSize = 12.sp, color = Grey, modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(title, fontSize = 15.sp, color = Ink)
        content()
    }
    HorizontalDivider(color = Line)
}

@Composable
private fun ActionRow(title: String, sub: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, fontSize = 15.sp, color = Ink)
        Text(sub, fontSize = 12.sp, color = Grey)
    }
    HorizontalDivider(color = Line)
}

/** Opens Android's share menu (email, messages, Keep...) with plain text. */
fun shareText(context: Context, subject: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Share"))
}
