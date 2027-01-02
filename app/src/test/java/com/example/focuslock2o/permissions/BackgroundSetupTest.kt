package com.example.focuslock2o.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundSetupTest {

    @Test
    fun asksForExtraSetupOnlyOnBrandsThatNeedIt() {
        assertTrue(BackgroundSetup.isNeeded("Xiaomi"))
        assertTrue(BackgroundSetup.isNeeded("OPPO"))
        assertFalse(BackgroundSetup.isNeeded("Google"))
        assertFalse(BackgroundSetup.isNeeded("samsung"))
    }

    @Test
    fun stillHasStepsForOtherPhones() {
        assertEquals(2, BackgroundSetup.steps("Google").size)
    }
}
