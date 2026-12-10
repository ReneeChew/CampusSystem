package com.example.campussystem.Data

import android.annotation.SuppressLint
import android.content.Context
import android.util.Base64
import com.example.campussystem.BuildConfig
import com.example.campussystem.Model.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONTokener
import java.net.HttpURLConnection
import java.net.URL

// This singleton stores only applicationContext, which lives as long as the process.
@SuppressLint("StaticFieldLeak")
object RegisteredAccountRepository {
    private const val SESSION_KEY = "registered_account_session"
    private lateinit var context: Context
    private var token: String? = null
    private var id: String? = null
    private var email: String = ""
    private var isDemo: Boolean = false
    private var isAdmin: Boolean = false

    fun initialize(appContext: Context) {
        context = appContext.applicationContext
        val saved = DemoPasswordStore.get(context, SESSION_KEY) ?: return
        runCatching {
            val session = JSONObject(saved)
            token = session.getString("token")
            id = session.getString("id")
            email = session.getString("email")
        }.onFailure { clearLocalSession() }
    }

    fun currentId(): String? = id
    fun currentEmail(): String = email
    fun isDemo(): Boolean = isDemo
    fun isAdmin(): Boolean = isAdmin
    fun isSignedIn(): Boolean = token != null && id != null

    suspend fun demoEmail(admin: Boolean): String {
        val result = rpc("get_demo_login_email", JSONObject().put("p_is_admin", admin))
        return JSONTokener(result).nextValue() as? String
            ?: error("Demo account is not ready in the database.")
    }

    suspend fun register(name: String, email: String, password: String) {
        val result = rpc("register_account", JSONObject()
            .put("p_full_name", name.trim())
            .put("p_email", email.trim().lowercase())
            .put("p_password", password))
        adoptSession(result, email)
    }

    suspend fun signIn(email: String, password: String) {
        val result = rpc("login_registered_account", JSONObject()
            .put("p_email", email.trim().lowercase())
            .put("p_password", password))
        adoptSession(result, email)
    }

    suspend fun demoLogin(isAdmin: Boolean) {
        val result = rpc("demo_login_registered_account", JSONObject().put("p_is_admin", isAdmin))
        val account = JSONObject(result)
        account.optString("error").takeIf { it.isNotBlank() }?.let { error(it) }
        token = account.getString("token")
        id = account.getString("id")
        email = account.getString("email").trim().lowercase()
        isDemo = true
        this.isAdmin = account.optBoolean("is_admin", isAdmin)
        DemoPasswordStore.save(context, SESSION_KEY, JSONObject()
            .put("token", token)
            .put("id", id)
            .put("email", email).toString())
    }

    private fun adoptSession(result: String, accountEmail: String) {
        val account = JSONObject(result)
        account.optString("error").takeIf { it.isNotBlank() }?.let { error(it) }
        token = account.getString("token")
        id = account.getString("id")
        this.email = accountEmail.trim().lowercase()
        isDemo = false
        isAdmin = false
        DemoPasswordStore.save(context, SESSION_KEY, JSONObject()
            .put("token", token)
            .put("id", id)
            .put("email", this.email).toString())
    }

    suspend fun getProfile(): Profile {
        val result = JSONObject(rpc("get_registered_profile", tokenBody()))
        email = result.getString("email")
        isDemo = result.optBoolean("is_demo")
        isAdmin = result.optBoolean("is_admin")
        persistSession()
        return Profile(
            id = result.getString("id"),
            fullName = result.getString("full_name"),
            avatarPath = if (result.optBoolean("has_avatar")) "registered-avatar" else null,
            createdAt = result.getString("created_at"),
            email = email
        )
    }

    suspend fun updateProfile(name: String, newEmail: String) {
        rpc("update_registered_profile", tokenBody()
            .put("p_full_name", name.trim())
            .put("p_email", newEmail.trim().lowercase()))
        email = newEmail.trim().lowercase()
        persistSession()
    }

    suspend fun changePassword(current: String, replacement: String) {
        rpc("change_registered_password", tokenBody()
            .put("p_current_password", current)
            .put("p_new_password", replacement))
    }

    suspend fun uploadAvatar(jpegBytes: ByteArray) {
        rpc("upload_registered_avatar", tokenBody()
            .put("p_jpeg_base64", Base64.encodeToString(jpegBytes, Base64.NO_WRAP)))
    }

    suspend fun downloadAvatar(): ByteArray {
        val result = rpc("download_registered_avatar", tokenBody())
        val encoded = JSONTokener(result).nextValue() as? String ?: return byteArrayOf()
        return Base64.decode(encoded, Base64.DEFAULT)
    }

    suspend fun signOut() {
        runCatching { rpc("logout_registered_account", tokenBody()) }
        clearLocalSession()
    }

    suspend fun deleteAccount() {
        rpc("delete_registered_account", tokenBody())
        clearLocalSession()
    }

    fun clearLocalSession() {
        token = null
        id = null
        email = ""
        isDemo = false
        isAdmin = false
        if (::context.isInitialized) DemoPasswordStore.remove(context, SESSION_KEY)
    }

    internal fun tokenBody(): JSONObject = JSONObject().put(
        "p_token", token ?: error("Please sign in again.")
    )

    private fun persistSession() {
        if (!isSignedIn()) return
        DemoPasswordStore.save(context, SESSION_KEY, JSONObject()
            .put("token", token).put("id", id).put("email", email).toString())
    }

    internal suspend fun rpc(functionName: String, args: JSONObject): String =
        withContext(Dispatchers.IO) {
            val connection = (URL("${BuildConfig.SUPABASE_URL}/rest/v1/rpc/$functionName")
                .openConnection() as HttpURLConnection)
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 30_000
                connection.doOutput = true
                connection.setRequestProperty("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use {
                    it.write(args.toString().toByteArray(Charsets.UTF_8))
                }
                val status = connection.responseCode
                val result = (if (status in 200..299) connection.inputStream
                    else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    val message = runCatching { JSONObject(result).optString("message") }
                        .getOrNull().orEmpty().ifBlank { "HTTP $status" }
                    error(message)
                }
                result
            } finally {
                connection.disconnect()
            }
        }
}
