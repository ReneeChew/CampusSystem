package com.example.campussystem.Data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

data class FeedbackItem(
    val id: String,
    val userId: String,
    val userName: String,
    val userEmail: String,
    val rating: Int,
    val comment: String,
    val createdAt: String,
    val adminReply: String? = null,
    val repliedAt: String? = null
)

data class FeedbackNotification(
    val id: String,
    val userId: String,
    val feedbackId: String,
    val title: String,
    val message: String,
    val createdAt: String,
    val isRead: Boolean = false
)

object FeedbackRepository {
    private const val PREFS_NAME = "campus_feedback_prefs"
    private const val KEY_FEEDBACKS = "feedbacks_json"
    private const val KEY_NOTIFICATIONS = "notifications_json"
    private const val KEY_REPLY_DRAFTS = "reply_drafts_json"

    private var context: Context? = null
    private val accounts = RegisteredAccountRepository
    private val feedbacks = mutableListOf<FeedbackItem>()
    private val notifications = mutableListOf<FeedbackNotification>()
    private val replyDrafts = mutableMapOf<String, String>()
    private var initialized = false

    fun initialize(appContext: Context) {
        context = appContext.applicationContext
        loadFromPrefs()
    }

    private fun loadFromPrefs() {
        if (initialized) return
        val ctx = context ?: return
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val feedbackJson = prefs.getString(KEY_FEEDBACKS, null)
        val noticeJson = prefs.getString(KEY_NOTIFICATIONS, null)
        val draftJson = prefs.getString(KEY_REPLY_DRAFTS, null)

        feedbacks.clear()
        if (!feedbackJson.isNullOrBlank()) {
            runCatching {
                val array = JSONArray(feedbackJson)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    feedbacks.add(parseFeedbackItem(obj))
                }
            }
        }

