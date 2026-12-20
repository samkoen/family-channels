package com.familychannels.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.familychannels.data.api.ChildApi
import com.familychannels.domain.error.QuotaExceededException
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [28])
class FamilyRepositoryQuotaTest {
    private lateinit var server: MockWebServer
    private lateinit var store: SessionStore
    private lateinit var repo: FamilyRepositoryImpl

    @Before
    fun setUp() = runBlocking {
        server = MockWebServer()
        server.start()
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(ChildApi::class.java)
        val context: Context = ApplicationProvider.getApplicationContext()
        store = SessionStore(context)
        store.clear()
        store.saveSession("test-token", "ABCD", "child-1")
        repo = FamilyRepositoryImpl(api, store)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun heartbeatMaps403QuotaExceeded() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(403)
                .setBody("""{"detail":"quota_exceeded"}""")
                .addHeader("Content-Type", "application/json"),
        )
        try {
            repo.heartbeat(1)
            assertTrue("expected QuotaExceededException", false)
        } catch (_: QuotaExceededException) {
            // expected
        }
    }

    @Test
    fun heartbeatReturnsQuotaWhenOk() = runBlocking {
        server.enqueue(
            MockResponse()
                .setBody(
                    """
                    {
                      "minutes_remaining": 5,
                      "minutes_used": 55,
                      "daily_limit_minutes": 60,
                      "can_watch": true
                    }
                    """.trimIndent(),
                )
                .addHeader("Content-Type", "application/json"),
        )
        val quota = repo.heartbeat(1)
        assertEquals(5, quota.minutesRemaining)
        assertTrue(quota.canWatch)
        val request = server.takeRequest()
        assertEquals("Bearer test-token", request.getHeader("Authorization"))
        assertTrue(request.path!!.endsWith("/api/child/watch/heartbeat"))
    }

    @Test
    fun heartbeatReturnsCanWatchFalseOnLastMinute() = runBlocking {
        server.enqueue(
            MockResponse()
                .setBody(
                    """
                    {
                      "minutes_remaining": 0,
                      "minutes_used": 60,
                      "daily_limit_minutes": 60,
                      "can_watch": false
                    }
                    """.trimIndent(),
                )
                .addHeader("Content-Type", "application/json"),
        )
        val quota = repo.heartbeat(1)
        assertFalse(quota.canWatch)
        assertEquals(0, quota.minutesRemaining)
    }

    @Test
    fun restoreSessionKeepsValidToken() = runBlocking {
        server.enqueue(
            MockResponse()
                .setBody(
                    """
                    {
                      "minutes_remaining": 10,
                      "minutes_used": 0,
                      "daily_limit_minutes": 60,
                      "can_watch": true
                    }
                    """.trimIndent(),
                )
                .addHeader("Content-Type", "application/json"),
        )
        assertTrue(repo.restoreSession())
    }

    @Test
    fun restoreSessionRenewsExpiredTokenWithoutCode() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"detail":"invalid_token"}""")
                .addHeader("Content-Type", "application/json"),
        )
        server.enqueue(
            MockResponse()
                .setBody(
                    """{"token":"new-token","child_id":"child-1","name":"Emma"}""",
                )
                .addHeader("Content-Type", "application/json"),
        )
        assertTrue(repo.restoreSession())
        val sessionReq = server.takeRequest()
        assertTrue(sessionReq.path!!.endsWith("/api/child/quota"))
        val renewReq = server.takeRequest()
        assertTrue(renewReq.path!!.endsWith("/api/child/session"))
    }

    @Test
    fun restoreSessionFalseWhenNothingSaved() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val emptyStore = SessionStore(context)
        emptyStore.clear()
        val emptyRepo = FamilyRepositoryImpl(
            Retrofit.Builder()
                .baseUrl(server.url("/"))
                .addConverterFactory(
                    MoshiConverterFactory.create(
                        Moshi.Builder().add(KotlinJsonAdapterFactory()).build(),
                    ),
                )
                .build()
                .create(ChildApi::class.java),
            emptyStore,
        )
        assertFalse(emptyRepo.restoreSession())
    }

    @Test
    fun leaveClearsChildSessionAndKeepsFamily() = runBlocking {
        store.setLang("en")
        repo.leave()
        assertEquals(null, store.token())
        assertEquals("ABCD", store.familyCode())
        assertEquals(null, store.childId())
        assertEquals("en", store.lang())
        assertFalse(repo.restoreSession())
    }
}
