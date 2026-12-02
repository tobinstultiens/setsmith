package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Stored data is never opened in the `:restart` process that `RestartActivity` runs in (DAT-01). */
@RunWith(AndroidJUnit4::class)
class AppProcessTest {
    @Test(expected = IllegalStateException::class)
    fun `the restart process may not open stored data`() {
        AppProcess.requireDataProcess("io.github.tobinstultiens.setsmith:restart")
    }

    @Test
    fun `the main process and an unknown name may`() {
        AppProcess.requireDataProcess("io.github.tobinstultiens.setsmith")
        AppProcess.requireDataProcess(null)
    }

    @Test
    fun `the process tests run in is not the restart process`() {
        assertFalse(AppProcess.currentName().orEmpty().endsWith(AppProcess.RESTART_PROCESS_SUFFIX))
        AppProcess.requireDataProcess()
    }
}
