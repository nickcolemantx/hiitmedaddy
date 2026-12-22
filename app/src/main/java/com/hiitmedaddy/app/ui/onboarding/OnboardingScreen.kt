package com.hiitmedaddy.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.hiitmedaddy.app.ui.components.HiitIcons
import com.hiitmedaddy.app.ui.components.NeutralTile
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.data.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.hiitmedaddy.app.di.AppScope

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsRepository,
    @AppScope private val scope: CoroutineScope,
) : ViewModel() {
    fun finish(onDone: () -> Unit) {
        scope.launch {
            settings.setOnboardingDone()
            onDone()
        }
    }
}

/** Explains what the app needs and why, then asks for the notification permission. */
@Composable
fun OnboardingScreen(onDone: () -> Unit, vm: OnboardingViewModel = hiltViewModel()) {
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.finish(onDone) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Hiit.Background)
            .statusBarsPadding()
            .padding(24.dp),
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(24.dp))
            Text(
                buildAnnotatedString {
                    append("Hiit Me ")
                    withStyle(SpanStyle(color = Hiit.Orange)) { append("Up") }
                },
                style = HiitType.display(36),
                color = Hiit.Text,
            )
            Text(
                "Interval timer with bells in your headphones and heart rate from your watch.",
                style = HiitType.body(16),
                color = Hiit.TextLight,
                modifier = Modifier.padding(top = 8.dp, bottom = 28.dp),
            )
            Point(HiitIcons.Bell, Hiit.OrangeDeep, Hiit.OrangeLight, "Notifications", "Keeps the timer and pause/skip controls in your notification shade while your screen is off.")
            Point(HiitIcons.Headphones, Hiit.BlueDeep, Hiit.BlueLight, "Headphones", "Bells play through your headphones and briefly lower your music instead of stopping it.")
            Point(HiitIcons.Watch, Hiit.GreenDeep, Hiit.GreenLight, "Your watch", "Install Hiit Me Daddy on your Galaxy Watch for heart rate, steps and distance. It asks for sensor access the first time you start a workout there.")
            Point(HiitIcons.Workouts, Hiit.LavenderDeep, Hiit.Lavender, "No account needed", "Workouts and history stay on your phone.")
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Hiit.Orange)
                .clickable {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        vm.finish(onDone)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("Get started", style = HiitType.body(16, FontWeight.Bold), color = Hiit.Background)
        }
    }
}

@Composable
private fun Point(icon: ImageVector, bg: Color, fg: Color, title: String, body: String) {
    Row(Modifier.padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        NeutralTile(icon, bg, fg)
        Column(Modifier.weight(1f)) {
            Text(title, style = HiitType.body(16, FontWeight.SemiBold), color = Hiit.Text)
            Text(body, style = HiitType.body(14), color = Hiit.TextMuted, modifier = Modifier.padding(top = 2.dp))
        }
    }
}
