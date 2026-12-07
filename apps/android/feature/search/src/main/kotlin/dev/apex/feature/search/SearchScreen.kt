package dev.apex.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.rememberAsyncImagePainter
import dev.apex.api.ApexImage
import dev.apex.api.generated.SearchItemResponse
import dev.apex.designsystem.component.ApexButton
import dev.apex.designsystem.component.ApexButtonVariant
import dev.apex.designsystem.component.ApexChip
import dev.apex.designsystem.component.ApexFilterChip
import dev.apex.designsystem.component.ApexIcon
import dev.apex.designsystem.component.ApexIconButton
import dev.apex.designsystem.component.ApexIconSize
import dev.apex.designsystem.component.ApexSheet
import dev.apex.designsystem.component.ApexTextField
import dev.apex.designsystem.component.Callout
import dev.apex.designsystem.component.CalloutTone
import dev.apex.designsystem.component.EmptyState
import dev.apex.designsystem.component.ErrorState
import dev.apex.designsystem.component.FileKind
import dev.apex.designsystem.component.KindIcon
import dev.apex.designsystem.component.ListRow
import dev.apex.designsystem.component.LoadingState
import dev.apex.designsystem.component.SectionHeader
import dev.apex.designsystem.component.Thumbnail
import dev.apex.designsystem.generated.ApexIcons
import dev.apex.designsystem.theme.ApexShapes
import dev.apex.designsystem.theme.ApexTheme
import dev.apex.designsystem.trace.InteractionTrace
import dev.apex.feature.files.Destination
import dev.apex.feature.files.FileKinds
import dev.apex.feature.files.FolderPickerBody
import dev.apex.feature.files.LocalApexImageLoader
import dev.apex.feature.files.di.FilesEntryPoint
import dev.apex.strings.R as StringsR
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

data class SearchActions(
    val onBack: () -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onSubmit: () -> Unit = {},
    val onRecent: (String) -> Unit = {},
    val onRemoveRecent: (String) -> Unit = {},
    val onClearRecents: () -> Unit = {},
    val onKind: (SearchKind?) -> Unit = {},
    val onThisMonth: () -> Unit = {},
    val onLastYear: () -> Unit = {},
    val onYear: (Int) -> Unit = {},
    val onDate: (DateFilter?) -> Unit = {},
    val onFolder: (Destination?) -> Unit = {},
    val onOrigin: (OriginFilter?) -> Unit = {},
    val onDevice: (SearchDevice?) -> Unit = {},
    val onSheet: (FilterSheet?) -> Unit = {},
    val onOpen: (SearchItemResponse) -> Unit = {},
    val onOpenAlbum: (String) -> Unit = {},
    val onClearFilters: () -> Unit = {},
    val onEverywhere: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onLoadMore: () -> Unit = {}
)

/**
 * Buscar (product/android.md §4.7): full screen, field focused and keyboard open; recents and suggestions before
 * typing; grouped results with match reasons and highlights; filter chips with sheets (side pane at ≥ 840 dp);
 * scoped search and calm no-results states.
 */
