package com.parrasoftware.bichoaudio.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parrasoftware.bichoaudio.R
import com.parrasoftware.bichoaudio.rememberArt
import com.parrasoftware.bichoaudio.ui.songlist.UiSong

// Roboto Medium (sans-serif-medium), igual que el ecualizador
private val HomeFont = FontFamily(Font(DeviceFontFamilyName("sans-serif"), FontWeight.Bold))
private val HeartRed = Color(0xFFE53935)
private val Muted = Color(0xFF8E8E93)
private val Surface = Color(0xFF151517)

@Composable
fun HomeScreen(
    recent: List<UiSong>,
    quick: List<UiSong>,
    added: List<UiSong>,
    favorites: List<UiSong>,
    nowPlaying: com.parrasoftware.bichoaudio.ui.songlist.NowPlayingUi?,
    playbackProgress: () -> Float,
    onMiniPlayerClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onSongClick: (songId: Long, queue: List<Long>) -> Unit,
    onViewAll: (section: String) -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showFavs by remember { mutableStateOf(false) }
    Box(modifier.fillMaxSize().background(Color.Black)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            item { Header { showFavs = true } }

            item {
                SectionTitle("Recently played", "See all") { onViewAll("recent") }
                Spacer(Modifier.height(12.dp))
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent, key = { it.id }) { song ->
                        CoverCard(song, Modifier.width(160.dp)) {
                            onSongClick(song.id, recent.map { it.id })
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }

            item {
                SectionTitle("Quick play", "Shuffle", onShuffle)
                Spacer(Modifier.height(12.dp))
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(quick.chunked(5)) { column ->
                        Column(Modifier.width(300.dp)) {
                            column.forEach { song ->
                                QuickRow(song) { onSongClick(song.id, quick.map { it.id }) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(28.dp))
            }

            item {
                SectionTitle("Recently added", "See all") { onViewAll("added") }
                Spacer(Modifier.height(12.dp))
            }
            items(added.take(8).chunked(2)) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { song ->
                        CoverCard(song, Modifier.weight(1f)) {
                            onSongClick(song.id, added.map { it.id })
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(16.dp))
            }
            item { Spacer(Modifier.height(24.dp)) }
        }

        com.parrasoftware.bichoaudio.ui.songlist.MiniPlayer(
            nowPlaying = nowPlaying,
            progress = playbackProgress,
            onClick = onMiniPlayerClick,
            onPlayPause = onPlayPauseClick,
            onNext = onNextClick,
            modifier = Modifier
                .align(androidx.compose.ui.Alignment.BottomCenter)
                .padding(bottom = 8.dp),
        )

        if (showFavs) {
            FavoritesOverlay(
                favorites = favorites,
                onClose = { showFavs = false },
                onSongClick = { id, queue ->
                    showFavs = false
                    onSongClick(id, queue)
                },
            )
        }
    }
}

@Composable
private fun Header(onHeartClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Image(
            painter = painterResource(R.drawable.bichoaudio_hq),
            contentDescription = "BichoAudio",
            modifier = Modifier
                .height(44.dp)
                .aspectRatio(1920f / 709f),
            contentScale = ContentScale.Fit,
        )
        Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = "Favorites",
            tint = HeartRed,
            modifier = Modifier
                .size(40.dp)
                .clickable(onClick = onHeartClick),
        )
    }
}

@Composable
private fun FavoritesOverlay(
    favorites: List<UiSong>,
    nowPlaying: com.parrasoftware.bichoaudio.ui.songlist.NowPlayingUi?,
    playbackProgress: () -> Float,
    onMiniPlayerClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onClose: () -> Unit,
    onSongClick: (songId: Long, queue: List<Long>) -> Unit,
) {
    BackHandler(onBack = onClose)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Favorites",
                color = Color.White,
                fontFamily = HomeFont,
                fontSize = 24.sp,
            )
            Text(
                text = "Close",
                color = Muted,
                fontFamily = HomeFont,
                fontSize = 14.sp,
                modifier = Modifier.clickable(onClick = onClose),
            )
        }
        if (favorites.isEmpty()) {
            Text(
                text = "You have no favorite songs yet",
                color = Muted,
                fontFamily = HomeFont,
                fontSize = 15.sp,
            )
        } else {
            LazyColumn {
                items(favorites, key = { it.id }) { song ->
                    QuickRow(song) { onSongClick(song.id, favorites.map { it.id }) }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, action: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            color = Color.White,
            fontFamily = HomeFont,
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = action,
            color = Muted,
            fontFamily = HomeFont,
            fontSize = 14.sp,
            modifier = Modifier
                .padding(start = 8.dp)
                .clickable(onClick = onAction),
        )
    }
}

@Composable
private fun CoverCard(song: UiSong, modifier: Modifier, onClick: () -> Unit) {
    val art = rememberArt(song.cover, 512)
    Column(modifier = modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(Surface),
        ) {
            if (art != null) {
                Image(
                    bitmap = art,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = song.title,
            color = Color.White,
            fontFamily = HomeFont,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artist,
            color = Muted,
            fontFamily = HomeFont,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickRow(song: UiSong, onClick: () -> Unit) {
    val art = rememberArt(song.cover, 128)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Surface),
        ) {
            if (art != null) {
                Image(
                    bitmap = art,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = Color.White,
                fontFamily = HomeFont,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                color = Muted,
                fontFamily = HomeFont,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
