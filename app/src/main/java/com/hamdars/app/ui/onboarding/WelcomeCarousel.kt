package com.hamdars.app.ui.onboarding

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * Welcome carousel, shown once on first launch (§16.1): five swipeable
 * slides with progress dots and skip. The last CTA drops the user into
 * adding their first course.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WelcomeCarousel(onSkip: () -> Unit, onFinish: () -> Unit) {
    val slides = OnboardingSlides.all
    val pager = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().padding(Spacing.S4)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onSkip) { Text("رد کردن") }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            val slide = slides[page]
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                SlideArt(slide.art)
                Spacer(Modifier.height(Spacing.S6))
                // The slide title is the page's focal line; headlineSmall made
                // it the same weight as the body beneath it. Spec's headline
                // (24/32) gives the pair a hierarchy.
                Text(
                    slide.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(Modifier.height(Spacing.S2))
                Text(
                    slide.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(Spacing.S3))
        PagerDots(pager.currentPage, slides.size, Modifier.fillMaxWidth())
        Spacer(Modifier.height(Spacing.S3))
        if (pager.currentPage < slides.size - 1) {
            Button(
                onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("بعدی") }
        } else {
            Button(onClick = onFinish, modifier = Modifier.fillMaxWidth()) {
                Text("شروع — افزودن اولین درس")
            }
        }
    }
}
