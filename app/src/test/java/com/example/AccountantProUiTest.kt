package com.example

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccountantProUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun completeOwnerSetup() {
        composeRule.waitUntilAtLeastOneExists(hasTestTag("setup_display_name_input"), timeoutMillis = 10_000)
        composeRule.onNodeWithTag("setup_display_name_input").performTextInput("Nadia Mansour")
        composeRule.onNodeWithTag("setup_firm_name_input").performTextInput("Mansour Audit")
        composeRule.onNodeWithTag("setup_pin_input").performTextInput("246810")
        composeRule.onNodeWithTag("setup_pin_confirm_input").performTextInput("246810")
        composeRule.onNodeWithTag("setup_submit_button").performScrollTo().performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("dashboard_screen"), timeoutMillis = 15_000)
    }

    @Test
    fun `first launch owner setup unlocks dashboard with zero fake data and supports navigation and locking`() {
        completeOwnerSetup()

        composeRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Mansour Audit").assertIsDisplayed()
        composeRule.onNodeWithText("0 registered").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_workspaces").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("workspaces_screen"), timeoutMillis = 5_000)
        composeRule.onNodeWithTag("workspaces_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_modules").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("modules_screen"), timeoutMillis = 5_000)
        composeRule.onNodeWithTag("modules_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tab_security").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("security_screen"), timeoutMillis = 5_000)
        composeRule.onNodeWithTag("security_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("lock_workspace_button").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("unlock_pin_input"), timeoutMillis = 10_000)
        composeRule.onNodeWithTag("unlock_pin_input").assertIsDisplayed()
    }

    @Test
    fun `multi-company creation, detail inspection, and workspace switching work end-to-end`() {
        completeOwnerSetup()

        // Create Company 1 from empty dashboard button
        composeRule.onNodeWithTag("dashboard_create_company_button").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("company_form_screen"), timeoutMillis = 5_000)

        composeRule.onNodeWithTag("company_legal_name_input").performTextInput("Nile Trading LLC")
        composeRule.onNodeWithTag("company_code_input").performTextInput("NILE01")
        composeRule.onNodeWithTag("company_form_screen").performScrollToNode(hasTestTag("company_form_save_button"))
        composeRule.onNodeWithTag("company_form_save_button").performClick()

        // Lands on Company Detail screen with Active Workspace status
        composeRule.waitUntilAtLeastOneExists(hasTestTag("company_detail_screen"), timeoutMillis = 10_000)
        composeRule.onNodeWithTag("detail_edit_company_button").assertIsDisplayed()

        // Navigate back to Overview via Back icon (desc "Back to workspaces") and navigate to Workspaces tab
        composeRule.onNodeWithTag("detail_tab_periods").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("add_period_button"), timeoutMillis = 5_000)
        composeRule.onNodeWithTag("detail_tab_tax_profile").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("save_tax_profile_button"), timeoutMillis = 5_000)

        // Return to top-level Workspaces tab by pressing Android back or contentDescription button
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitUntilAtLeastOneExists(hasTestTag("dashboard_screen"), timeoutMillis = 5_000)
        composeRule.onNodeWithTag("topbar_active_workspace_label", useUnmergedTree = true).assertTextContains("Nile Trading LLC (NILE01)")

        // Navigate to Workspaces and create Company 2
        composeRule.onNodeWithTag("nav_tab_workspaces").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("create_company_button"), timeoutMillis = 5_000)
        composeRule.onNodeWithTag("create_company_button").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("company_form_screen"), timeoutMillis = 5_000)

        composeRule.onNodeWithTag("company_legal_name_input").performTextInput("Delta Foods SAE")
        composeRule.onNodeWithTag("company_code_input").performTextInput("DELTA02")
        composeRule.onNodeWithTag("company_form_screen").performScrollToNode(hasTestTag("company_form_save_button"))
        composeRule.onNodeWithTag("company_form_save_button").performClick()

        composeRule.waitUntilAtLeastOneExists(hasTestTag("company_detail_screen"), timeoutMillis = 10_000)
        composeRule.activityRule.scenario.onActivity { activity ->
            activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitUntilAtLeastOneExists(hasTestTag("workspaces_screen"), timeoutMillis = 5_000)
        composeRule.onNodeWithTag("topbar_active_workspace_label", useUnmergedTree = true)
            .assertTextContains("Delta Foods SAE (DELTA02)")

        // Switch back to Company 1 via topbar switcher sheet
        composeRule.onNodeWithTag("topbar_switch_workspace_button").performClick()
        composeRule.waitUntilAtLeastOneExists(hasTestTag("switcher_option_NILE01"), timeoutMillis = 5_000)
        composeRule.onNodeWithTag("switcher_option_NILE01").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            try {
                composeRule.onNodeWithTag("topbar_active_workspace_label", useUnmergedTree = true).assertTextContains("Nile Trading LLC (NILE01)")
                true
            } catch (_: AssertionError) {
                false
            }
        }
    }
}
