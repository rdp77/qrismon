package com.rdp77.qrismon.update

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Reads the latest release from the redirect of github.com/.../releases/latest instead of the REST
 * API: the API allows only 60 unauthenticated calls per hour per IP, often shared behind CGNAT.
 */
class GitHubUpdateChecker(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .build(),
) {
    fun check(currentVersion: String): AppUpdateState {
        return runCatching {
            val tag = when (val latest = latestTag()) {
                is TagLookup.Found -> latest.tag
                is TagLookup.Failed -> return latest.error
            }
            if (AppVersion.compare(tag, currentVersion) > 0) {
                AppUpdateState.UpdateAvailable(latestVersion = tag, downloadUrl = downloadUrl(tag))
            } else {
                AppUpdateState.UpToDate(latestVersion = tag)
            }
        }.getOrElse { error ->
            AppUpdateState.Error(
                AppUpdateState.Error.Reason.Other,
                error.message ?: error::class.java.simpleName,
            )
        }
    }

    private fun latestTag(): TagLookup {
        val request = Request.Builder().url(LATEST_RELEASE_URL).head().build()
        client.newCall(request).execute().use { response ->
            if (!response.isRedirect) return TagLookup.Failed(httpError(response.code))
            val tag = tagFromReleaseUrl(response.header("Location"))
                ?: return TagLookup.Failed(AppUpdateState.Error(AppUpdateState.Error.Reason.Unreadable))
            return TagLookup.Found(tag)
        }
    }

    /** Direct APK link when the release has the asset release.yml uploads, else the release page. */
    private fun downloadUrl(tag: String): String {
        val apkUrl = "$RELEASES_URL/download/$tag/qrismon-$tag-release.apk"
        val request = Request.Builder().url(apkUrl).head().build()
        val apkExists = runCatching {
            client.newCall(request).execute().use { it.isRedirect || it.isSuccessful }
        }.getOrDefault(false)
        return if (apkExists) apkUrl else "$RELEASES_URL/tag/$tag"
    }

    private sealed interface TagLookup {
        data class Found(val tag: String) : TagLookup
        data class Failed(val error: AppUpdateState.Error) : TagLookup
    }

    companion object {
        private const val RELEASES_URL = "https://github.com/rdp77/qrismon/releases"
        private const val LATEST_RELEASE_URL = "$RELEASES_URL/latest"
        private const val HTTP_FORBIDDEN = 403
        private const val HTTP_TOO_MANY_REQUESTS = 429

        /** `.../releases/tag/1.2.0` -> `1.2.0`; null when there is no release (redirect to `/releases`). */
        fun tagFromReleaseUrl(location: String?): String? {
            val segments = location?.toHttpUrlOrNull()?.pathSegments ?: return null
            val tagIndex = segments.indexOf("tag")
            if (tagIndex < 1 || segments[tagIndex - 1] != "releases") return null
            return segments.getOrNull(tagIndex + 1)?.takeIf { it.isNotBlank() }
        }

        fun httpError(code: Int): AppUpdateState.Error {
            return if (code == HTTP_FORBIDDEN || code == HTTP_TOO_MANY_REQUESTS) {
                AppUpdateState.Error(AppUpdateState.Error.Reason.RateLimited)
            } else {
                AppUpdateState.Error(AppUpdateState.Error.Reason.Http, code.toString())
            }
        }
    }
}