@Composable
fun SearchScreen(
    query: String,
    scopeFolderId: String?,
    scopeFolderName: String?,
    onBack: () -> Unit,
    onOpenViewer: (String) -> Unit,
    onOpenDocument: (String) -> Unit,
    onOpenFolder: (String?) -> Unit,
    onOpenAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val root = stringResource(StringsR.string.files_title)
    LaunchedEffect(Unit) {
        val scope = if (scopeFolderId != null) Destination(scopeFolderId, scopeFolderName ?: root) else null
        viewModel.start(query, scope)
    }
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is SearchEffect.OpenViewer -> onOpenViewer(effect.assetId)
                is SearchEffect.OpenDocument -> onOpenDocument(effect.assetId)
                is SearchEffect.OpenFolder -> onOpenFolder(effect.folderId)
                is SearchEffect.OpenAlbum -> onOpenAlbum(effect.albumId)
            }
        }
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.results.isNotEmpty()) SideEffect { InteractionTrace.end(InteractionTrace.SEARCH_RESULTS) }
    val loader = remember(context) { runCatching { FilesEntryPoint.get(context).imageLoader() }.getOrNull() }
    val actions = SearchActions(
        onBack = onBack,
        onQuery = viewModel::setQuery,
        onSubmit = viewModel::submit,
        onRecent = viewModel::pickRecent,
        onRemoveRecent = viewModel::removeRecent,
        onClearRecents = viewModel::clearRecents,
        onKind = viewModel::setKind,
        onThisMonth = viewModel::thisMonth,
        onLastYear = viewModel::lastYear,
        onYear = viewModel::year,
        onDate = viewModel::setDate,
        onFolder = viewModel::setFolder,
        onOrigin = viewModel::setOrigin,
        onDevice = viewModel::setDevice,
        onSheet = viewModel::showSheet,
        onOpen = viewModel::open,
        onOpenAlbum = onOpenAlbum,
        onClearFilters = viewModel::clearFilters,
        onEverywhere = viewModel::searchEverywhere,
        onRetry = viewModel::retry,
        onLoadMore = viewModel::loadMore
    )
    CompositionLocalProvider(LocalApexImageLoader provides loader) {
        SearchContent(state, actions, modifier)
        state.sheet?.let { sheet ->
            ApexSheet(onDismissRequest = { viewModel.showSheet(null) }) {
                when (sheet) {
                    FilterSheet.Kind -> KindSheetBody(state.filters.kind, viewModel::setKind)

                    FilterSheet.Date -> DateSheetBody(state, actions)

                    FilterSheet.Origin -> OriginSheetBody(state.filters.origin, viewModel::setOrigin)

                    FilterSheet.Device -> DeviceSheetBody(state.devices, state.filters.device, viewModel::setDevice)

                    FilterSheet.Folder -> {
                        val browser by viewModel.folderBrowser.state.collectAsStateWithLifecycle()
                        FolderPickerBody(
                            title = stringResource(StringsR.string.search_filter_folder),
                            confirmLabel = stringResource(StringsR.string.search_folder_pick),
                            state = browser,
                            onOpen = viewModel.folderBrowser::open,
                            onUp = viewModel.folderBrowser::up,
                            onSearch = viewModel.folderBrowser::search,
                            onCreate = viewModel.folderBrowser::create,
                            onConfirm = { viewModel.setFolder(it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchContent(state: SearchState, actions: SearchActions, modifier: Modifier = Modifier, autoFocus: Boolean = true) {
    BoxWithConstraints(modifier.fillMaxSize().background(ApexTheme.colors.tray)) {
        val expanded = maxWidth >= 840.dp
        Column(Modifier.fillMaxSize()) {
            SearchField(state, actions, autoFocus)
            if (!expanded) FilterRow(state, actions)
            Row(Modifier.fillMaxSize()) {
                if (expanded) FilterPane(state, actions, Modifier.width(300.dp).fillMaxHeight())
                Box(Modifier.weight(1f).fillMaxHeight()) { SearchBody(state, actions) }
            }
        }
    }
}

@Composable
private fun SearchField(state: SearchState, actions: SearchActions, autoFocus: Boolean) {
    val field = rememberTextFieldState(state.query)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) runCatching { focus.requestFocus() } }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(actions.onQuery) }
    LaunchedEffect(state.query) { if (field.text.toString() != state.query) field.setTextAndPlaceCursorAtEnd(state.query) }
    val label =
        state.scope?.let { stringResource(StringsR.string.search_field_scoped, it.name) } ?: stringResource(StringsR.string.search_field)
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ApexIconButton(ApexIcons.ArrowLeft, stringResource(StringsR.string.common_action_back), actions.onBack)
        ApexTextField(
            field,
            label,
            Modifier.weight(1f).focusRequester(focus),
            hideLabel = true,
            placeholder = label,
            leadingIcon = ApexIcons.Search,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { actions.onSubmit() },
            trailing = if (state.query.isNotEmpty()) {
                {
                    ApexIconButton(ApexIcons.X, stringResource(StringsR.string.search_clear), {
                        field.setTextAndPlaceCursorAtEnd("")
                    }, dense = true)
                }
            } else {
                null
            }
        )
    }
}

@Composable
private fun kindLabel(kind: SearchKind): String = stringResource(
    when (kind) {
        SearchKind.Photos -> StringsR.string.search_kind_photos
        SearchKind.Videos -> StringsR.string.search_kind_videos
        SearchKind.Pdf -> StringsR.string.search_kind_pdf
        SearchKind.Documents -> StringsR.string.search_kind_documents
        SearchKind.Sheets -> StringsR.string.search_kind_sheets
        SearchKind.Folders -> StringsR.string.search_kind_folders
        SearchKind.Albums -> StringsR.string.search_kind_albums
    }
)

@Composable
internal fun originLabel(origin: OriginFilter): String = stringResource(
    when (origin) {
        OriginFilter.ThisPhone -> StringsR.string.search_origin_this_phone
        OriginFilter.OtherDevices -> StringsR.string.search_origin_other_devices
        OriginFilter.Telegram -> StringsR.string.search_origin_telegram
    }
)

private fun originIcon(origin: OriginFilter) = when (origin) {
    OriginFilter.ThisPhone -> ApexIcons.Smartphone
    OriginFilter.OtherDevices -> ApexIcons.Laptop
    OriginFilter.Telegram -> ApexIcons.Send
}

@Composable
private fun dateLabel(date: DateFilter): String = when (date) {
    is DateFilter.ThisMonth -> stringResource(StringsR.string.search_date_this_month)

    is DateFilter.LastYear -> stringResource(StringsR.string.search_date_last_year)

    is DateFilter.Year -> date.year.toString()

    is DateFilter.Range -> {
        val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        stringResource(StringsR.string.search_date_range, date.from.format(format), date.to.format(format))
    }
}

/**
 * Filter chips (Tipo, Fecha, Carpeta, Origen, Dispositivo), each opening its sheet (a dropdown for TalkBack); active ones show their value
 * and read "Tipo: Fotos", with a custom action to remove just that filter.
 */
@Composable
private fun FilterRow(state: SearchState, actions: SearchActions) {
    val filters = state.filters
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SearchFilterChip(
            name = stringResource(StringsR.string.search_filter_kind),
            value = filters.kind?.let { kindLabel(it) },
            icon = ApexIcons.SlidersHorizontal,
            onOpen = { actions.onSheet(FilterSheet.Kind) },
            onRemove = { actions.onKind(null) }
        )
        SearchFilterChip(
            name = stringResource(StringsR.string.search_filter_date),
            value = filters.date?.let { dateLabel(it) },
            icon = ApexIcons.Calendar,
            onOpen = { actions.onSheet(FilterSheet.Date) },
            onRemove = { actions.onDate(null) }
        )
        SearchFilterChip(
            name = stringResource(StringsR.string.search_filter_folder),
            value = filters.folder?.let { stringResource(StringsR.string.search_filter_folder_value, it.name) },
            icon = ApexIcons.FolderClosed,
            onOpen = { actions.onSheet(FilterSheet.Folder) },
            onRemove = { actions.onFolder(null) }
        )
        SearchFilterChip(
            name = stringResource(StringsR.string.search_filter_origin),
            value = filters.origin?.let { originLabel(it) },
            icon = ApexIcons.MonitorSmartphone,
            onOpen = { actions.onSheet(FilterSheet.Origin) },
            onRemove = { actions.onOrigin(null) }
        )
        SearchFilterChip(
            name = stringResource(StringsR.string.search_filter_device),
            value = filters.device?.let { deviceLabel(it) },
            icon = ApexIcons.Smartphone,
            onOpen = { actions.onSheet(FilterSheet.Device) },
            onRemove = { actions.onDevice(null) }
        )
        if (filters.active) {
            ApexChip(stringResource(StringsR.string.search_empty_remove_filters), actions.onClearFilters, trailingIcon = ApexIcons.X)
        }
    }
}

@Composable
private fun SearchFilterChip(name: String, value: String?, icon: ImageVector, onOpen: () -> Unit, onRemove: () -> Unit) {
    val description = value?.let { stringResource(StringsR.string.common_label_value, name, it) } ?: name
    val removeLabel = value?.let { stringResource(StringsR.string.search_filter_remove, name) }
    ApexChip(
        label = value ?: name,
        onClick = onOpen,
        leadingIcon = icon,
        selected = value != null,
        role = Role.DropdownList,
        modifier = Modifier.semantics {
            contentDescription = description
            if (removeLabel != null) customActions = listOf(CustomAccessibilityAction(removeLabel) { onRemove().let { true } })
        }
    )
}

/** ≥ 840 dp: filters as a side pane. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterPane(state: SearchState, actions: SearchActions, modifier: Modifier) {
    val filters = state.filters
    LazyColumn(modifier.background(ApexTheme.colors.surface), contentPadding = PaddingValues(16.dp)) {
        item { SectionHeader(stringResource(StringsR.string.search_filters_title)) }
        item { SectionHeader(stringResource(StringsR.string.search_filter_kind)) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchKind.entries.forEach { kind ->
                    ApexFilterChip(kindLabel(kind), selected = filters.kind == kind, onSelectedChange = {
                        actions.onKind(if (it) kind else null)
                    })
                }
            }
        }
        item { SectionHeader(stringResource(StringsR.string.search_filter_date)) }
        item { DateChips(state, actions) }
        item { SectionHeader(stringResource(StringsR.string.search_filter_folder)) }
        item {
            ApexFilterChip(
                filters.folder?.let { stringResource(StringsR.string.search_filter_folder_value, it.name) }
                    ?: stringResource(StringsR.string.search_filter_any),
                selected = filters.folder != null,
                onSelectedChange = { actions.onSheet(FilterSheet.Folder) },
                leadingIcon = ApexIcons.FolderClosed
            )
        }
        item { SectionHeader(stringResource(StringsR.string.search_filter_origin)) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OriginFilter.entries.forEach { origin ->
                    ApexFilterChip(originLabel(origin), selected = filters.origin == origin, onSelectedChange = {
                        actions.onOrigin(if (it) origin else null)
                    })
                }
            }
        }
        item { SectionHeader(stringResource(StringsR.string.search_filter_device)) }
        item {
            ApexFilterChip(
                filters.device?.let { deviceLabel(it) } ?: stringResource(StringsR.string.search_filter_any),
                selected = filters.device != null,
                onSelectedChange = { actions.onSheet(FilterSheet.Device) },
                leadingIcon = ApexIcons.Smartphone
            )
        }
        if (filters.active) {
            item {
                ApexButton(
                    stringResource(StringsR.string.search_empty_remove_filters),
                    actions.onClearFilters,
                    Modifier.padding(top = 16.dp),
                    variant = ApexButtonVariant.Ghost
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DateChips(state: SearchState, actions: SearchActions) {
    val date = state.filters.date
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ApexFilterChip(stringResource(StringsR.string.search_date_this_month), date is DateFilter.ThisMonth, {
            if (it) actions.onThisMonth() else actions.onDate(null)
        })
        ApexFilterChip(stringResource(StringsR.string.search_date_last_year), date is DateFilter.LastYear, {
            if (it) actions.onLastYear() else actions.onDate(null)
        })
        state.suggestions.years.forEach { year ->
            ApexFilterChip(year.toString(), (date as? DateFilter.Year)?.year == year, {
                if (it) actions.onYear(year) else actions.onDate(null)
            })
        }
    }
}

@Composable
private fun SearchBody(state: SearchState, actions: SearchActions) {
    when {
        state.idle -> IdleBody(state, actions)

        state.loading && state.results.isEmpty() -> LoadingState(
            Modifier.fillMaxSize(),
            label = stringResource(StringsR.string.search_searching)
        )

        state.failed -> ErrorState(stringResource(StringsR.string.search_failed), Modifier.padding(16.dp), onRetry = actions.onRetry)

        state.noResults -> NoResults(state, actions)

        else -> Results(state, actions)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdleBody(state: SearchState, actions: SearchActions) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (state.recents.isNotEmpty()) {
            item {
                SectionHeader(
                    stringResource(StringsR.string.search_recent),
                    actionLabel = stringResource(StringsR.string.search_recent_clear),
                    onAction = actions.onClearRecents
                )
            }
            items(state.recents, key = { "recent:$it" }) { recent -> RecentRow(recent, actions) }
            item {
                Text(
                    stringResource(StringsR.string.search_recent_local),
                    color = ApexTheme.colors.inkSubtle,
                    style = ApexTheme.typography.metadata,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }
        item { SectionHeader(stringResource(StringsR.string.search_suggest_types)) }
        item {
            FlowRow(
                Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(SearchKind.Photos, SearchKind.Videos, SearchKind.Pdf, SearchKind.Documents, SearchKind.Sheets).forEach { kind ->
                    ApexChip(kindLabel(kind), { actions.onKind(kind) }, leadingIcon = kindIcon(kind))
                }
            }
        }
        item { SectionHeader(stringResource(StringsR.string.search_suggest_time)) }
        item { Box(Modifier.padding(horizontal = 16.dp)) { DateChips(state, actions) } }
        if (state.suggestions.folders.isNotEmpty()) {
            item { SectionHeader(stringResource(StringsR.string.search_suggest_folders)) }
            item {
                FlowRow(
                    Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.suggestions.folders.forEach { folder ->
                        ApexChip(folder.name, { actions.onFolder(folder) }, leadingIcon = ApexIcons.FolderClosed)
                    }
                }
            }
        }
        if (state.suggestions.albums.isNotEmpty()) {
            item { SectionHeader(stringResource(StringsR.string.search_suggest_albums)) }
            item {
                FlowRow(
                    Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.suggestions.albums.forEach { album ->
                        ApexChip(album.title, { actions.onOpenAlbum(album.id) }, leadingIcon = ApexIcons.SquareLibrary)
                    }
                }
            }
        }
    }
}

private fun kindIcon(kind: SearchKind) = when (kind) {
    SearchKind.Photos -> ApexIcons.Images
    SearchKind.Videos -> ApexIcons.Play
    SearchKind.Pdf, SearchKind.Documents -> ApexIcons.FileText
    SearchKind.Sheets -> ApexIcons.FileSpreadsheet
    SearchKind.Folders -> ApexIcons.FolderClosed
    SearchKind.Albums -> ApexIcons.SquareLibrary
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecentRow(recent: String, actions: SearchActions) {
    val dismiss = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismiss.currentValue) {
        if (dismiss.currentValue != androidx.compose.material3.SwipeToDismissBoxValue.Settled) actions.onRemoveRecent(recent)
    }
    val removeLabel = stringResource(StringsR.string.search_recent_remove, recent)
    SwipeToDismissBox(dismiss, backgroundContent = { Box(Modifier.fillMaxSize().background(ApexTheme.colors.dangerSoft)) }) {
        ListRow(
            headline = recent,
            modifier = Modifier.background(ApexTheme.colors.tray).semantics {
                customActions = listOf(CustomAccessibilityAction(removeLabel) { actions.onRemoveRecent(recent).let { true } })
            },
            leading = { ApexIcon(ApexIcons.History, null, tint = ApexTheme.colors.inkSubtle) },
            trailing = { ApexIconButton(ApexIcons.X, removeLabel, { actions.onRemoveRecent(recent) }, dense = true) },
            onClick = { actions.onRecent(recent) }
        )
    }
}

@Composable
private fun NoResults(state: SearchState, actions: SearchActions) {
    val withFilters = state.filters.active
    EmptyState(
        title = if (state.query.isNotBlank()) {
            stringResource(StringsR.string.search_empty_title, state.query.trim())
        } else {
            stringResource(StringsR.string.search_empty_title_filters)
        },
        body = stringResource(if (withFilters) StringsR.string.search_empty_body_filters else StringsR.string.search_empty_body),
        icon = ApexIcons.Search,
        modifier = Modifier.fillMaxSize().padding(24.dp),
        action = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.scope != null && state.filters.folder != null) {
                    ApexButton(
                        stringResource(StringsR.string.search_empty_everywhere),
                        actions.onEverywhere,
                        variant = ApexButtonVariant.Primary
                    )
                }
                if (withFilters) ApexButton(stringResource(StringsR.string.search_empty_remove_filters), actions.onClearFilters)
            }
        }
    )
}

@Composable
private fun Results(state: SearchState, actions: SearchActions) {
    val groups = state.grouped
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (state.indexing) {
            item {
                Callout(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    tone = CalloutTone.Info,
                    body = stringResource(StringsR.string.search_indexing),
                    icon = ApexIcons.Sparkles
                )
            }
        }
        groups.forEach { (group, items) -> group(group, items, state.query, actions) }
        if (state.nextCursor != null) {
            item {
                ApexButton(
                    stringResource(StringsR.string.search_load_more),
                    actions.onLoadMore,
                    Modifier.fillMaxWidth().padding(16.dp),
                    variant = ApexButtonVariant.Ghost,
                    loading = state.loadingMore
                )
            }
        }
    }
}

private fun LazyListScope.group(group: ResultGroup, items: List<SearchItemResponse>, query: String, actions: SearchActions) {
    val title = when (group) {
        ResultGroup.Photos -> StringsR.string.search_group_photos
        ResultGroup.Folders -> StringsR.string.search_group_folders
        ResultGroup.Files -> StringsR.string.search_group_files
        ResultGroup.Documents -> StringsR.string.search_group_documents
    }
    item(key = "header:$group") { SectionHeader(stringResource(title)) }
    if (group == ResultGroup.Photos) {
        item(key = "strip") {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items(items, key = { "${it.type}:${it.id}" }) { item -> PhotoHit(item, actions) }
            }
        }
    } else {
        items(items, key = { "${it.type}:${it.id}" }) { item -> ResultRow(item, query, actions) }
    }
}

@Composable
private fun PhotoHit(item: SearchItemResponse, actions: SearchActions) {
    val loader = LocalApexImageLoader.current
    val label = stringResource(
        if (item.type ==
            "video"
        ) {
            StringsR.string.search_result_video
        } else {
            StringsR.string.search_result_photo
        },
        item.title
    )
    val painter = if (loader != null &&
        item.assetId != null
    ) {
        rememberAsyncImagePainter(ApexImage.thumbnail(item.assetId!!), loader)
    } else {
        null
    }
    Box(
        Modifier.size(112.dp).padding(2.dp).semantics(mergeDescendants = true) {}
    ) {
        Thumbnail(
            painter = painter,
            contentDescription = label,
            modifier = Modifier.fillMaxSize().clickableHit { actions.onOpen(item) },
            placeholder = {
                Box(Modifier.fillMaxSize().background(ApexTheme.colors.subtle)) {
                    KindIcon(FileKind.Image, Modifier.align(Alignment.Center))
                }
            }
        )
    }
}

private fun Modifier.clickableHit(onClick: () -> Unit): Modifier = clip(ApexShapes.xs).clickable(onClick = onClick)

@Composable
private fun ResultRow(item: SearchItemResponse, query: String, actions: SearchActions) {
    val c = ApexTheme.colors
    val kind = when (item.type) {
        "folder" -> FileKind.Folder
        "album" -> FileKind.Image
        else -> FileKinds.fileKind(null, item.title)
    }
    val reasons = MatchReasons.of(item)
    val reasonText = reasons.map { reasonLabel(it, item, query) }.distinct().joinToString(" · ")
    val snippet = snippetOf(item)
    val supporting = listOfNotNull(
        when (item.type) {
            "folder" -> stringResource(StringsR.string.search_result_folder)
            "album" -> stringResource(StringsR.string.search_result_album)
            else -> item.subtitle?.takeUnless { isPage(item) || it == "OCR" }
        }
    ).joinToString()
    Column(
        Modifier.fillMaxWidth()
    ) {
        ListRow(
            headline = item.title,
            supporting = supporting.ifEmpty { null },
            leading = { KindIcon(kind) },
            onClick = { actions.onOpen(item) },
            modifier = Modifier.semantics(mergeDescendants = true) {}
        )
        Row(
            Modifier.fillMaxWidth().padding(start = 70.dp, end = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ApexIcon(ApexIcons.Sparkles, null, tint = c.accent, size = ApexIconSize.Dense)
            Text(
                highlighted(reasonText, query, c.accentInk),
                color = c.inkMuted,
                style = ApexTheme.typography.metadata,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (snippet != null) {
            Text(
                snippetText(snippet, c.ink),
                color = c.inkMuted,
                style = ApexTheme.typography.metadata,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(start = 70.dp, end = 16.dp, bottom = 8.dp).testTag(SNIPPET_TAG)
            )
        }
    }
}

/** Test tag of a result's snippet line. */
const val SNIPPET_TAG = "search-snippet"

/** The backend's excerpt with its matched ranges in bold ink (the ranges come from the server, not the query). */
fun snippetText(snippet: Snippet, color: androidx.compose.ui.graphics.Color): AnnotatedString = buildAnnotatedString {
    append(snippet.text)
    snippet.ranges.forEach { range -> addStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = color), range.first, range.last + 1) }
}

// Exhaustive reason → copy table.
@Suppress("CyclomaticComplexMethod")
@Composable
private fun reasonLabel(reason: MatchReason, item: SearchItemResponse, query: String): String {
    val fragment = query.trim()
    return when (reason) {
        MatchReason.ImageText -> {
            val page = pageOf(item)
            when {
                page != null -> stringResource(StringsR.string.search_reason_page_text, page, fragment)

                FileKinds.openKind(null, item.title) == dev.apex.feature.files.OpenKind.Image || item.type == "ocr_block" ->
                    stringResource(StringsR.string.search_reason_image_text, fragment)

                else -> stringResource(StringsR.string.search_reason_document_text, fragment)
            }
        }

        MatchReason.DocumentText -> pageOf(item)?.let { stringResource(StringsR.string.search_reason_page_text, it, fragment) }
            ?: stringResource(StringsR.string.search_reason_document_text, fragment)

        MatchReason.Name -> stringResource(StringsR.string.search_reason_name)

        MatchReason.Folder -> stringResource(StringsR.string.search_reason_folder_plain)

        MatchReason.DocumentType -> stringResource(StringsR.string.search_reason_document_type)

        MatchReason.Date -> stringResource(StringsR.string.search_reason_date)

        MatchReason.CaptureDate -> stringResource(StringsR.string.search_reason_capture_date)

        MatchReason.Album -> stringResource(StringsR.string.search_reason_album)

        MatchReason.Details -> stringResource(StringsR.string.search_reason_details)

        MatchReason.Recent -> stringResource(StringsR.string.search_reason_recent)

        MatchReason.Meaning, MatchReason.Generic -> stringResource(StringsR.string.search_reason_generic)
    }
}

/** Bold + accent ink on every fragment of [text] that matches the query (accent-insensitive). */
fun highlighted(text: String, query: String, color: androidx.compose.ui.graphics.Color): AnnotatedString {
    val ranges = highlights(text, query)
    if (ranges.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        ranges.forEach { range -> addStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = color), range.first, range.last + 1) }
    }
}

