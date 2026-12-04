// Copyright (c) 2026 RSG-KH | Apache-2.0 License
package com.rsgkh.calendar

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.width
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], qualifiers = "sw411dp-w411dp-h891dp-port-420dpi")
class CalendarRotationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun openMonthResizesAndKeepsSelectionThroughRotation() {
        val grid = compose.onNodeWithTag("month-grid")
        val selectedDay = compose.onNode(isSelected() and hasAnyAncestor(hasTestTag("month-grid")))
        val initialDayTag = selectedDay.fetchSemanticsNode().config[SemanticsProperties.TestTag]
        grid.performTouchInput { swipeLeft() }
        val dayTag = selectedDay.fetchSemanticsNode().config[SemanticsProperties.TestTag]
        assertNotEquals(initialDayTag, dayTag)
        val portraitWidth = grid.getUnclippedBoundsInRoot().width

        fun rotate(qualifiers: String, navigation: String) {
            RuntimeEnvironment.setQualifiers(qualifiers)
            compose.activityRule.scenario.recreate()
            compose.onNodeWithTag(navigation).assertIsDisplayed()
            compose.onNodeWithTag(dayTag).assertIsDisplayed().assertIsSelected()
        }

        rotate("sw411dp-w891dp-h411dp-land-420dpi", "navigation-rail")
        assertNotEquals(portraitWidth, grid.getUnclippedBoundsInRoot().width)
        rotate("sw411dp-w411dp-h891dp-port-420dpi", "bottom-navigation")
        assertEquals(portraitWidth, grid.getUnclippedBoundsInRoot().width)
    }
}
