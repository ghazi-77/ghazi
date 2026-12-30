package com.example.ui.screens

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.AcademicNavy
import com.example.ui.theme.AcademicNavyDark
import com.example.ui.theme.EditorialAmberBright
import com.example.ui.theme.StudioTealBright
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    isArabic: Boolean,
    onTimeout: () -> Unit
) {
    LaunchedEffect(Unit) {
        delay(1100L)
        onTimeout()
    }

    val transition = rememberInfiniteTransition(label = "splash_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(900, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(AcademicNavy, AcademicNavyDark)
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                color = StudioTealBright.copy(alpha = 0.14f),
                shape = CircleShape,
                modifier = Modifier.size((96 * pulse).dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "LectureMind AI",
                        tint = StudioTealBright,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
            Text(
                text = "LectureMind AI",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isArabic) {
                    "ذكاء أكاديمي لصوت محاضراتك — بخصوصية كاملة"
                } else {
                    "Academic Intelligence for Your Lectures — Private First"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }
    }
}

private data class OnboardingSlide(
    val icon: ImageVector,
    val accent: Color,
    val titleAr: String,
    val bodyAr: String,
    val titleEn: String,
    val bodyEn: String
)

@Composable
fun OnboardingScreen(
    isArabic: Boolean,
    onFinish: () -> Unit
) {
    val slides = listOf(
        OnboardingSlide(
            icon = Icons.Default.Lock,
            accent = StudioTealBright,
            titleAr = "تسجيل محلي وخصوصية لا تقبل التفاوض",
            bodyAr = "تُحفظ محاضراتك بصيغة M4A/AAC على جهازك فقط، ويستمر التسجيل عند إطفاء الشاشة. لا يُرفع أي تسجيل إلا بعد موافقتك الصريحة.",
            titleEn = "Local Recording & Strict Privacy",
            bodyEn = "Lectures stay on your device as M4A/AAC files and keep recording when the screen turns off. Nothing uploads without explicit consent."
        ),
        OnboardingSlide(
            icon = Icons.Default.RecordVoiceOver,
            accent = EditorialAmberBright,
            titleAr = "فهم العربية واللهجة اليمنية والمصطلحات العلمية",
            bodyAr = "تفريغ صوتي هجين يقسّم المحاضرات الطويلة، يميّز المتحدثين دون افتراض هوية الدكتور، ويحافظ على المصطلحات الإنجليزية بدقة.",
            titleEn = "Arabic, Yemeni Dialect & Scientific Terms",
            bodyEn = "Chunked hybrid transcription separates neutral speakers so you manually assign the lecturer while preserving English terminology."
        ),
        OnboardingSlide(
            icon = Icons.Default.AutoAwesome,
            accent = StudioTealBright,
            titleAr = "تنقية أكاديمية وتصدير DOCX وPDF وTXT",
            bodyAr = "يفصل شرح الدكتور وأسئلة الطلاب وإجاباته عن الأحاديث الجانبية، ويحفظ المقاطع منخفضة الثقة للمراجعة مع تصدير عربي RTL سليم.",
            titleEn = "Academic Filtering & RTL Export",
            bodyEn = "Separates lecturer explanations, student Q&A, and side chatter while keeping uncertain audio for review. Export real DOCX, PDF, and TXT."
        )
    )

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_onboarding_hero) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(colors = listOf(AcademicNavy, AcademicNavyDark))
            )
            .safeDrawingPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "LectureMind AI",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            TextButton(
                onClick = onFinish,
                modifier = Modifier.testTag("onboarding_skip_button")
            ) {
                Text(
                    text = if (isArabic) "تخطي" else "Skip",
                    color = StudioTealBright
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        AsyncImage(
            model = R.drawable.img_onboarding_hero,
            contentDescription = "LectureMind AI acoustic intelligence",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(24.dp))
        )

        Spacer(Modifier.height(24.dp))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { page ->
            val slide = slides[page]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = slide.accent.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = slide.icon,
                        contentDescription = null,
                        tint = slide.accent,
                        modifier = Modifier.padding(12.dp).size(28.dp)
                    )
                }
                Text(
                    text = if (isArabic) slide.titleAr else slide.titleEn,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isArabic) slide.bodyAr else slide.bodyEn,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.80f),
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(slides.size) { index ->
                val selected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .height(8.dp)
                        .width(if (selected) 26.dp else 8.dp)
                        .clip(CircleShape)
                        .background(if (selected) StudioTealBright else Color.White.copy(alpha = 0.3f))
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = {
                if (pagerState.currentPage < slides.lastIndex) {
                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                } else {
                    onFinish()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("onboarding_next_button"),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StudioTealBright,
                contentColor = AcademicNavyDark
            )
        ) {
            Text(
                text = when {
                    pagerState.currentPage < slides.lastIndex -> if (isArabic) "التالي" else "Next"
                    else -> if (isArabic) "ابدأ الآن" else "Get Started"
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
