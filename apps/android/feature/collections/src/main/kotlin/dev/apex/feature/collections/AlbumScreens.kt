package dev.apex.feature.collections

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import dev.apex.designsystem.component.ApexButton
import dev.apex.designsystem.component.ApexButtonVariant
import dev.apex.designsystem.component.ApexSheet
import dev.apex.designsystem.component.ApexSnackbarHost
import dev.apex.designsystem.component.ApexSnackbarHostState
import dev.apex.designsystem.component.ApexTextField
import dev.apex.designsystem.component.EmptyState
import dev.apex.designsystem.component.ErrorState
import dev.apex.designsystem.component.FloatingActionBar
import dev.apex.designsystem.component.LoadingState
import dev.apex.designsystem.format.pluralCountResource
import dev.apex.designsystem.generated.ApexIcons
import dev.apex.designsystem.theme.ApexTheme
import dev.apex.feature.photos.Disclosure
import dev.apex.feature.photos.GridDensity
import dev.apex.feature.photos.LocalApexImageLoader
import dev.apex.feature.photos.MediaActions
import dev.apex.feature.photos.MediaCells
import dev.apex.feature.photos.MediaEventsEffect
import dev.apex.feature.photos.MediaGrid
import dev.apex.feature.photos.MediaGridCallbacks
import dev.apex.feature.photos.MediaGridState
import dev.apex.feature.photos.MediaSheet
import dev.apex.feature.photos.MediaSheetHost
import dev.apex.feature.photos.PagingMediaCells
import dev.apex.feature.photos.SelectionHandlers
import dev.apex.feature.photos.SelectionState
import dev.apex.feature.photos.SelectionTopBar
import dev.apex.feature.photos.ViewerSessions
import dev.apex.feature.photos.ViewerSource
import dev.apex.feature.photos.selectionActions
import dev.apex.strings.R as StringsR
import kotlinx.coroutines.launch

/**
 * A titled media grid with selection, the floating action bar and undo: album detail, Favoritos, Videos.
 * [empty] renders when there is nothing to show.
 */
@Suppress("LongMethod", "LongParameterList")
@Composable
fun CollectionGridScreen(
    title: String,
    cellsFor: (GridDensity) -> MediaCells,
    isEmpty: Boolean,
    loading: Boolean,
    failed: Boolean,
    actions: MediaActions,
    onBack: () -> Unit,
    onOpen: (assetId: String, position: Int) -> Unit,
    onRetry: () -> Unit,
    empty: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    bottomAction: (@Composable () -> Unit)? = null,
    onRemoveFromAlbum: ((List<String>) -> Unit)? = null,
    onSetCover: ((String) -> Unit)? = null,
    topActions: @Composable RowScope.() -> Unit = {},
    snackbar: ApexSnackbarHostState = remember { ApexSnackbarHostState() }
) {
    val c = ApexTheme.colors
    val selection = remember { SelectionState() }
    val gridState = remember { MediaGridState() }
    var sheet by remember { mutableStateOf<MediaSheet?>(null) }
    val scope = rememberCoroutineScope()
    MediaEventsEffect(actions, snackbar, onSheet = { sheet = it })
    BackHandler(enabled = selection.active) { selection.clear() }
    Box(modifier.fillMaxSize().background(c.surface)) {
        Column(Modifier.fillMaxSize()) {
            if (selection.active) {
                SelectionTopBar(selection.count, selection::clear, onSelectAll = {
                    val cells = cellsFor(gridState.density)
                    selection.set(
                        (0 until cells.count).mapNotNull {
                            (cells.peek(it) as? dev.apex.feature.photos.GridCell.Media)?.asset
                        },
                        true
                    )
                })
            } else {
                CollectionTopBar(title, onBack, actions = topActions)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading -> LoadingState(Modifier.align(Alignment.Center))

                    failed -> ErrorState(
                        stringResource(StringsR.string.collections_album_error),
                        Modifier.align(Alignment.Center).padding(24.dp),
                        onRetry = onRetry
                    )

                    isEmpty -> empty()

                    else -> MediaGrid(
                        cellsFor = cellsFor,
                        state = gridState,
                        selection = selection,
                        contentPadding = PaddingValues(bottom = 96.dp),
                        callbacks = MediaGridCallbacks(
                            onOpen = { cell, position -> onOpen(cell.asset.id, position) },
                            onFavorite = { asset -> actions.favorite(listOf(asset), !asset.favorite) },
                            onShare = { asset -> actions.export(Disclosure.Share) { actions.share(listOf(asset)) } },
                            onDelete = { asset -> actions.trash(listOf(asset.id)) },
                            onDeleteSelection = { actions.trash(selection.selected.keys.toList()) }
                        )
                    )
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            ApexSnackbarHost(snackbar, Modifier.fillMaxWidth())
            if (!selection.active && bottomAction != null) {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.CenterEnd) { bottomAction() }
            }
            val selected = selection.selected.values.toList()
            val (primary, overflow) = selectionActions(
                selected,
                SelectionHandlers(
                    share = { actions.export(Disclosure.Share) { actions.share(selected) } },
                    addToAlbum = { sheet = MediaSheet.AddToAlbum(selected.map { it.id }) },
                    favorite = {
                        val all = selected.all { it.favorite }
                        actions.favorite(selected, !all)
                        selection.set(selected.map { it.copy(favorite = !all) }, true)
                    },
                    delete = {
                        actions.trash(selected.map { it.id })
                        selection.clear()
                    },
                    move = { sheet = MediaSheet.Move(selected) },
                    saveToPhone = { actions.export(Disclosure.SaveToPhone) { actions.saveToPhone(selected) } },
                    sendTelegram = { sheet = MediaSheet.Telegram(selected) },
                    removeFromAlbum = onRemoveFromAlbum?.let { remove ->
                        {
                            remove(selected.map { it.id })
                            selection.clear()
                        }
                    },
                    setCover = onSetCover?.let { set ->
                        {
                            selected.singleOrNull()?.let { set(it.id) }
                            selection.clear()
                        }
                    }
                )
            )
            FloatingActionBar(
                visible = selection.active,
                actions = primary,
                overflow = overflow,
                onClose = selection::clear
            )
        }
    }
    MediaSheetHost(sheet, actions, onClose = { sheet = null }, onDone = { scope.launch { selection.clear() } })
}

