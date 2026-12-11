package com.toffaha.halal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

// Direction: a German supermarket shelf label. Neutral greys; colour lives only in the verdict stamp.
val Emerald = Color(0xFF2F7A4B)
val EmeraldDeep = Color(0xFF1C1D1B)
val Gold = Color(0xFF8A8A84)
val GoldSoft = Color(0xFFEDEDEA)
val Cream = Color(0xFFF4F4F2)
val Ink = Color(0xFF1C1D1B)

/** kept for older references */
val Green = Emerald

@Composable
fun HalalTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme())
        darkColorScheme(
            primary = Color(0xFFECECE9), onPrimary = Color(0xFF161715),
            secondary = Color(0xFFA9A9A3), onSecondary = Color(0xFF161715),
            secondaryContainer = Color(0xFF2A2B28), onSecondaryContainer = Color(0xFFECECE9),
            background = Color(0xFF161715), surface = Color(0xFF161715), onSurface = Color(0xFFECECE9), onBackground = Color(0xFFECECE9),
            surfaceVariant = Color(0xFF1F201E), onSurfaceVariant = Color(0xFFA9A9A3),
            surfaceContainer = Color(0xFF1F201E),
            outline = Color(0xFF3A3B38), outlineVariant = Color(0xFF2C2D2A),
        )
    else
        lightColorScheme(
            primary = Ink, onPrimary = Color.White,
            secondary = Color(0xFF5E5F5A), onSecondary = Color.White,
            secondaryContainer = Color(0xFFE6E6E2), onSecondaryContainer = Ink,
            background = Cream, surface = Cream, onSurface = Ink, onBackground = Ink,
            surfaceVariant = Color.White, onSurfaceVariant = Color(0xFF5E5F5A),
            surfaceContainer = Color.White,
            outline = Color(0xFFC9C9C4), outlineVariant = Color(0xFFE2E2DE),
        )
    MaterialTheme(colorScheme = scheme, content = content)
}

/** 8-point star (Rub el Hizb): two squares rotated 45° */
fun DrawScope.star8(center: Offset, r: Float, color: Color, stroke: Float? = null) {
    for (rot in listOf(0.0, Math.PI / 4)) {
        val p = Path()
        for (i in 0 until 4) {
            val a = rot + i * Math.PI / 2 + Math.PI / 4
            val x = center.x + r * cos(a).toFloat()
            val y = center.y + r * sin(a).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        drawPath(p, color, style = if (stroke != null) Stroke(stroke) else Fill)
    }
}

/** Tiled geometric star pattern — use as a background layer */
@Composable
fun IslamicPattern(modifier: Modifier = Modifier, color: Color = Gold.copy(alpha = 0.18f), cell: Dp = 34.dp) {
    Canvas(modifier) {
        val c = cell.toPx()
        val r = c * 0.36f
        var y = 0f
        var row = 0
        while (y < size.height + c) {
            var x = if (row % 2 == 0) 0f else c / 2
            while (x < size.width + c) {
                star8(Offset(x, y), r, color, stroke = 1.2.dp.toPx())
                star8(Offset(x, y), r * 0.35f, color.copy(alpha = color.alpha * 0.8f))
                x += c
            }
            y += c * 0.75f
            row++
        }
    }
}

/** Small gold star used as divider ornament */
@Composable
fun StarOrnament(size: Dp = 12.dp, color: Color = Gold) {
    Canvas(Modifier.size(size)) { star8(center, this.size.minDimension / 2, color) }
}

/** Plain hairline divider */
@Composable
fun GoldDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/** Header: flat, the 8-point star as a one-colour mark, the name, the basmala in quiet text */
@Composable
fun IslamicHeader() {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            StarOrnament(16.dp, Emerald)
            Spacer(Modifier.width(8.dp))
            Text("Halal Scanner", color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("بسم الله الرحمن الرحيم", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
    }
}

/** Section title: plain text, hierarchy from size and colour */
@Composable
fun SectionTitle(text: String) {
    Text(text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
}
