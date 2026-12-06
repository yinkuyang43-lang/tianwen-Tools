package com.example.kernelsustyleuikit.ui.screen.test

import androidx.annotation.StringRes
import com.example.kernelsustyleuikit.R

enum class TestActionId {
    Action1, Action2, Action3, Action4, Action5,
    Action6, Action7, Action8, Action9, Action10, Action11
}

data class TestAction(
    val id: TestActionId,
    @StringRes val titleRes: Int,
    @StringRes val summaryRes: Int,
)

val DefaultTestActions = listOf(
    TestAction(TestActionId.Action1, R.string.test_action_1, R.string.test_action_1_summary),
    TestAction(TestActionId.Action2, R.string.test_action_2, R.string.test_action_2_summary),
    TestAction(TestActionId.Action3, R.string.test_action_3, R.string.test_action_3_summary),
    TestAction(TestActionId.Action4, R.string.test_action_4, R.string.test_action_4_summary),
    TestAction(TestActionId.Action5, R.string.test_action_5, R.string.test_action_5_summary),
    TestAction(TestActionId.Action6, R.string.test_action_6, R.string.test_action_6_summary),
    TestAction(TestActionId.Action7, R.string.test_action_7, R.string.test_action_7_summary),
    TestAction(TestActionId.Action8, R.string.test_action_8, R.string.test_action_8_summary),
    TestAction(TestActionId.Action9, R.string.test_action_9, R.string.test_action_9_summary),
    TestAction(TestActionId.Action10, R.string.test_action_10, R.string.test_action_10_summary),
    TestAction(TestActionId.Action11, R.string.test_action_11, R.string.test_action_11_summary),
)