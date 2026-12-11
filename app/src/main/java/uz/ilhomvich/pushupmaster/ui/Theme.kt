package uz.ilhomvich.pushupmaster.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Bg = Color(0xFF090B14)
val GlassFill = Color(0x12FFFFFF)
val Border = Color(0x1CFFFFFF)
val Ember = Color(0xFFFF7A1A)
val Magenta = Color(0xFFFF2E7E)
val Good = Color(0xFF3DDC97)
val Muted = Color(0xFF9CA3B4)
val Fire = Brush.linearGradient(listOf(Ember, Magenta))

@Composable
fun PumTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Ember, secondary = Magenta, background = Bg,
        surface = Color(0xFF141826), onBackground = Color.White, onSurface = Color.White
    ),
    content = content
)

@Composable
fun BgGlow(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Bg)) {
        Box(Modifier.size(360.dp).offset((-120).dp, (-140).dp)
            .background(Brush.radialGradient(listOf(Magenta.copy(alpha = .30f), Color.Transparent))))
        Box(Modifier.size(320.dp).align(Alignment.BottomEnd).offset(110.dp, 90.dp)
            .background(Brush.radialGradient(listOf(Ember.copy(alpha = .22f), Color.Transparent))))
        content()
    }
}

@Composable
fun Glass(
    modifier: Modifier = Modifier, padding: Dp = 18.dp, onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .background(GlassFill).border(1.dp, Border, shape).padding(padding),
        content = content
    )
}

@Composable
fun FireButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().height(62.dp).clip(RoundedCornerShape(22.dp))
            .background(Fire).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = Color.White) }
}

@Composable
fun Title(t: String) = Text(t, fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White)

@Composable
fun Bar(progress: Float, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color(0x22FFFFFF))) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(Fire))
    }
}

@Composable
fun Dot(on: Boolean) = Box(Modifier.size(14.dp).clip(CircleShape).background(if (on) Good else Color(0x22FFFFFF)))

@Composable
fun StatBox(emoji: String, value: String, label: String, modifier: Modifier = Modifier) {
    Glass(modifier, padding = 14.dp) {
        Text(emoji, fontSize = 22.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Text(label, fontSize = 12.sp, color = Muted)
    }
}

@Composable
fun MenuItem(emoji: String, title: String, sub: String, danger: Boolean = false, onClick: () -> Unit) {
    Glass(padding = 16.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 26.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (danger) Magenta else Color.White)
                Text(sub, fontSize = 13.sp, color = Muted)
            }
        }
    }
}

@Composable
fun TopBack(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Orqaga", tint = Color.White) }
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Black)
    }
}
