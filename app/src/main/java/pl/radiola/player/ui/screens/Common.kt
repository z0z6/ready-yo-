package pl.radiola.player.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.SubcomposeAsyncImage
import org.videolan.libvlc.util.VLCVideoLayout
import pl.radiola.player.player.PlayerEngine
import pl.radiola.player.player.Track
import pl.radiola.player.ui.skins.BtnStyle
import pl.radiola.player.ui.skins.LocalSkin
import pl.radiola.player.ui.skins.MiniVisualizer
import pl.radiola.player.ui.skins.SkinText
import pl.radiola.player.ui.skins.formatTime

/** Powierzchnia wideo VLC. Na ekranie może być tylko jedna naraz. */
@Composable
fun VideoSurface(modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx -> VLCVideoLayout(ctx).also { PlayerEngine.attachVideo(it) } },
        modifier = modifier.background(Color.Black),
        onRelease = { PlayerEngine.detachVideo() },
    )
}

/** Okładka / wideo / duży wizualizer gdy brak okładki. */
@Composable
fun ArtOrVideo(
    s: PlayerEngine.State,
    modifier: Modifier,
    videoAllowed: Boolean,
    onFullscreen: () -> Unit,
    cornerRadius: Dp = 18.dp,
) {
    val skin = LocalSkin.current
    val t = s.current
    Box(
        modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(skin.surface),
        contentAlignment = Alignment.Center,
    ) {
        when {
            t != null && (t.isVideo || s.hasVideo) && videoAllowed -> {
                VideoSurface(Modifier.fillMaxSize())
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(36.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .clickable(onClick = onFullscreen),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Fullscreen, "Pełny ekran", tint = Color.White) }
            }
            t?.artUri != null && !t.isVideo -> {
                SubcomposeAsyncImage(
                    model = t.artUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { FallbackArt(t) },
                    error = { FallbackArt(t) },
                )
            }
            else -> FallbackArt(t)
        }
    }
}

@Composable
private fun FallbackArt(t: Track?) {
    val skin = LocalSkin.current
    Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
        MiniVisualizer(Modifier.fillMaxSize(), bars = 28)
        Icon(
            when {
                t == null -> Icons.Rounded.GraphicEq
                t.isStream -> Icons.Rounded.Radio
                t.isVideo -> Icons.Rounded.Videocam
                else -> Icons.Rounded.MusicNote
            },
            null, tint = skin.textDim.copy(alpha = 0.35f), modifier = Modifier.size(64.dp),
        )
    }
}

@Composable
fun EmptyPlayerHint(modifier: Modifier = Modifier) {
    val skin = LocalSkin.current
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SkinText("Nic teraz nie gra", size = 18.sp, weight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        SkinText(
            "Wybierz plik w Bibliotece albo stację w Radiu.",
            size = 13.sp, color = skin.textDim, maxLines = 3,
        )
    }
}

/** Kolejka odtwarzania w stylu bieżącej skórki. */
@Composable
fun QueueList(s: PlayerEngine.State, modifier: Modifier = Modifier, lcd: Boolean = false) {
    val skin = LocalSkin.current
    val fg = if (lcd) skin.lcdText else skin.text
    val dim = if (lcd) skin.lcdText.copy(alpha = 0.6f) else skin.textDim
    if (s.queue.isEmpty()) {
        Box(modifier.fillMaxWidth().padding(16.dp)) { SkinText("Kolejka jest pusta", color = dim, size = 13.sp) }
        return
    }
    LazyColumn(modifier.fillMaxWidth()) {
        itemsIndexed(s.queue, key = { i, t -> "$i:${t.uri}" }) { i, t ->
            val current = i == s.index
            val rowBg = when {
                current && skin.btn == BtnStyle.TERMINAL -> skin.text
                current && lcd -> skin.lcdText.copy(alpha = 0.18f)
                current -> skin.accent.copy(alpha = 0.12f)
                else -> Color.Transparent
            }
            val rowFg = if (current && skin.btn == BtnStyle.TERMINAL) skin.bg else if (current && !lcd) skin.accent else fg
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(rowBg)
                    .clickable { PlayerEngine.playAt(i) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkinText("%02d.".format(i + 1), size = 12.sp, color = if (current) rowFg else dim, mono = true)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    SkinText(t.title, size = 13.sp, color = rowFg, weight = if (current) FontWeight.Bold else FontWeight.Medium)
                    if (t.artist.isNotBlank() && !lcd) SkinText(t.artist, size = 11.sp, color = dim)
                }
                SkinText(if (t.isStream) "LIVE" else formatTime(t.durationMs), size = 11.sp, color = if (current) rowFg else dim, mono = true)
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Rounded.Close, "Usuń", tint = dim,
                    modifier = Modifier.size(18.dp).clickable { PlayerEngine.removeAt(i) },
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: String? = null, onTrailing: (() -> Unit)? = null) {
    val skin = LocalSkin.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        SkinText(text, size = 15.sp, weight = FontWeight.SemiBold)
        if (trailing != null) {
            SkinText(trailing, size = 12.sp, color = skin.textDim, modifier = Modifier.clickable { onTrailing?.invoke() })
        }
    }
}
