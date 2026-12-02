package io.github.tobinstultiens.setsmith.feature.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import io.github.tobinstultiens.setsmith.MainActivity

/**
 * Restarts the app process after a restore has been committed, so the restored data is put in place
 * before the database and the settings are opened again, and every screen starts from it.
 *
 * A fresh process is the only reliable way to drop every in-memory copy of the old data: the Room
 * database and the settings DataStore are application-wide singletons that cannot be reopened in place.
 * The current process starts [RestartActivity] in a separate, short-lived process and exits; that
 * activity makes sure the old process is gone, starts [MainActivity] in a new main process and exits too.
 *
 * If the restart is interrupted anyway, nothing is lost: the committed restore is installed at the next
 * start of the app, whenever that is.
 */
object AppRestarter {
    fun restart(context: Context) {
        val intent =
            Intent(context, RestartActivity::class.java)
                .putExtra(RestartActivity.EXTRA_PID, Process.myPid())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }
}

/** Runs in the `:restart` process (see the manifest); never in the main one. */
class RestartActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val oldPid = intent.getIntExtra(EXTRA_PID, -1)
        if (oldPid > 0 && oldPid != Process.myPid()) Process.killProcess(oldPid)
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
        finish()
        Runtime.getRuntime().exit(0)
    }

    companion object {
        const val EXTRA_PID = "io.github.tobinstultiens.setsmith.extra.RESTART_PID"
    }
}
