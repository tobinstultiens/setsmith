package io.github.tobinstultiens.setsmith.core.data.update

import io.github.tobinstultiens.setsmith.core.domain.update.Fetched
import io.github.tobinstultiens.setsmith.core.domain.update.ReleaseAsset
import io.github.tobinstultiens.setsmith.core.domain.update.ReleaseInfo
import io.github.tobinstultiens.setsmith.core.domain.update.ReleaseSource
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateFailure
import io.github.tobinstultiens.setsmith.core.domain.update.UpdateRules
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

/** Reads GitHub's answer about a release (`GET /repos/{owner}/{repo}/releases/latest`); null if it is not one. */
internal object ReleaseJson {
    fun parse(text: String): ReleaseInfo? =
        try {
            val release = JSONObject(text)
            val assets = release.getJSONArray("assets")
            ReleaseInfo(
                tagName = release.getString("tag_name"),
                draft = release.optBoolean("draft", false),
                prerelease = release.optBoolean("prerelease", false),
                notes = if (release.isNull("body")) "" else release.getString("body"),
                assets =
                    (0 until assets.length()).map { index ->
                        val asset = assets.getJSONObject(index)
                        ReleaseAsset(
                            name = asset.getString("name"),
                            sizeBytes = asset.getLong("size"),
                            downloadUrl = asset.getString("browser_download_url"),
                        )
                    },
            )
        } catch (_: JSONException) {
            null
        }
}

/**
 * The latest release of this repository from GitHub's public API, without a token (UPD-01). The request carries the
 * `Accept` header GitHub asks for and the [HttpFetcher]'s `User-Agent`, nothing else.
 */
internal class GitHubReleaseSource(
    private val endpoint: UpdateEndpoint,
    private val fetcher: HttpFetcher,
    private val ioDispatcher: CoroutineDispatcher,
) : ReleaseSource {
    override suspend fun latestRelease(): Fetched<ReleaseInfo> =
        withContext(ioDispatcher) {
            val answer =
                fetcher.get(endpoint.latestReleaseUrl, ACCEPT, UpdateRules.MAX_RELEASE_JSON_BYTES) { body, _ ->
                    body.readBytes().decodeToString()
                }
            when (answer) {
                is Fetched.Failure -> {
                    answer
                }

                is Fetched.Success -> {
                    ReleaseJson.parse(answer.value)?.let { Fetched.Success(it) }
                        ?: Fetched.Failure(UpdateFailure.UNEXPECTED_ANSWER)
                }
            }
        }

    companion object {
        const val ACCEPT = "application/vnd.github+json"
    }
}
