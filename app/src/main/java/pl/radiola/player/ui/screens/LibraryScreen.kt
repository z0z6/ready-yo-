package pl.radiola.player.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import pl.radiola.player.library.MediaLibrary
import pl.radiola.player.player.PlayerEngine
import pl.radiola.player.player.Track
import pl.radiola.player.ui.skins.LocalSkin
import pl.radiola.player.ui.skins.SkinButton
import pl.radiola.player.ui.skins.SkinPanel
import pl.radiola.player.ui.skins.SkinText
import pl.radiola.player.ui.skins.formatTime
import pl.radiola.player.ui.skins.skinButtonContent

@Composable
fun LibraryScreen(onPlayed: () -> Unit) {
    val ctx = LocalContext.current
    val skin = LocalSkin.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var audio by remember { mutableStateOf<List<Track>>(emptyList()) }
    var video by remember { mutableStateOf<List<Track>>(emptyList()) }
    var filter by rememberSaveable { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    var showUrl by remember { mutableStateOf(false) }

    val perms = if (Build.VERSION.SDK_INT >= 33)
        arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    fun granted() = perms.any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
    var hasPerm by remember { mutableStateOf(granted()) }

    fun reload() {
        scope.launch {
            audio = MediaLibrary.loadAudio(ctx)
            video = MediaLibrary.loadVideo(ctx)
            loaded = true
        }
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasPerm = granted()
        if (hasPerm) reload()
    }
    val openDocs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val tracks = uris.map { u ->
                try { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Throwable) {}
                MediaLibrary.trackFromUri(ctx, u)
            }
            PlayerEngine.playQueue(tracks, 0)
            onPlayed()
        }
    }

    LaunchedEffect(hasPerm) { if (hasPerm && !loaded) reload() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        SkinText("Biblioteka", size = 22.sp, weight = FontWeight.Bold)
        SkinText("Audio i wideo: MP3, FLAC, ALAC, OGG, Opus, WMA, APE, WAV, MKV, AVI, MP4, WebM…", size = 11.sp, color = skin.textDim)
        Spacer(Modifier.height(10.dp))

        // pasek wyszukiwania
        Row(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(50))
                .background(skin.surface)
                .border(1.dp, skin.outline, RoundedCornerShape(50))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = skin.textDim, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (filter.isEmpty()) SkinText("Szukaj w bibliotece", size = 14.sp, color = skin.textDim)
                BasicTextField(
                    filter, { filter = it }, singleLine = true,
                    textStyle = TextStyle(color = skin.text, fontSize = 14.sp, fontFamily = skin.font),
                    cursorBrush = SolidColor(skin.accent), modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkinButton({ tab = 0 }, Modifier.weight(1f), active = tab == 0, height = 40.dp) {
                Icon(Icons.Rounded.MusicNote, null, tint = skinButtonContent(false, tab == 0), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                SkinText("Audio ${audio.size}", size = 13.sp, color = skinButtonContent(false, tab == 0))
            }
            SkinButton({ tab = 1 }, Modifier.weight(1f), active = tab == 1, height = 40.dp) {
                Icon(Icons.Rounded.Videocam, null, tint = skinButtonContent(false, tab == 1), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                SkinText("Wideo ${video.size}", size = 13.sp, color = skinButtonContent(false, tab == 1))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkinButton({ openDocs.launch(arrayOf("audio/*", "video/*", "application/ogg", "application/octet-stream")) }, Modifier.weight(1f), primary = true, height = 44.dp) {
                Icon(Icons.Rounded.FolderOpen, null, tint = skinButtonContent(true), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                SkinText("Otwórz pliki", size = 13.sp, weight = FontWeight.SemiBold, color = skinButtonContent(true))
            }
            SkinButton({ showUrl = true }, Modifier.weight(1f), height = 44.dp) {
                Icon(Icons.Rounded.Link, null, tint = skinButtonContent(false), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                SkinText("Adres URL", size = 13.sp, color = skinButtonContent(false))
            }
        }
        Spacer(Modifier.height(10.dp))

        if (!hasPerm) {
            SkinPanel(Modifier.fillMaxWidth()) {
                SkinText("Dostęp do multimediów", size = 15.sp, weight = FontWeight.SemiBold)
                SkinText("Zezwól na odczyt muzyki i filmów, aby zobaczyć bibliotekę. Pojedyncze pliki możesz też otworzyć przyciskiem powyżej.", size = 12.sp, color = skin.textDim, maxLines = 4)
                Spacer(Modifier.height(10.dp))
                SkinButton({ permLauncher.launch(perms) }, primary = false, active = true, height = 40.dp) {
                    SkinText("Zezwól", size = 13.sp, color = skinButtonContent(false, true))
                }
            }
        } else {
            val src = if (tab == 0) audio else video
            val list = if (filter.isBlank()) src else src.filter {
                it.title.contains(filter, true) || it.artist.contains(filter, true) || it.album.contains(filter, true)
            }
            if (loaded && list.isEmpty()) {
                SkinText(if (filter.isBlank()) "Nie znaleziono plików" else "Brak wyników", size = 13.sp, color = skin.textDim)
            }
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                itemsIndexed(list, key = { _, t -> t.uri }) { i, t ->
                    TrackRow(t) {
                        PlayerEngine.playQueue(list, i)
                        onPlayed()
                    }
                }
            }
        }
    }

    if (showUrl) {
        var url by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showUrl = false },
            title = { Text("Otwórz adres") },
            text = {
                Column {
                    Text("Strumień (Icecast/Shoutcast, HLS, RTSP…) lub plik w sieci.", fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(url, { url = it }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton({
                    showUrl = false
                    val u = Uri.parse(url.trim())
                    if (u.scheme != null) {
                        PlayerEngine.playTrack(MediaLibrary.trackFromUri(ctx, u))
                        onPlayed()
                    }
                }) { Text("Odtwórz") }
            },
            dismissButton = { TextButton({ showUrl = false }) { Text("Anuluj") } },
        )
    }
}

@Composable
private fun TrackRow(t: Track, onClick: () -> Unit) {
    val skin = LocalSkin.current
    val cur = PlayerEngine.state.value.current?.uri == t.uri
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(skin.corner.coerceAtMost(14.dp)))
            .background(if (cur) skin.accent.copy(alpha = 0.12f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(skin.corner.coerceAtMost(10.dp))).background(skin.surface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (t.isVideo) Icons.Rounded.Videocam else Icons.Rounded.MusicNote, null, tint = skin.textDim)
            if (t.artUri != null) AsyncImage(t.artUri, null, contentScale = ContentScale.Crop, modifier = Modifier.size(46.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            SkinText(t.title, size = 14.sp, weight = FontWeight.SemiBold, color = if (cur) skin.accent else skin.text)
            SkinText(listOf(t.artist, t.album).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { t.formatLabel }, size = 12.sp, color = skin.textDim)
        }
        SkinText(formatTime(t.durationMs), size = 12.sp, color = skin.textDim, mono = true)
    }
}