@Composable
fun OriginSheetBody(selected: OriginFilter?, onPick: (OriginFilter?) -> Unit) {
    dev.apex.feature.files.SheetBody(stringResource(StringsR.string.search_filter_origin_title)) {
        ListRow(
            headline = stringResource(StringsR.string.search_filter_any),
            leading = { ApexIcon(if (selected == null) ApexIcons.Check else ApexIcons.MonitorSmartphone, null) },
            onClick = { onPick(null) },
            selected = selected == null
        )
        OriginFilter.entries.forEach { origin ->
            ListRow(
                headline = originLabel(origin),
                leading = { ApexIcon(if (selected == origin) ApexIcons.Check else originIcon(origin), null) },
                onClick = { onPick(origin) },
                selected = selected == origin
            )
        }
    }
}

@Composable
internal fun deviceLabel(device: SearchDevice): String = device.name ?: stringResource(StringsR.string.search_device_unnamed)

/** Dispositivo: which device added it (`device_id`); the list comes from the search facet or the vault's devices. */
@Composable
fun DeviceSheetBody(devices: List<SearchDevice>, selected: SearchDevice?, onPick: (SearchDevice?) -> Unit) {
    dev.apex.feature.files.SheetBody(stringResource(StringsR.string.search_filter_device_title)) {
        ListRow(
            headline = stringResource(StringsR.string.search_filter_any),
            leading = { ApexIcon(if (selected == null) ApexIcons.Check else ApexIcons.MonitorSmartphone, null) },
            onClick = { onPick(null) },
            selected = selected == null
        )
        // The active filter stays pickable even when the latest facet no longer lists it.
        val rows = if (selected != null && devices.none { it.id == selected.id }) listOf(selected) + devices else devices
        rows.forEach { device ->
            val chosen = selected?.id == device.id
            ListRow(
                headline = deviceLabel(device),
                leading = { ApexIcon(if (chosen) ApexIcons.Check else ApexIcons.Smartphone, null) },
                onClick = { onPick(device) },
                selected = chosen
            )
        }
        if (rows.isEmpty()) {
            Text(
                stringResource(StringsR.string.search_device_none),
                color = ApexTheme.colors.inkMuted,
                style = ApexTheme.typography.metadata,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
fun KindSheetBody(selected: SearchKind?, onPick: (SearchKind?) -> Unit) {
    dev.apex.feature.files.SheetBody(stringResource(StringsR.string.search_filter_kind_title)) {
        ListRow(
            headline = stringResource(StringsR.string.search_filter_any),
            leading = { ApexIcon(if (selected == null) ApexIcons.Check else ApexIcons.Search, null) },
            onClick = { onPick(null) },
            selected = selected == null
        )
        SearchKind.entries.forEach { kind ->
            ListRow(
                headline = kindLabel(kind),
                leading = { ApexIcon(if (selected == kind) ApexIcons.Check else kindIcon(kind), null) },
                onClick = { onPick(kind) },
                selected = selected == kind
            )
        }
    }
}
