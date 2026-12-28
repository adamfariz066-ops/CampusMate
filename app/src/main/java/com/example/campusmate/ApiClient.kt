package com.example.campusmate

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** [message] can be shown to the user. [fields] holds one message per invalid form field. */
class ApiException(message: String, val fields: Map<String, String> = emptyMap()) : Exception(message)

/** Talks to the PHP API. Every request carries the Firebase ID token of the signed-in user. */
object ApiClient {
    private const val NO_CONNECTION = "Check your connection and try again."
    private const val SIGN_IN_AGAIN = "Please sign in again."

    private val http = OkHttpClient()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun profile(): UserProfile = parseProfile(request("GET", url("users/me.php")))

    suspend fun updateName(name: String): UserProfile =
        parseProfile(request("PATCH", url("users/me.php"), JSONObject().put("display_name", name)))

    suspend fun records(category: Category? = null, status: Status? = null, mine: Boolean = false): List<CampusRecord> {
        val url = url("records/list.php").newBuilder().apply {
            category?.let { addQueryParameter("category", it.apiName) }
            status?.let { addQueryParameter("status", it.apiName) }
            if (mine) addQueryParameter("mine", "1")
        }.build()
        val records = request("GET", url).getJSONArray("records")
        return List(records.length()) { CampusRecord.fromJson(records.getJSONObject(it)) }
    }

    suspend fun record(id: Int): CampusRecord = parseRecord(request("GET", recordUrl("records/detail.php", id)))

    suspend fun create(input: RecordInput): CampusRecord =
        parseRecord(request("POST", url("records/create.php"), input.toJson()))

    suspend fun update(id: Int, input: RecordInput): CampusRecord =
        parseRecord(request("PATCH", recordUrl("records/manage.php", id), input.toJson()))

    suspend fun delete(id: Int) {
        request("DELETE", recordUrl("records/manage.php", id))
    }

    suspend fun updateStatus(id: Int, status: Status): CampusRecord = parseRecord(
        request("POST", url("records/update-status.php"), JSONObject().put("record_id", id).put("status", status.apiName))
    )

    private fun url(path: String): HttpUrl = (BuildConfig.API_URL + path).toHttpUrl()

    private fun recordUrl(path: String, id: Int): HttpUrl =
        url(path).newBuilder().addQueryParameter("id", id.toString()).build()

    private fun parseRecord(json: JSONObject) = CampusRecord.fromJson(json.getJSONObject("record"))

    private fun parseProfile(json: JSONObject) = json.getJSONObject("user").let {
        UserProfile(it.getString("display_name"), it.getString("email"), it.getString("role") == "admin")
    }

    private suspend fun request(method: String, url: HttpUrl, body: JSONObject? = null): JSONObject {
        val user = FirebaseAuth.getInstance().currentUser ?: throw ApiException(SIGN_IN_AGAIN)
        val token = try {
            user.getIdToken(false).await().token
        } catch (e: FirebaseNetworkException) {
            throw ApiException(NO_CONNECTION)
        } catch (e: FirebaseAuthException) {
            throw ApiException(SIGN_IN_AGAIN)
        }

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .method(method, body?.toString()?.toRequestBody(jsonType))
            .build()

        return withContext(Dispatchers.IO) {
            val (successful, text) = try {
                http.newCall(request).execute().use { it.isSuccessful to it.body?.string().orEmpty() }
            } catch (e: IOException) {
                throw ApiException(NO_CONNECTION)
            }
            val json = try {
                JSONObject(text)
            } catch (e: JSONException) {
                throw ApiException("The server sent an unexpected reply. Please try again.")
            }
            if (!successful) {
                val fields = json.optJSONObject("fields")
                throw ApiException(
                    json.optString("error", "Something went wrong. Please try again."),
                    fields?.keys()?.asSequence()?.associateWith { fields.getString(it) }.orEmpty(),
                )
            }
            json
        }
    }
}
