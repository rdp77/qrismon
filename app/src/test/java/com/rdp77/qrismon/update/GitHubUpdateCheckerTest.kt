package com.rdp77.qrismon.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubUpdateCheckerTest {
    @Test
    fun readsTagFromReleaseRedirect() {
        assertEquals("1.1.1", GitHubUpdateChecker.tagFromReleaseUrl("https://github.com/rdp77/qrismon/releases/tag/1.1.1"))
        assertEquals("v1.9.0", GitHubUpdateChecker.tagFromReleaseUrl("https://github.com/rdp77/qrismon/releases/tag/v1.9.0"))
    }

    @Test
    fun decodesEncodedTag() {
        assertEquals("1.2.0-beta+1", GitHubUpdateChecker.tagFromReleaseUrl("https://github.com/rdp77/qrismon/releases/tag/1.2.0-beta%2B1"))
    }

    @Test
    fun noTagWhenRepoHasNoRelease() {
        assertNull(GitHubUpdateChecker.tagFromReleaseUrl("https://github.com/rdp77/qrismon/releases"))
        assertNull(GitHubUpdateChecker.tagFromReleaseUrl("https://github.com/rdp77/qrismon/releases/tag/"))
        assertNull(GitHubUpdateChecker.tagFromReleaseUrl("https://github.com/login"))
        assertNull(GitHubUpdateChecker.tagFromReleaseUrl("not a url"))
        assertNull(GitHubUpdateChecker.tagFromReleaseUrl(null))
    }

    @Test
    fun forbiddenAndTooManyRequestsAreRateLimits() {
        assertEquals(AppUpdateState.Error.Reason.RateLimited, GitHubUpdateChecker.httpError(403).reason)
        assertEquals(AppUpdateState.Error.Reason.RateLimited, GitHubUpdateChecker.httpError(429).reason)
        assertEquals(AppUpdateState.Error(AppUpdateState.Error.Reason.Http, "500"), GitHubUpdateChecker.httpError(500))
    }
}
