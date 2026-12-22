package com.hiitmedaddy.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.hiitmedaddy.app.ui.builder.TimelineBar
import com.hiitmedaddy.app.ui.components.Stepper
import com.hiitmedaddy.app.ui.theme.HiitTheme
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.formatStepperDuration
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StepperTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun plusAndMinusChangeTheValue() {
        compose.setContent {
            HiitTheme {
                var sec by remember { mutableIntStateOf(20) }
                Stepper(
                    value = formatStepperDuration(sec),
                    onMinus = { sec -= 5 },
                    onPlus = { sec += 5 },
                    onValueClick = {},
                    valueDescription = "Work",
                )
            }
        }
        compose.onNodeWithText("20s").assertIsDisplayed()
        compose.onNodeWithContentDescription("Increase Work").performClick()
        compose.onNodeWithText("25s").assertIsDisplayed()
        compose.onNodeWithContentDescription("Decrease Work").performClick()
        compose.onNodeWithContentDescription("Decrease Work").performClick()
        compose.onNodeWithText("15s").assertIsDisplayed()
    }

    @Test
    fun valuesOverAMinuteShowAsMinutes() {
        compose.setContent {
            HiitTheme {
                Stepper(value = formatStepperDuration(90), onMinus = {}, onPlus = {}, onValueClick = {}, valueDescription = "Rest")
            }
        }
        compose.onNodeWithText("1:30").assertIsDisplayed()
    }

    @Test
    fun timelineRendersForLongWorkouts() {
        compose.setContent {
            HiitTheme {
                TimelineBar(List(120) { (if (it % 2 == 0) PhaseType.WORK else PhaseType.REST) to 20 })
            }
        }
        compose.waitForIdle()
    }
}
