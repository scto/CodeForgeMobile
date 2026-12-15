package {{packageName}}

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.ext.junit.runners.AndroidJUnit4
import {{packageName}}.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun greetingIsShown() {
        composeRule.setContent { AppTheme { Greeting("Android") } }
        composeRule.onNodeWithText("Hello Android!").assertIsDisplayed()
    }
}
