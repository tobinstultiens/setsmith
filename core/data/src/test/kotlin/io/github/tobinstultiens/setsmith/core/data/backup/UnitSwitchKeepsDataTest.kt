package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

/** SET-01: the unit system is only a way of showing values; switching it never rewrites what is stored. */
@RunWith(AndroidJUnit4::class)
class UnitSwitchKeepsDataTest {
    @Test
    fun `switching the unit system and back leaves every stored value of the database byte for byte the same`() =
        runBlocking {
            val app = TestApp()
            app.populate()
            app.settings.setUnitSystem(UnitSystem.METRIC)
            val before = app.snapshot()

            app.settings.setUnitSystem(UnitSystem.IMPERIAL)
            val inPounds = app.snapshot()
            app.settings.setUnitSystem(UnitSystem.METRIC)
            val after = app.snapshot()
            app.stop()

            // Only the one setting differs while imperial is chosen; every table is exactly as it was.
            assertEquals(before.tables, inPounds.tables)
            assertNotEquals(before.settings, inPounds.settings)
            assertEquals(UnitSystem.IMPERIAL.name, inPounds.settings["unit_system"])
            assertEquals(before.tables, after.tables)
            assertEquals(before.settings, after.settings)
        }
}
