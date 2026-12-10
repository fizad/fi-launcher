package com.example

import com.example.model.AppEntry
import com.example.model.AppFilter
import com.example.model.HomeGridOrder
import com.example.model.HomeGridSlot
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {

    private val sampleApps = listOf(
        AppEntry("Calculator", "com.android.calculator2", ".Calculator", true),
        AppEntry("Calendar", "com.android.calendar", ".AllInOneActivity", true),
        AppEntry("Camera", "com.android.camera", ".CameraActivity", true),
        AppEntry("Clock", "com.android.deskclock", ".DeskClock", true),
        AppEntry("My Calendar Notes", "org.example.notes", ".MainActivity", false)
    )

    private val sampleSlots = sampleApps.map { HomeGridSlot(it.componentKey, it) }

    @Test
    fun `filter returns all slots for blank query`() {
        assertEquals(sampleSlots, AppFilter.filterSlots(sampleSlots, "   "))
    }

    @Test
    fun `filter prioritizes prefix matches before substring matches`() {
        val result = AppFilter.filterSlots(sampleSlots, "cal")
        assertEquals(
            listOf("Calculator", "Calendar", "My Calendar Notes"),
            result.mapNotNull { it.app?.label }
        )
    }

    @Test
    fun `filter is case insensitive`() {
        val result = AppFilter.filterSlots(sampleSlots, "CAMERA")
        assertEquals(listOf("Camera"), result.mapNotNull { it.app?.label })
    }

    @Test
    fun `home grid places single item at bottom left with trailing spacers`() {
        val result = HomeGridOrder.arrangeBottomUp(sampleApps.take(1), columns = 4)
        assertEquals(
            listOf("Calculator", null, null, null),
            result.map { it.app?.label }
        )
    }

    @Test
    fun `home grid arranges full bottom row first and pads top overflow row from left`() {
        val result = HomeGridOrder.arrangeBottomUp(sampleApps, columns = 4)
        assertEquals(
            listOf(
                "My Calendar Notes", null, null, null,
                "Calculator", "Calendar", "Camera", "Clock"
            ),
            result.map { it.app?.label }
        )
    }
}
