package com.projo.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.projo.launcher.audio.UiSoundEngine
import com.projo.launcher.data.AppItem
import com.projo.launcher.data.WallpaperTheme

val LocalUiSound = staticCompositionLocalOf<UiSoundEngine> {
    error("LocalUiSound not provided")
}

object ProjoColors {
    val Accent = Color(0xFF38BDF8)
    val AccentSoft = Color(0x2B38BDF8)
    val FocusAmber = Color(0xFFF59E0B)
    val FocusAmberSoft = Color(0x33F59E0B)
    val Emerald = Color(0xFF34D399)
    val EmeraldSoft = Color(0x2934D399)
    val Danger = Color(0xFFEF4444)

    val Surface = Color(0xFF101520)
    val Card = Color(0xFF161D2B)
    val CardFocus = Color(0xFF212C42)
    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFFCBD5E1)
    val TextMuted = Color(0xFF8392A7)
    val Hairline = Color(0x22FFFFFF)

    fun backgroundBrush(theme: WallpaperTheme): Brush = when (theme) {
        WallpaperTheme.OLED_PURE -> Brush.verticalGradient(listOf(Color(0xFF030406), Color(0xFF070A0F)))
        WallpaperTheme.CINEMA_MIDNIGHT -> Brush.verticalGradient(listOf(Color(0xFF080D18), Color(0xFF10192D)))
        WallpaperTheme.WARM_CARBON -> Brush.verticalGradient(listOf(Color(0xFF0C0A09), Color(0xFF171310)))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TopBarActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    highlight: Boolean = false,
    accent: Boolean = false,
    playClickSound: Boolean = true,
    badgeText: String? = null
) {
    val sfx = LocalUiSound.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, tween(130), label = "topBtnScale")

    val bg by animateColorAsState(
        targetValue = when {
            focused && highlight -> Color(0xFFFBBF24)
            focused && accent -> Color(0xFF7DD3FC)
            focused -> Color(0xFF25324B)
            highlight -> ProjoColors.FocusAmber
            accent -> Color(0xFF16354A)
            else -> Color(0xFF131A27)
        },
        animationSpec = tween(130),
        label = "topBtnBg"
    )

    val fg = when {
        highlight -> Color(0xFF08090C)
        focused && accent -> Color(0xFF06131D)
        focused -> Color.White
        accent -> ProjoColors.Accent
        else -> ProjoColors.TextSecondary
    }

    val border = when {
        focused -> BorderStroke(2.dp, Color.White)
        highlight -> BorderStroke(1.5.dp, Color(0xFFFDE68A))
        accent -> BorderStroke(1.dp, ProjoColors.Accent.copy(alpha = 0.6f))
        else -> BorderStroke(1.dp, ProjoColors.Hairline)
    }

    Surface(
        modifier = modifier
            .zIndex(if (focused) 6f else 0f)
            .scale(scale)
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .onFocusChanged {
                if (it.isFocused && !focused) sfx.playMove()
                focused = it.isFocused
            }
            .combinedClickable(
                onClick = {
                    if (playClickSound) sfx.playClick()
                    onClick()
                },
                onLongClick = onLongClick?.let { cb ->
                    {
                        sfx.playClick()
                        cb()
                    }
                }
            )
            .focusable(),
        shape = RoundedCornerShape(10.dp),
        color = bg,
        border = border,
        shadowElevation = if (focused || highlight) 10.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Text(
                text = text,
                color = fg,
                fontSize = 12.5.sp,
                fontWeight = if (highlight || focused || accent) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!badgeText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .background(
                            if (highlight) Color(0x33000000) else ProjoColors.EmeraldSoft,
                            RoundedCornerShape(5.dp)
                        )
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = if (highlight) Color(0xFF08090C) else ProjoColors.Emerald,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherAppTile(
    app: AppItem,
    isPinned: Boolean,
    large: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sfx = LocalUiSound.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.07f else 1f, tween(140), label = "tileScale")
    val tileHeight = if (large) 106.dp else 94.dp

    Surface(
        modifier = modifier
            .zIndex(if (focused) 8f else 0f)
            .scale(scale)
            .height(tileHeight)
            .clip(RoundedCornerShape(12.dp))
            .onFocusChanged {
                if (it.isFocused && !focused) sfx.playMove()
                focused = it.isFocused
            }
            .combinedClickable(
                onClick = {
                    sfx.playClick()
                    onClick()
                },
                onLongClick = {
                    sfx.playClick()
                    onLongClick()
                }
            )
            .focusable(),
        shape = RoundedCornerShape(12.dp),
        color = if (focused) ProjoColors.CardFocus else ProjoColors.Card,
        border = BorderStroke(
            if (focused) 2.5.dp else 1.dp,
            if (focused) ProjoColors.Accent else ProjoColors.Hairline
        ),
        shadowElevation = if (focused) 14.dp else 2.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (app.banner != null) {
                Image(
                    bitmap = app.banner,
                    contentDescription = app.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD905070B))))
                )
                Text(
                    text = app.label,
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF1A2438), Color(0xFF0E1420))
                            )
                        )
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (app.icon != null) {
                        Image(
                            bitmap = app.icon,
                            contentDescription = app.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(if (large) 48.dp else 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = ProjoColors.Accent,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = app.label,
                        color = ProjoColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isPinned && !large) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(Color(0xCC05070B), RoundedCornerShape(5.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text("★", color = ProjoColors.FocusAmber, fontSize = 10.sp)
                }
            }
        }
    }
}
