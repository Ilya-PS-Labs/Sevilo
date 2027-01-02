package com.wuvilo.design.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wuvilo.core.model.BarMaterial
import com.wuvilo.design.theme.LocalWuviloColors

@Composable
fun WuviloGlassCard(
    modifier: Modifier = Modifier,
    material: BarMaterial = BarMaterial.GLASS,
    cornerRadius: Dp = 22.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalWuviloColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = when (material) {
        BarMaterial.GLASS -> Brush.verticalGradient(
            listOf(Color(0xD81D1B20), Color(0xC8151417)),
        )
        BarMaterial.FROSTED -> Brush.verticalGradient(
            listOf(Color(0xB8242228), Color(0xA617151A)),
        )
        BarMaterial.TRANSPARENT -> Brush.verticalGradient(
            listOf(Color(0x52151417), Color(0x3D151417)),
        )
        BarMaterial.SOLID -> Brush.verticalGradient(
            listOf(colors.surface2, colors.surface),
        )
    }
    val borderColor = when (material) {
        BarMaterial.TRANSPARENT -> Color(0x2EF2EEE8)
        else -> colors.line
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(1.dp, borderColor), shape)
            .padding(14.dp),
        content = content,
    )
}

@Composable
fun WuviloSettingToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWuviloColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, color = colors.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(text = subtitle, color = colors.ink2, fontSize = 12.sp)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.ink,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.ink2,
                uncheckedTrackColor = colors.surface2,
            ),
        )
    }
}

@Composable
fun WuviloStatusBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
    ) {
        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
            Text(text = text, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