/** Album messages as snackbars; a deleted album leaves the screen. */
@Composable
private fun AlbumEffects(vm: AlbumViewModel, snackbar: ApexSnackbarHostState, navigation: CollectionsNavigation) {
    val message by vm.message.collectAsStateWithLifecycle()
    val deleted by vm.deleted.collectAsStateWithLifecycle()
    val resolved = message?.resolve()
    LaunchedEffect(resolved) {
        if (resolved != null) {
            vm.messageShown()
            snackbar.show(resolved)
        }
    }
    LaunchedEffect(deleted) { if (deleted) navigation.back() }
}

@Composable
fun AlbumRoute(albumId: String, navigation: CollectionsNavigation) {
    val vm = hiltViewModel<AlbumViewModel, AlbumViewModel.Factory>(key = "album:$albumId") { it.create(albumId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val items = vm.cells.collectAsLazyPagingItems()
    val monthItems = vm.monthCells.collectAsLazyPagingItems()
    val live = remember(items) { PagingMediaCells(items) }
    val liveMonth = remember(monthItems) { PagingMediaCells(monthItems) }
    val refresh = items.loadState.refresh
    val snackbar = remember { ApexSnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val undoLabel = stringResource(StringsR.string.common_action_undo)
    val album = (state as? Loadable.Ready)?.value
    val dialog by vm.dialog.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    AlbumEffects(vm, snackbar, navigation)
    CompositionLocalProvider(LocalApexImageLoader provides vm.imageLoader) {
        CollectionGridScreen(
            title = album?.title.orEmpty(),
            cellsFor = { if (it.dayHeaders) live else liveMonth },
            isEmpty = items.itemCount == 0 && refresh is LoadState.NotLoading,
            loading = state is Loadable.Loading || (items.itemCount == 0 && refresh is LoadState.Loading),
            failed = state is Loadable.Failed || (items.itemCount == 0 && refresh is LoadState.Error),
            actions = vm.actions,
            snackbar = snackbar,
            onBack = navigation.back,
            onOpen = { id, position -> openFromSnapshot(vm.sessions, live, id, position, navigation) },
            onRetry = {
                vm.load()
                items.retry()
            },
            onRemoveFromAlbum = { ids ->
                vm.remove(ids) { message, undo ->
                    scope.launch { if (snackbar.showUndo(message.resolve(context), undoLabel)) undo.undo() }
                }
            },
            onSetCover = vm::setCover,
            topActions = {
                if (album != null) {
                    AlbumMenu(onRename = { vm.showDialog(AlbumDialog.Rename) }, onDelete = { vm.showDialog(AlbumDialog.Delete) })
                }
            },
            bottomAction = {
                dev.apex.designsystem.component.ApexFab(
                    text = stringResource(StringsR.string.collections_album_add_photos),
                    icon = ApexIcons.ImagePlus,
                    onClick = { navigation.addToAlbum(albumId) }
                )
            },
            empty = {
                EmptyState(
                    title = stringResource(StringsR.string.collections_album_empty_title),
                    body = stringResource(StringsR.string.collections_album_empty_body),
                    icon = ApexIcons.SquareLibrary,
                    modifier = Modifier.fillMaxSize().padding(24.dp)
                ) {
                    ApexButton(
                        stringResource(StringsR.string.collections_album_add_photos),
                        { navigation.addToAlbum(albumId) },
                        variant = ApexButtonVariant.Primary,
                        leadingIcon = ApexIcons.ImagePlus
                    )
                }
            }
        )
    }
    if (album != null) {
        when (dialog) {
            AlbumDialog.Rename -> AlbumRenameSheet(album.title, busy, onSave = vm::rename, onDismiss = { vm.showDialog(null) })
            AlbumDialog.Delete -> AlbumDeleteDialog(album.title, onConfirm = vm::delete, onDismiss = { vm.showDialog(null) })
            null -> Unit
        }
    }
}

/**
 * The library as a picker (Nuevo álbum, Añadir fotos): taps select, `Siguiente` asks for the album name (new album) or
 * adds to [albumId] directly.
 */
@Suppress("LongMethod")
@Composable
fun LibraryPickerRoute(albumId: String?, albumTitle: String?, navigation: CollectionsNavigation, onCreated: (String?) -> Unit) {
    val vm: LibraryPickerViewModel = hiltViewModel()
    val items = vm.cells.collectAsLazyPagingItems()
    val monthItems = vm.monthCells.collectAsLazyPagingItems()
    val layout by vm.layout.collectAsStateWithLifecycle()
    val live = remember(items) { PagingMediaCells(items) }
    val liveMonth = remember(monthItems) { PagingMediaCells(monthItems) }
    val selection = remember { SelectionState() }
    val gridState = remember { MediaGridState() }
    var naming by remember { mutableStateOf(false) }
    val c = ApexTheme.colors
    CompositionLocalProvider(LocalApexImageLoader provides vm.imageLoader) {
        Box(Modifier.fillMaxSize().background(c.surface)) {
            Column(Modifier.fillMaxSize()) {
                CollectionTopBar(
                    title = if (selection.active) {
                        pluralCountResource(StringsR.plurals.common_count_selected, selection.count)
                    } else {
                        stringResource(StringsR.string.collections_picker_title)
                    },
                    onBack = navigation.back
                )
                Box(Modifier.weight(1f)) {
                    if (items.itemCount == 0 && items.loadState.refresh is LoadState.Loading) {
                        LoadingState(Modifier.align(Alignment.Center))
                    } else {
                        MediaGrid(
                            cellsFor = { if (it.dayHeaders) live else liveMonth },
                            state = gridState,
                            selection = selection,
                            layout = layout.takeIf { it.total > 0 },
                            pickMode = true,
                            contentPadding = PaddingValues(bottom = 96.dp),
                            callbacks = MediaGridCallbacks(onOpen = { cell, _ -> selection.toggle(cell.asset) }, onJump = vm::jumpTo)
                        )
                    }
                }
            }
            ApexButton(
                text = stringResource(
                    if (albumId ==
                        null
                    ) {
                        StringsR.string.collections_picker_next
                    } else {
                        StringsR.string.collections_picker_done
                    }
                ),
                onClick = {
                    if (albumId == null) {
                        naming = true
                    } else {
                        vm.actions.addToAlbum(albumId, albumTitle.orEmpty(), selection.selected.keys.toList())
                        onCreated(albumId)
                    }
                },
                enabled = selection.active,
                variant = ApexButtonVariant.Primary,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp)
            )
        }
    }
    if (naming) {
        val name = rememberTextFieldState()
        var error by remember { mutableStateOf<String?>(null) }
        val missing = stringResource(StringsR.string.collections_create_name_error)
        ApexSheet(onDismissRequest = { naming = false }, title = stringResource(StringsR.string.collections_new_album)) {
            ApexTextField(
                state = name,
                label = stringResource(StringsR.string.collections_create_title),
                placeholder = stringResource(StringsR.string.photos_album_name_hint),
                error = error,
                modifier = Modifier.fillMaxWidth()
            )
            ApexButton(
                stringResource(StringsR.string.collections_create_action),
                {
                    val title = name.text.toString().trim()
                    if (title.isEmpty()) {
                        error = missing
                    } else {
                        vm.actions.createAlbum(title, selection.selected.keys.toList())
                        naming = false
                        onCreated(null)
                    }
                },
                variant = ApexButtonVariant.Primary,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
        }
    }
}

/** Copy and icon of a filtered collection. */
internal data class FilterCopy(val title: Int, val emptyTitle: Int, val emptyBody: Int, val icon: ImageVector)

internal fun copyOf(filter: MediaFilter): FilterCopy = when (filter) {
    MediaFilter.Favorites -> FilterCopy(
        StringsR.string.collections_favorites,
        StringsR.string.collections_favorites_empty_title,
        StringsR.string.collections_favorites_empty_body,
        ApexIcons.Heart
    )

    MediaFilter.Videos -> FilterCopy(
        StringsR.string.collections_videos,
        StringsR.string.collections_videos_empty_title,
        StringsR.string.collections_videos_empty_body,
        ApexIcons.Video
    )

    MediaFilter.Screenshots -> FilterCopy(
        StringsR.string.collections_screenshots,
        StringsR.string.collections_screenshots_empty_title,
        StringsR.string.collections_screenshots_empty_body,
        ApexIcons.Smartphone
    )
}

/** Favoritos / Videos / Capturas. */
@Composable
fun FilteredRoute(filter: MediaFilter, navigation: CollectionsNavigation) {
    val vm = hiltViewModel<FilteredViewModel, FilteredViewModel.Factory>(key = "filtered:$filter") { it.create(filter) }
    val items = vm.cells.collectAsLazyPagingItems()
    val monthItems = vm.monthCells.collectAsLazyPagingItems()
    val live = remember(items) { PagingMediaCells(items) }
    val liveMonth = remember(monthItems) { PagingMediaCells(monthItems) }
    val refresh = items.loadState.refresh
    val copy = copyOf(filter)
    CompositionLocalProvider(LocalApexImageLoader provides vm.imageLoader) {
        CollectionGridScreen(
            title = stringResource(copy.title),
            cellsFor = { if (it.dayHeaders) live else liveMonth },
            isEmpty = items.itemCount == 0 && refresh is LoadState.NotLoading,
            loading = items.itemCount == 0 && refresh is LoadState.Loading,
            failed = items.itemCount == 0 && refresh is LoadState.Error,
            actions = vm.actions,
            onBack = navigation.back,
            onOpen = { id, position -> openFromSnapshot(vm.sessions, live, id, position, navigation) },
            onRetry = { items.retry() },
            empty = {
                EmptyState(
                    title = stringResource(copy.emptyTitle),
                    body = stringResource(copy.emptyBody),
                    icon = copy.icon,
                    modifier = Modifier.fillMaxSize().padding(24.dp)
                )
            }
        )
    }
}

/** Opens the viewer over the collection's loaded items (a snapshot; paging continues in the grid). */
internal fun openFromSnapshot(sessions: ViewerSessions, cells: MediaCells, id: String, position: Int, navigation: CollectionsNavigation) {
    val assets = (0 until cells.count).mapNotNull { (cells.peek(it) as? dev.apex.feature.photos.GridCell.Media)?.asset }
    assets.firstOrNull { it.id == id }?.let(sessions::open)
    navigation.openViewer(id, position, sessions.register(ViewerSource.Snapshot(assets)))
}
