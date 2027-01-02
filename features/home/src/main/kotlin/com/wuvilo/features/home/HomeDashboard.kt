package com.wuvilo.features.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wuvilo.core.model.HomeCustomization
import com.wuvilo.core.model.SpaceType
import com.wuvilo.design.components.WuviloStatusBadge
import com.wuvilo.design.icons.R as IconsR
import com.wuvilo.design.theme.LocalWuviloColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboard(
    home: HomeCustomization,
    activeSpace: SpaceType,
    isPrivateMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWuviloColors.current
    val now = Date()
    val timePattern = if (home.clock24Hour) "HH:mm" else "h:mm"
    val locale = if (home.arabicDigits) Locale("ar") else Locale.US
    val timeStr = SimpleDateFormat(timePattern, locale).format(now)
    val dateStr = SimpleDateFormat("EEEE، d MMMM", Locale("ar")).format(now)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        if (isPrivateMode) Color(0xFF281A38) else colors.accent.copy(alpha = 0.24f),
                        colors.bg,
                    ),
                    radius = 900f,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            WuviloStatusBadge(
                text = if (isPrivateMode) "التصفح الخاص" else activeSpace.labelAr,
                color = if (isPrivateMode) Color(0xFF9B87F5) else colors.accent,
            )

            Spacer(Modifier.height(22.dp))

            if (home.showLogo) {
                Image(
                    painter = painterResource(IconsR.drawable.wuvilo_mark),
                    contentDescription = "ووفيلو",
                    modifier = Modifier.size(84.dp),
                )
                Spacer(Modifier.height(14.dp))
            }

            if (home.showClock) {
                Text(
                    text = timeStr,
                    color = colors.ink,
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Light,
                )
            }

            if (home.showDate) {
                Text(
                    text = dateStr,
                    color = colors.ink2,
                    fontSize = 15.sp,
                )
            }

            if (home.showGreeting) {
                Spacer(Modifier.height(12.dp))
                val greeting = home.customGreeting.ifBlank {
                    if (isPrivateMode) "جلسة خاصة معزولة تماماً" else "أهلاً بك في ووفيلو"
                }
                Text(text = greeting, color = colors.ink2, fontSize = 14.sp)
            }
        }
    }
}
