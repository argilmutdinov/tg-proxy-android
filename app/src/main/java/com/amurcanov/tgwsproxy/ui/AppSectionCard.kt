package com.amurcanov.tgwsproxy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * A single clipped gradient, rather than a translucent elevated Surface.
 * Avoids rectangular compositing/shadow artifacts on some Android GPUs.
 */
@Composable
fun AppSectionCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 17.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.22f
    val shape = RoundedCornerShape(28.dp)
    CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
        Column(
            modifier = modifier.fillMaxWidth().clip(shape)
                .background(Brush.linearGradient(
                    if (dark) listOf(Color(0xFF22344B), Color(0xFF1E2C43), Color(0xFF242E47))
                    else listOf(Color(0xFFF4FAFF), Color(0xFFEEF3FF), Color(0xFFE9F0FC))
                ))
                .border(1.dp, if (dark) Color(0xFF374A64) else Color.White, shape)
                .padding(contentPadding),
            verticalArrangement = verticalArrangement,
            content = content
        )
    }
}
