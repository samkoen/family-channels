package com.familychannels.data

import com.familychannels.data.api.ChildApi
import com.familychannels.data.api.HeartbeatBody
import com.familychannels.data.api.JoinBody
import com.familychannels.data.api.SessionBody
import com.familychannels.domain.error.QuotaExceededException
import com.familychannels.domain.model.Channel
import com.familychannels.domain.model.ChildProfile
import com.familychannels.domain.model.VideoItem
import com.familychannels.domain.model.VideoPage
import com.familychannels.domain.model.WatchQuota
import com.familychannels.domain.repo.FamilyRepository
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

class FamilyRepositoryImpl(
    private val api: ChildApi,
    private val store: SessionStore,
) : FamilyRepository {

    override suspend fun join(familyCode: String): List<ChildProfile> {
        return mapApiErrors {
            val response = api.join(JoinBody(familyCode.trim().uppercase()))
            response.children.map {
                ChildProfile(it.id, it.name, it.avatar_color, it.has_pin)
            }
        }
    }

    override suspend fun createSession(familyCode: String, childId: String, pin: String): String {
        return mapApiErrors {
            val response = api.session(
                SessionBody(
                    familyCode.trim().uppercase(),
                    childId,
                    pin.trim().ifBlank { null },
                ),
            )
            store.saveSession(response.token, familyCode.trim().uppercase(), childId)
            response.token
        }
    }

    override suspend fun leave() {
        store.clearSession()
    }

    override suspend fun listChannels(): List<Channel> {
        return mapApiErrors {
            api.channels(auth()).map {
                Channel(it.id, it.title, it.thumbnail_url, it.youtube_channel_id)
            }
        }
    }

    override suspend fun listVideos(channelId: String, offset: Int): VideoPage {
        return mapApiErrors {
            val page = api.videos(auth(), channelId, offset)
            VideoPage(
                videos = page.videos.map {
                    VideoItem(it.video_id, it.title, it.thumbnail_url)
                },
                hasMore = page.has_more,
                offset = page.offset,
            )
        }
    }

    override suspend fun getQuota(): WatchQuota {
        return mapApiErrors {
            val q = api.quota(auth())
            WatchQuota(
                q.minutes_remaining,
                q.minutes_used,
                q.daily_limit_minutes,
                q.can_watch,
            )
        }
    }

    override suspend fun canPlayVideo(channelId: String, videoId: String): Boolean {
        return mapApiErrors {
            api.canPlay(auth(), channelId, videoId).allowed
        }
    }

    override suspend fun heartbeat(minutes: Int): WatchQuota {
        return mapApiErrors {
            val q = api.heartbeat(auth(), HeartbeatBody(minutes))
            WatchQuota(
                q.minutes_remaining,
                q.minutes_used,
                q.daily_limit_minutes,
                q.can_watch,
            )
        }
    }

    suspend fun restoreSession(): Boolean {
        val code = store.familyCode()
        val childId = store.childId()
        val hasToken = store.token() != null
        if (!hasToken && (code.isNullOrBlank() || childId.isNullOrBlank())) {
            return false
        }
        if (hasToken) {
            val quota = runCatching { getQuota() }
            if (quota.isSuccess) return true
            val reason = quota.exceptionOrNull()?.message.orEmpty()
            if (reason == "network_error" || reason == "timeout_server_waking") {
                return true
            }
        }
        if (!code.isNullOrBlank() && !childId.isNullOrBlank()) {
            return runCatching { createSession(code, childId) }.isSuccess
        }
        return false
    }

    private suspend fun auth(): String {
        val token = store.token() ?: error("missing_token")
        return "Bearer $token"
    }

    private inline fun <T> mapApiErrors(block: () -> T): T {
        try {
            return block()
        } catch (e: SocketTimeoutException) {
            throw IllegalStateException("timeout_server_waking", e)
        } catch (e: java.net.UnknownHostException) {
            throw IllegalStateException("network_error", e)
        } catch (e: java.net.ConnectException) {
            // Render cold start / connection reset while waking.
            throw IllegalStateException("timeout_server_waking", e)
        } catch (e: IOException) {
            val msg = e.message.orEmpty().lowercase()
            if ("timeout" in msg || "failed to connect" in msg) {
                throw IllegalStateException("timeout_server_waking", e)
            }
            throw IllegalStateException("network_error", e)
        } catch (e: HttpException) {
            if (e.code() == 403) {
                val detail = e.response()?.errorBody()?.string().orEmpty()
                if (detail.contains("quota_exceeded")) {
                    throw QuotaExceededException()
                }
                if (detail.contains("invalid_child_pin")) {
                    throw IllegalStateException("invalid_child_pin")
                }
            }
            val msg = when (e.code()) {
                404 -> "family_not_found"
                422 -> "invalid_code"
                else -> "server_error_${e.code()}"
            }
            throw IllegalStateException(msg, e)
        }
    }
}
