package io.github.tobinstultiens.setsmith.feature.log.training

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.chart.LineChartImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The file provider of the shared graph (PRG-03). It is a subclass of its own because the app has a second provider
 * for backups, and two entries of the same class cannot share a manifest. Its paths
 * (`res/xml/graph_share_paths.xml`) reach one directory of the cache and nothing else; it is not exported, so a
 * receiver gets a read permission for the one file it is handed, and only for that share.
 */
class GraphShareProvider : FileProvider(R.xml.graph_share_paths)

/** Renders the graph to a PNG in the cache and builds the share sheet intent for it. */
internal object GraphShare {
    /** The directory in the cache that is shared (the only path of `graph_share_paths.xml`). */
    const val DIRECTORY = "shared_graphs"

    /** The one file, overwritten by every share. */
    const val FILE_NAME = "graph.png"

    fun authority(context: Context): String = "${context.packageName}.graphshare"

    /**
     * The chooser that shares [request] as an image: the graph as it was shown (metric, range and options), under the
     * exercise's name and the metric and dates, on a white background, written to the fixed file in the cache and
     * handed over with a read permission for that one share.
     */
    suspend fun intent(
        context: Context,
        formatter: GraphFormatter,
        request: GraphShareRequest,
        chooserTitle: String,
    ): Intent {
        val spec = formatter.chartSpec(request.series, request.repCount, request.options)
        val subtitle =
            context.getString(
                R.string.graph_share_subtitle,
                formatter.metricName(request.metric, request.repCount),
                formatter.dates(request.from, request.to),
            )
        val image = LineChartImage.render(context, spec, request.exerciseName, subtitle)
        val file = File(File(context.cacheDir, DIRECTORY), FILE_NAME)
        withContext(Dispatchers.IO) {
            file.parentFile?.mkdirs()
            file.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
        }
        val uri = FileProvider.getUriForFile(context, authority(context), file)
        val send =
            Intent(Intent.ACTION_SEND)
                .setType("image/png")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_TITLE, request.exerciseName)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(request.exerciseName, uri)
        return Intent.createChooser(send, chooserTitle)
    }

    private const val PNG_QUALITY = 100
}