        notifications.clear()
        if (!noticeJson.isNullOrBlank()) {
            runCatching {
                val array = JSONArray(noticeJson)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    notifications.add(parseNotificationItem(obj))
                }
            }
        }

        replyDrafts.clear()
        if (!draftJson.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(draftJson)
                obj.keys().forEach { id -> replyDrafts[id] = obj.optString(id) }
            }
        }
        initialized = true
    }

    private fun saveToPrefs() {
        val ctx = context ?: return
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val feedbackArray = JSONArray()
        feedbacks.forEach { item ->
            val obj = JSONObject()
                .put("id", item.id)
                .put("userId", item.userId)
                .put("userName", item.userName)
                .put("userEmail", item.userEmail)
                .put("rating", item.rating)
                .put("comment", item.comment)
                .put("createdAt", item.createdAt)
                .put("adminReply", item.adminReply ?: JSONObject.NULL)
                .put("repliedAt", item.repliedAt ?: JSONObject.NULL)
            feedbackArray.put(obj)
        }

        val noticeArray = JSONArray()
        notifications.forEach { notice ->
            val obj = JSONObject()
                .put("id", notice.id)
                .put("userId", notice.userId)
                .put("feedbackId", notice.feedbackId)
                .put("title", notice.title)
                .put("message", notice.message)
                .put("createdAt", notice.createdAt)
                .put("isRead", notice.isRead)
            noticeArray.put(obj)
        }

        val draftsObject = JSONObject()
        replyDrafts.forEach { (id, draft) -> draftsObject.put(id, draft) }

        prefs.edit()
            .putString(KEY_FEEDBACKS, feedbackArray.toString())
            .putString(KEY_NOTIFICATIONS, noticeArray.toString())
            .putString(KEY_REPLY_DRAFTS, draftsObject.toString())
            .apply()
    }

    fun getReplyDraft(feedbackId: String): String {
        loadFromPrefs()
        return synchronized(replyDrafts) { replyDrafts[feedbackId].orEmpty() }
    }

    fun saveReplyDraft(feedbackId: String, draft: String) {
        loadFromPrefs()
        synchronized(replyDrafts) {
            if (draft.isBlank()) replyDrafts.remove(feedbackId)
            else replyDrafts[feedbackId] = draft
            saveToPrefs()
        }
    }

    suspend fun syncFromSupabase() = withContext(Dispatchers.IO) {
        if (!accounts.isSignedIn()) return@withContext
        runCatching {
            val response = accounts.rpc("list_user_feedbacks", accounts.tokenBody())
            val array = JSONArray(response)
            val list = (0 until array.length()).map { parseFeedbackItem(array.getJSONObject(it)) }
            synchronized(feedbacks) {
                feedbacks.clear()
                feedbacks.addAll(list)
            }
            saveToPrefs()
        }

        runCatching {
            val response = accounts.rpc("list_feedback_notifications", accounts.tokenBody())
            val array = JSONArray(response)
            val list = (0 until array.length()).map { parseNotificationItem(array.getJSONObject(it)) }
            synchronized(notifications) {
                notifications.clear()
                notifications.addAll(list)
            }
            saveToPrefs()
        }
    }

    fun getAllFeedbacks(): List<FeedbackItem> {
        loadFromPrefs()
        return synchronized(feedbacks) { feedbacks.toList() }
    }

    fun getUserFeedbacks(userId: String): List<FeedbackItem> {
        loadFromPrefs()
        return synchronized(feedbacks) { feedbacks.filter { it.userId == userId } }
    }

    suspend fun addFeedbackAsync(
        userId: String,
        userName: String,
        userEmail: String,
        rating: Int,
        comment: String
    ): FeedbackItem = withContext(Dispatchers.IO) {
        loadFromPrefs()
        if (accounts.isSignedIn()) {
            val args = accounts.tokenBody()
                .put("p_rating", rating)
                .put("p_comment", comment.trim())
            val res = accounts.rpc("submit_user_feedback", args)
            val item = parseFeedbackItem(JSONObject(res))
            synchronized(feedbacks) {
                feedbacks.removeAll { it.id == item.id }
                feedbacks.add(0, item)
            }
            saveToPrefs()
            return@withContext item
        } else {
            val item = FeedbackItem(
                id = UUID.randomUUID().toString(),
                userId = userId,
                userName = userName.ifBlank { "Student" },
                userEmail = userEmail,
                rating = rating,
                comment = comment.trim(),
                createdAt = getCurrentTimestamp()
            )
            synchronized(feedbacks) {
                feedbacks.add(0, item)
            }
            saveToPrefs()
            return@withContext item
        }
    }

    fun addFeedback(userId: String, userName: String, userEmail: String, rating: Int, comment: String): FeedbackItem {
        loadFromPrefs()
        val item = FeedbackItem(
            id = UUID.randomUUID().toString(),
            userId = userId,
            userName = userName.ifBlank { "Student" },
            userEmail = userEmail,
            rating = rating,
            comment = comment.trim(),
            createdAt = getCurrentTimestamp()
        )
        synchronized(feedbacks) {
            feedbacks.add(0, item)
        }
        saveToPrefs()
        return item
    }

    suspend fun updateFeedbackAsync(id: String, rating: Int, comment: String): Boolean = withContext(Dispatchers.IO) {
        loadFromPrefs()
        if (accounts.isSignedIn()) {
            val args = accounts.tokenBody()
                .put("p_feedback_id", id)
                .put("p_rating", rating)
                .put("p_comment", comment.trim())
            runCatching {
                val res = accounts.rpc("update_user_feedback", args)
                val item = parseFeedbackItem(JSONObject(res))
                synchronized(feedbacks) {
                    val idx = feedbacks.indexOfFirst { it.id == id }
                    if (idx != -1) feedbacks[idx] = item else feedbacks.add(0, item)
                }
                saveToPrefs()
                true
            }.getOrDefault(false)
        } else {
            updateFeedback(id, rating, comment)
        }
    }

    fun updateFeedback(id: String, rating: Int, comment: String): Boolean {
        loadFromPrefs()
        synchronized(feedbacks) {
            val index = feedbacks.indexOfFirst { it.id == id }
            if (index != -1) {
                val old = feedbacks[index]
                feedbacks[index] = old.copy(rating = rating, comment = comment.trim())
                saveToPrefs()
                return true
            }
        }
        return false
    }

    suspend fun deleteFeedbackAsync(id: String): Boolean = withContext(Dispatchers.IO) {
        loadFromPrefs()
        if (accounts.isSignedIn()) {
            val args = accounts.tokenBody().put("p_feedback_id", id)
            runCatching {
                accounts.rpc("delete_user_feedback", args)
                synchronized(feedbacks) {
                    feedbacks.removeIf { it.id == id }
                }
                saveToPrefs()
                true
            }.getOrDefault(false)
        } else {
            deleteFeedback(id)
        }
    }

    fun deleteFeedback(id: String): Boolean {
        loadFromPrefs()
        synchronized(feedbacks) {
            val removed = feedbacks.removeIf { it.id == id }
            if (removed) {
                saveToPrefs()
            }
            return removed
        }
    }

    suspend fun replyToFeedbackAsync(feedbackId: String, reply: String): FeedbackItem? = withContext(Dispatchers.IO) {
        loadFromPrefs()
        if (accounts.isSignedIn()) {
            val args = accounts.tokenBody()
                .put("p_feedback_id", feedbackId)
                .put("p_reply", reply.trim())
            runCatching {
                val res = accounts.rpc("reply_to_user_feedback", args)
                val updated = parseFeedbackItem(JSONObject(res))
                synchronized(feedbacks) {
                    val idx = feedbacks.indexOfFirst { it.id == feedbackId }
                    if (idx != -1) feedbacks[idx] = updated
                }
                saveToPrefs()
                updated
            }.getOrNull()
        } else {
            replyToFeedback(feedbackId, reply)
        }
    }

    fun replyToFeedback(feedbackId: String, reply: String): FeedbackItem? {
        loadFromPrefs()
        synchronized(feedbacks) {
            val index = feedbacks.indexOfFirst { it.id == feedbackId }
            if (index != -1) {
                val old = feedbacks[index]
                val timestamp = getCurrentTimestamp()
                val updated = old.copy(
                    adminReply = reply.trim(),
                    repliedAt = timestamp
                )
                feedbacks[index] = updated

                val notice = FeedbackNotification(
                    id = UUID.randomUUID().toString(),
                    userId = old.userId,
                    feedbackId = old.id,
                    title = "Admin Replied to Your Feedback",
                    message = "Admin reply: ${reply.trim()}",
                    createdAt = timestamp,
                    isRead = false
                )
                synchronized(notifications) {
                    notifications.add(0, notice)
                }

                saveToPrefs()
                return updated
            }
        }
        return null
    }

    fun getUserNotifications(userId: String): List<FeedbackNotification> {
        loadFromPrefs()
        return synchronized(notifications) { notifications.filter { it.userId == userId } }
    }

    suspend fun markNotificationReadAsync(id: String) = withContext(Dispatchers.IO) {
        loadFromPrefs()
        if (accounts.isSignedIn()) {
            runCatching {
                accounts.rpc("mark_feedback_notification_read", accounts.tokenBody().put("p_id", id))
            }
        }
        markNotificationRead(id)
    }

    fun markNotificationRead(id: String) {
        loadFromPrefs()
        synchronized(notifications) {
            val index = notifications.indexOfFirst { it.id == id }
            if (index != -1) {
                notifications[index] = notifications[index].copy(isRead = true)
                saveToPrefs()
            }
        }
    }

    private fun parseFeedbackItem(obj: JSONObject): FeedbackItem {
        val reply = if (obj.has("admin_reply") && !obj.isNull("admin_reply")) obj.optString("admin_reply")
                    else if (obj.has("adminReply") && !obj.isNull("adminReply")) obj.optString("adminReply")
                    else null

        val repliedAt = if (obj.has("replied_at") && !obj.isNull("replied_at")) obj.optString("replied_at")
                        else if (obj.has("repliedAt") && !obj.isNull("repliedAt")) obj.optString("repliedAt")
                        else null

        return FeedbackItem(
            id = obj.getString("id"),
            userId = obj.optString("user_id").ifBlank { obj.optString("userId") },
            userName = obj.optString("user_name").ifBlank { obj.optString("userName", "Student") },
            userEmail = obj.optString("user_email").ifBlank { obj.optString("userEmail", "") },
            rating = obj.getInt("rating"),
            comment = obj.getString("comment"),
            createdAt = obj.optString("created_at").ifBlank { obj.optString("createdAt", getCurrentTimestamp()) },
            adminReply = reply?.takeIf { it.isNotBlank() && it != "null" },
            repliedAt = repliedAt?.takeIf { it.isNotBlank() && it != "null" }
        )
    }

    private fun parseNotificationItem(obj: JSONObject): FeedbackNotification {
        return FeedbackNotification(
            id = obj.getString("id"),
            userId = obj.optString("user_id").ifBlank { obj.optString("userId") },
            feedbackId = obj.optString("feedback_id").ifBlank { obj.optString("feedbackId") },
            title = obj.getString("title"),
            message = obj.getString("message"),
            createdAt = obj.optString("created_at").ifBlank { obj.optString("createdAt", getCurrentTimestamp()) },
            isRead = obj.optBoolean("is_read", obj.optBoolean("isRead", false))
        )
    }

    private fun getCurrentTimestamp(): String {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    }
}
