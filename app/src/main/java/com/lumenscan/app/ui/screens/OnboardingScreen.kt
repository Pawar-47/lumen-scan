package com.lumenscan.app.ui.screens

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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lumenscan.app.R
import com.lumenscan.app.ui.components.GlassPrimaryButton
import com.lumenscan.app.ui.components.GlassSurface
import com.lumenscan.app.ui.components.LumenBackground
import com.lumenscan.app.ui.theme.LumenTheme
import kotlinx.coroutines.launch

/** ONB-001 … ONB-010: four short pages, skippable, no account wall anywhere. */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val palette = LumenTheme.palette
    val pages = listOf(
        OnboardingPage(
            icon = Icons.Rounded.DocumentScanner,
            title = stringResource(R.string.onboarding_1_title),
            body = stringResource(R.string.onboarding_1_body)
        ),
        OnboardingPage(
            icon = Icons.Rounded.AutoAwesome,
            title = stringResource(R.string.onboarding_2_title),
            body = stringResource(R.string.onboarding_2_body)
        ),
        OnboardingPage(
            icon = Icons.Rounded.Lock,
            title = stringResource(R.string.onboarding_3_title),
            body = stringResource(R.string.onboarding_3_body)
        ),
        OnboardingPage(
            icon = Icons.Rounded.TextSnippet,
            title = stringResource(R.string.onboarding_4_title),
            body = stringResource(R.string.onboarding_4_body)
        )
    )

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    LumenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                GlassSurface(shape = CircleShape) {
                    Text(
                        text = stringResource(R.string.onboarding_skip),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                            .clickableText(onFinish)
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                val item = pages[page]
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlassSurface(modifier = Modifier.size(132.dp), shape = CircleShape, strong = true) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                item.icon,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(38.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = item.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(pages.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(width = if (active) 22.dp else 8.dp, height = 8.dp)
                            .background(
                                if (active) palette.accent else palette.textTertiary.copy(alpha = 0.35f),
                                CircleShape
                            )
                    )
                }
            }

            val lastPage = pagerState.currentPage == pages.lastIndex
            GlassPrimaryButton(
                text = if (lastPage) stringResource(R.string.onboarding_start) else "Next",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (lastPage) {
                        onFinish()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                }
            )
        }
    }
}

private data class OnboardingPage(val icon: ImageVector, val title: String, val body: String)

private fun Modifier.clickableText(onClick: () -> Unit): Modifier =
    this.then(
        Modifier.clickable(
            interactionSource = null,
            indication = null,
            onClick = onClick
        )
    )
