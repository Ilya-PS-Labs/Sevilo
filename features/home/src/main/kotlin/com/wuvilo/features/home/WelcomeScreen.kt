package com.wuvilo.features.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wuvilo.core.model.SearchEngine
import com.wuvilo.design.icons.R as IconsR
import com.wuvilo.design.theme.LocalWuviloColors

/**
 * 4-step Wuvilo Welcome Flow faithfully matching the Wuvilo HTML prototype:
 * 1) Brand Hero  2) Search Engine Picker  3) Default Browser Prompt  4) Ready
 */
@Composable
fun WelcomeScreen(
    selectedEngineId: String,
    onSelectEngine: (String) -> Unit,
    onRequestDefaultBrowser: () -> Unit,
    onComplete: () -> Unit,
) {
    val colors = LocalWuviloColors.current
    var step by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        // Layered translucent waves backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val path1 = Path().apply {
                moveTo(0f, h * 0.68f)
                cubicTo(w * 0.3f, h * 0.56f, w * 0.7f, h * 0.78f, w, h * 0.62f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            val path2 = Path().apply {
                moveTo(0f, h * 0.78f)
                cubicTo(w * 0.35f, h * 0.88f, w * 0.65f, h * 0.68f, w, h * 0.80f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(path1, brush = Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.22f), Color.Transparent)))
            drawPath(path2, brush = Brush.verticalGradient(listOf(Color(0xFF6EA8FE).copy(alpha = 0.14f), Color.Transparent)))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Step indicator dots
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (idx == step) 28.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (idx == step) colors.accent else colors.line),
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "welcome_step",
            ) { current ->
                when (current) {
                    0 -> Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            painter = painterResource(IconsR.drawable.wuvilo_mark),
                            contentDescription = "ووفيلو",
                            modifier = Modifier.size(116.dp),
                        )
                        Spacer(Modifier.height(24.dp))
                        Text("ووفيلو", color = colors.ink, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "متصفح مستقل مبني على محرك GeckoView الرسمي، بخصوصية افتراضية ودعم إضافات Firefox.",
                            color = colors.ink2,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp,
                        )
                    }

                    1 -> Column(modifier = Modifier.fillMaxSize()) {
                        Text("اختر محرك البحث الافتراضي", color = colors.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("يمكنك تغييره في أي وقت من الإعدادات أو شريط البحث.", color = colors.ink2, fontSize = 13.sp)
                        Spacer(Modifier.height(16.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(SearchEngine.BUILT_IN) { engine ->
                                val selected = engine.id == selectedEngineId
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectEngine(engine.id) },
                                    color = if (selected) colors.accent.copy(alpha = 0.14f) else colors.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.line),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Image(
                                            painter = painterResource(engineIconRes(engine.id)),
                                            contentDescription = engine.name,
                                            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)),
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(engine.name, color = colors.ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                            Text(engine.privacySummaryAr, color = colors.ink2, fontSize = 12.sp)
                                        }
                                        if (selected) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.accent)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("اجعل ووفيلو متصفحك الافتراضي", color = colors.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "تُفتح الروابط من تطبيقاتك مباشرة بحماية تتبّع صارمة وبدون إعلانات مزعجة.",
                            color = colors.ink2,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(24.dp))
                        Button(
                            onClick = onRequestDefaultBrowser,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.surface2, contentColor = colors.ink),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, colors.line),
                        ) {
                            Text("تعيين كمتصفح افتراضي", modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                    }

                    else -> Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.ok, modifier = Modifier.size(64.dp))
                        Spacer(Modifier.height(18.dp))
                        Text("جاهز للانطلاق", color = colors.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "تم تهيئة محرك GeckoView وحماية الخصوصية محلياً دون الحاجة لأي حساب سحابي.",
                            color = colors.ink2,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step > 0) {
                    TextButton(onClick = { step -= 1 }) {
                        Text("السابق", color = colors.ink2)
                    }
                } else {
                    TextButton(onClick = onComplete) {
                        Text("تخطي", color = colors.ink2)
                    }
                }
                Button(
                    onClick = {
                        if (step < 3) step += 1 else onComplete()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.bg),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        if (step < 3) "متابعة" else "ابدأ التصفح",
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

fun engineIconRes(engineId: String): Int = when (engineId) {
    "google" -> IconsR.drawable.eng_google
    "brave" -> IconsR.drawable.eng_brave
    "ecosia" -> IconsR.drawable.eng_ecosia
    "kagi" -> IconsR.drawable.eng_kagi
    "mojeek" -> IconsR.drawable.eng_mojeek
    "startpage" -> IconsR.drawable.eng_startpage
    else -> IconsR.drawable.eng_duckduckgo
}
