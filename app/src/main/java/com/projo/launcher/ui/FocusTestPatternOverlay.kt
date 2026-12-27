package com.projo.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Mire optique 1080p haute précision pensée pour régler la netteté d'un vidéoprojecteur :
 * - Étoile de Siemens centrale (36 secteurs radiaux) : le moindre décalage de focus crée un flou gris immédiat au centre
 * - 4 cibles d'angle (vérification de l'uniformité optique bord vs centre)
 * - Échelle typographique ultra-fine (16sp -> 7.5sp) en contraste pur
 * - Mode grille fine 1px optionnel pour vérifier la géométrie / trapèze
 */
@Composable
fun FocusTestPatternOverlay(
    autoLaunchOnOpen: Boolean,
    uptimeMinutes: Int,
    onTriggerAutofocus: () -> Unit,
    onDismiss: () -> Unit
) {
    val sfx = LocalUiSound.current
    var showFineGrid by remember { mutableStateOf(false) }
    val focusBtnRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusBtnRequester.requestFocus() }
        if (autoLaunchOnOpen) {
            onTriggerAutofocus()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(40f)
            .background(Color.Black)
    ) {
        // Dessin vectoriel plein écran haute précision
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h * 0.45f

            // Grille de géométrie / trapèze (discrète ou fine 1px)
            val step = if (showFineGrid) 24.dp.toPx() else 64.dp.toPx()
            val gridColor = if (showFineGrid) Color(0x55FFFFFF) else Color(0x1EFFFFFF)
            var x = 0f
            while (x <= w) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y <= h) {
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                y += step
            }

            // Cadre périmétrique 1080p (vérifie le recadrage / overscan / trapèze)
            val margin = 18.dp.toPx()
            drawRect(
                color = Color(0xCC38BDF8),
                topLeft = Offset(margin, margin),
                size = Size(w - margin * 2, h - margin * 2),
                style = Stroke(width = 1.5f)
            )

            // Axes centraux
            drawLine(Color(0x5538BDF8), Offset(cx, margin), Offset(cx, h - margin), strokeWidth = 1f)
            drawLine(Color(0x5538BDF8), Offset(margin, cy), Offset(w - margin, cy), strokeWidth = 1f)

            // Étoile de Siemens centrale (haute sensibilité au flou optique)
            val starRadius = (minOf(w, h) * 0.21f)
            drawSiemensStar(Offset(cx, cy), starRadius, spokes = 36)

            // 4 cibles de netteté dans les coins (pour repérer le flou périphérique)
            val cornerOffX = 92.dp.toPx()
            val cornerOffY = 76.dp.toPx()
            val cornerR = 38.dp.toPx()
            drawSiemensStar(Offset(cornerOffX, cornerOffY), cornerR, spokes = 24)
            drawSiemensStar(Offset(w - cornerOffX, cornerOffY), cornerR, spokes = 24)
            drawSiemensStar(Offset(cornerOffX, h - cornerOffY - 36.dp.toPx()), cornerR, spokes = 24)
            drawSiemensStar(Offset(w - cornerOffX, h - cornerOffY - 36.dp.toPx()), cornerR, spokes = 24)

            // Motifs de résolution 1px / 2px (barres verticales & horizontales alternées)
            drawResolutionBars(Offset(cx - starRadius - 96.dp.toPx(), cy - 36.dp.toPx()), 64.dp.toPx(), 72.dp.toPx(), vertical = true)
            drawResolutionBars(Offset(cx + starRadius + 32.dp.toPx(), cy - 36.dp.toPx()), 64.dp.toPx(), 72.dp.toPx(), vertical = false)
        }

        // Échelles typographiques de contrôle fin (gauche & droite du centre)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "MIRE DE NETTETÉ OPTIQUE 1080p  ·  CHAUFFE : $uptimeMinutes min",
                color = ProjoColors.Accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
            Text(
                text = "ABCDEFGHIJKLM 0123456789 — Lignes fines nettes sans halo ni double contour",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal
            )
            Text(
                text = "Contrôle micro-contraste : 9.5sp · HxM8#W@% · Chaque pixel blanc doit être tranché net sur fond noir",
                color = Color(0xFFE2E8F0),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp
            )
            Text(
                text = "Test ultime 7.5sp : 0123456789 ABCDEFGHIJKLMNOPQRSTUVWXYZ — Si ce texte est lisible, la mise au point est parfaite.",
                color = Color(0xFFCBD5E1),
                fontFamily = FontFamily.Monospace,
                fontSize = 7.5.sp
            )
        }

        // Barre de commande flottante en bas
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xE80A0F18),
            border = BorderStroke(1.dp, ProjoColors.Hairline),
            shadowElevation = 18.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TopBarActionButton(
                    text = "Lancer / Ajuster la mise au point",
                    icon = Icons.Rounded.CenterFocusStrong,
                    highlight = true,
                    modifier = Modifier.focusRequester(focusBtnRequester),
                    onClick = {
                        sfx.playFocusChime()
                        onTriggerAutofocus()
                    }
                )
                TopBarActionButton(
                    text = if (showFineGrid) "Grille standard" else "Grille fine (trapèze)",
                    icon = Icons.Rounded.GridOn,
                    accent = showFineGrid,
                    onClick = { showFineGrid = !showFineGrid }
                )
                TopBarActionButton(
                    text = "Fermer (Retour)",
                    icon = Icons.Rounded.Close,
                    onClick = {
                        sfx.playBack()
                        onDismiss()
                    }
                )
            }
        }
    }
}

private fun DrawScope.drawSiemensStar(center: Offset, radius: Float, spokes: Int) {
    // Disque noir de contraste derrière l'étoile
    drawCircle(color = Color.Black, radius = radius + 6f, center = center)
    val stepDeg = 360.0 / (spokes * 2)
    for (i in 0 until spokes * 2 step 2) {
        val a1 = Math.toRadians(i * stepDeg)
        val a2 = Math.toRadians((i + 1) * stepDeg)
        val path = Path().apply {
            moveTo(center.x, center.y)
            lineTo(center.x + (radius * cos(a1)).toFloat(), center.y + (radius * sin(a1)).toFloat())
            lineTo(center.x + (radius * cos(a2)).toFloat(), center.y + (radius * sin(a2)).toFloat())
            close()
        }
        drawPath(path, color = Color.White)
    }
    // Anneaux concentriques fins + point central cyan
    drawCircle(color = ProjoColors.Accent, radius = radius, center = center, style = Stroke(width = 1.5f))
    drawCircle(color = Color.Black, radius = radius * 0.14f, center = center)
    drawCircle(color = ProjoColors.FocusAmber, radius = 3.5f, center = center)
}

private fun DrawScope.drawResolutionBars(topLeft: Offset, width: Float, height: Float, vertical: Boolean) {
    drawRect(color = Color.Black, topLeft = topLeft, size = Size(width, height))
    drawRect(color = Color(0x8838BDF8), topLeft = topLeft, size = Size(width, height), style = Stroke(width = 1f))
    val pitch = 4f // 2px blanc, 2px noir
    if (vertical) {
        var x = topLeft.x + 4f
        while (x < topLeft.x + width - 4f) {
            drawLine(Color.White, Offset(x, topLeft.y + 4f), Offset(x, topLeft.y + height - 4f), strokeWidth = 1.8f)
            x += pitch
        }
    } else {
        var y = topLeft.y + 4f
        while (y < topLeft.y + height - 4f) {
            drawLine(Color.White, Offset(topLeft.x + 4f, y), Offset(topLeft.x + width - 4f, y), strokeWidth = 1.8f)
            y += pitch
        }
    }
}
