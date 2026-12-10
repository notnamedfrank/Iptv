package com.notnamedfrank.iptv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.notnamedfrank.iptv.CAT_ALL
import com.notnamedfrank.iptv.CAT_FAV
import com.notnamedfrank.iptv.MainViewModel
import com.notnamedfrank.iptv.data.Channel
import com.notnamedfrank.iptv.data.Programme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuideScreen(vm: MainViewModel, listState: LazyListState) {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(20_000)
            value = System.currentTimeMillis()
        }
    }
    val time = rememberTimeFormatter()
    val scope = rememberCoroutineScope()
    var searching by remember { mutableStateOf(vm.search.isNotEmpty()) }
    var showCategories by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf<Channel?>(null) }
    val list = vm.visibleChannels

    fun toTop() = scope.launch { listState.scrollToItem(0) }

    BackHandler(enabled = searching) {
        searching = false
        vm.search = ""
        toTop()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        val focus = remember { FocusRequester() }
                        LaunchedEffect(Unit) { focus.requestFocus() }
                        TextField(
                            value = vm.search,
                            onValueChange = { vm.search = it; toTop() },
                            placeholder = { Text("Search channels") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                            ),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        )
                    } else {
                        Row(
                            Modifier.clip(RoundedCornerShape(8.dp)).clickable { showCategories = true }.padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(vm.categoryTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose category")
                        }
                    }
                },
                actions = {
                    if (searching) {
                        IconButton(onClick = { searching = false; vm.search = ""; toTop() }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close search")
                        }
                    } else {
                        IconButton(onClick = { searching = true }) {
                            Icon(Icons.Filled.Search, contentDescription = "Search")
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Refresh channels & guide") },
                                onClick = { menuOpen = false; vm.refresh() },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text((if (vm.streamFormat == "ts") "✓ " else "    ") + "Stream: MPEG-TS (recommended)") },
                                onClick = { menuOpen = false; vm.setFormat("ts") },
                            )
                            DropdownMenuItem(
                                text = { Text((if (vm.streamFormat == "m3u8") "✓ " else "    ") + "Stream: HLS") },
                                onClick = { menuOpen = false; vm.setFormat("m3u8") },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Sign out") },
                                onClick = { menuOpen = false; confirmLogout = true },
                            )
                        }
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            vm.status?.let {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            vm.error?.let {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.refresh() }) { Text("Retry") }
                }
            }
            if (list.isEmpty() && vm.status == null) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        when {
                            vm.search.isNotBlank() -> "No channels match “${vm.search}”."
                            vm.selectedCategory == CAT_FAV -> "No favourites yet.\n\nTap ⓘ on any channel, then “Add to favourites”."
                            else -> "No channels here."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    items(list) { ch ->
                        val (cur, next) = vm.nowNext(ch, now)
                        ChannelRow(
                            ch = ch,
                            current = cur,
                            next = next,
                            now = now,
                            time = time,
                            favorite = ch.streamId in vm.favorites,
                            playing = ch.streamId == vm.nowPlaying?.streamId,
                            onPlay = { vm.play(ch, list) },
                            onDetails = { details = ch },
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    item { Spacer(Modifier.navigationBarsPadding()) }
                }
            }
        }
    }

    if (showCategories) {
        ModalBottomSheet(
            onDismissRequest = { showCategories = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            LazyColumn(Modifier.fillMaxWidth()) {
                val all = listOf(CAT_FAV to "★  Favourites", CAT_ALL to "All channels") +
                    vm.categories.map { it.id to it.name }
                items(all) { (id, name) ->
                    val selected = id == vm.selectedCategory
                    Text(
                        name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                vm.selectCategory(id)
                                searching = false
                                showCategories = false
                                toTop()
                            }
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                    )
                }
                item { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }

    details?.let { ch ->
        ChannelDetailsSheet(
            vm = vm,
            ch = ch,
            now = now,
            time = time,
            onDismiss = { details = null },
            onPlay = { details = null; vm.play(ch, list) },
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Sign out?") },
            text = { Text("You'll need to enter your server, username and password again.") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; vm.logout() }) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRow(
    ch: Channel,
    current: Programme?,
    next: Programme?,
    now: Long,
    time: (Long) -> String,
    favorite: Boolean,
    playing: Boolean,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (playing) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .combinedClickable(onClick = onPlay, onLongClick = onDetails)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelLogo(ch, 56)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${ch.num}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    ch.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (favorite) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Filled.Favorite, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (current != null) {
                Text(current.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { progressOf(current, now) },
                        modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        minutesLeft(current, now),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text("No guide information", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (next != null) {
                Text(
                    "${time(next.start)}  ${next.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onDetails) {
            Icon(Icons.Filled.Info, contentDescription = "Schedule for ${ch.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ChannelLogo(ch: Channel, sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            ch.name.filter { it.isLetterOrDigit() }.take(3).uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (ch.logo != null) {
            AsyncImage(
                model = ch.logo,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChannelDetailsSheet(
    vm: MainViewModel,
    ch: Channel,
    now: Long,
    time: (Long) -> String,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
) {
    val upcoming = remember(ch, now, vm.epg) { vm.schedule(ch).filter { it.end > now } }
    val fav = ch.streamId in vm.favorites
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelLogo(ch, 64)
                Spacer(Modifier.width(14.dp))
                Text(
                    "${ch.num}  ${ch.name}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onPlay) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Watch")
                }
                OutlinedButton(onClick = { vm.toggleFavorite(ch) }) {
                    Icon(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (fav) "Remove favourite" else "Add to favourites")
                }
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            if (upcoming.isEmpty()) {
                item {
                    Text(
                        "No guide information for this channel.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
            items(upcoming) { p ->
                val onNow = p.start <= now
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(if (onNow) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Text(
                        (if (onNow) "ON NOW  ·  " else "") + "${time(p.start)} – ${time(p.end)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(p.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (p.desc.isNotBlank()) {
                        Text(
                            p.desc,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (onNow) 4 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            item { Spacer(Modifier.navigationBarsPadding().height(16.dp)) }
        }
    }
}

fun progressOf(p: Programme, now: Long): Float =
    ((now - p.start).toFloat() / (p.end - p.start).coerceAtLeast(1)).coerceIn(0f, 1f)

fun minutesLeft(p: Programme, now: Long): String {
    val m = ((p.end - now) / 60_000).coerceAtLeast(0)
    return if (m >= 60) "${m / 60}h ${m % 60}m left" else "${m}m left"
}
