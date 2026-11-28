package pl.radiola.player.library

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.radiola.player.player.Track

/** Odczyt lokalnych plików audio/wideo z MediaStore. */
object MediaLibrary {

    suspend fun loadAudio(ctx: Context): List<Track> = withContext(Dispatchers.IO) {
        val out = ArrayList<Track>()
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val proj = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME,
        )
        try {
            ctx.contentResolver.query(uri, proj, null, null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val iMime = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val iName = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val albumId = c.getLong(iAlbumId)
                    val art = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
                    val artist = c.getString(iArtist).orEmpty().let { if (it == "<unknown>") "" else it }
                    out += Track(
                        uri = ContentUris.withAppendedId(uri, id).toString(),
                        title = c.getString(iTitle) ?: c.getString(iName) ?: "Bez tytułu",
                        artist = artist,
                        album = c.getString(iAlbum).orEmpty(),
                        durationMs = c.getLong(iDur),
                        isVideo = false,
                        artUri = art.toString(),
                        mime = c.getString(iMime) ?: extMime(c.getString(iName)),
                    )
                }
            }
        } catch (_: SecurityException) {}
        out
    }

    suspend fun loadVideo(ctx: Context): List<Track> = withContext(Dispatchers.IO) {
        val out = ArrayList<Track>()
        val uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val proj = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DISPLAY_NAME,
        )
        try {
            ctx.contentResolver.query(uri, proj, null, null, "${MediaStore.Video.Media.DATE_ADDED} DESC")?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val iTitle = c.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val iMime = c.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val iName = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val content = ContentUris.withAppendedId(uri, id)
                    out += Track(
                        uri = content.toString(),
                        title = c.getString(iName) ?: c.getString(iTitle) ?: "Wideo",
                        durationMs = c.getLong(iDur),
                        isVideo = true,
                        artUri = content.toString(),
                        mime = c.getString(iMime),
                    )
                }
            }
        } catch (_: SecurityException) {}
        out
    }

    /** Pozycja z dowolnego Uri (SAF, intencja VIEW, adres http). */
    fun trackFromUri(ctx: Context, uri: Uri, mimeHint: String? = null): Track {
        val scheme = uri.scheme ?: ""
        if (scheme == "http" || scheme == "https" || scheme == "rtsp" || scheme == "rtmp" || scheme == "mms") {
            val name = uri.lastPathSegment ?: uri.host ?: uri.toString()
            val looksLikeFile = Regex("\\.(mp3|flac|m4a|aac|ogg|opus|wav|mp4|mkv|webm|avi|mov)$", RegexOption.IGNORE_CASE)
                .containsMatchIn(uri.path ?: "")
            return Track(
                uri = uri.toString(), title = name, artist = uri.host ?: "",
                isStream = !looksLikeFile, isVideo = mimeHint?.startsWith("video") == true,
                mime = mimeHint,
            )
        }
        var name: String? = null
        try {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) name = c.getString(0)
            }
        } catch (_: Throwable) {}
        val mime = mimeHint ?: try { ctx.contentResolver.getType(uri) } catch (_: Throwable) { null } ?: extMime(name)
        val isVideo = mime?.startsWith("video") == true ||
            Regex("\\.(mp4|mkv|avi|mov|wmv|webm|flv|3gp|ts|m2ts|mpg|mpeg|vob|ogv)$", RegexOption.IGNORE_CASE).containsMatchIn(name ?: "")
        return Track(
            uri = uri.toString(),
            title = name?.substringBeforeLast('.') ?: uri.lastPathSegment ?: "Plik",
            artist = name?.substringAfterLast('.', "")?.uppercase().orEmpty(),
            isVideo = isVideo,
            artUri = if (isVideo) uri.toString() else null,
            mime = mime,
        )
    }

    private fun extMime(name: String?): String? {
        val ext = name?.substringAfterLast('.', "")?.lowercase() ?: return null
        return when (ext) {
            "mp3" -> "audio/mpeg"; "flac" -> "audio/flac"; "ogg", "oga" -> "audio/ogg"; "opus" -> "audio/opus"
            "m4a", "aac" -> "audio/aac"; "wav" -> "audio/wav"; "wma" -> "audio/x-ms-wma"; "ape" -> "audio/ape"
            "mp4", "m4v" -> "video/mp4"; "mkv" -> "video/x-matroska"; "avi" -> "video/avi"; "webm" -> "video/webm"
            else -> null
        }
    }
}
