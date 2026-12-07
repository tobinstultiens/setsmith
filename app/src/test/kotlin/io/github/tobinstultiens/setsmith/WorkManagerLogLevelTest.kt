package io.github.tobinstultiens.setsmith

import android.util.Log
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkManagerLogLevelTest {
    @Test
    fun debugBuildKeepsDebugLogging() {
        assertEquals(Log.DEBUG, workManagerLogLevel(debuggable = true))
    }

    @Test
    fun releaseBuildLogsWarningsAndErrorsOnly() {
        assertEquals(Log.WARN, workManagerLogLevel(debuggable = false))
    }
}
