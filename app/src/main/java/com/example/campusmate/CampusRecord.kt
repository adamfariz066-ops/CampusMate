package com.example.campusmate

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** [apiName] must match the values allowed by the PHP API and the MySQL table. */
enum class Category(val apiName: String, @StringRes val label: Int, @DrawableRes val icon: Int) {
    STUDY("Study Spaces", R.string.category_study, R.drawable.ic_marker_study),
    FACILITY("Campus Facilities", R.string.category_facility, R.drawable.ic_marker_facility),
    ISSUE("Campus Issues", R.string.category_issue, R.drawable.ic_marker_issue);

    companion object {
        fun fromApi(name: String) = entries.first { it.apiName == name }
    }
}

enum class Status(val apiName: String, @StringRes val label: Int) {
    NEW("New", R.string.status_new),
    VERIFIED("Verified", R.string.status_verified),
    RESOLVED("Resolved", R.string.status_resolved);

    companion object {
        fun fromApi(name: String) = entries.first { it.apiName == name }
    }
}

data class CampusRecord(
    val id: Int,
    val title: String,
    val description: String,
    val category: Category,
    val status: Status,
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val createdAt: Date,
    val createdBy: String,
    val isOwner: Boolean,
    val canUpdateStatus: Boolean,
) {
    companion object {
        fun fromJson(json: JSONObject) = CampusRecord(
            id = json.getInt("record_id"),
            title = json.getString("title"),
            description = json.getString("description"),
            category = Category.fromApi(json.getString("category")),
            status = Status.fromApi(json.getString("status")),
            locationName = json.getString("location_name"),
            latitude = json.getDouble("latitude"),
            longitude = json.getDouble("longitude"),
            createdAt = parseServerTime(json.getString("timestamp")),
            createdBy = json.getString("created_by"),
            isOwner = json.getBoolean("is_owner"),
            canUpdateStatus = json.getBoolean("can_update_status"),
        )

        /** The server sends UTC, for example 2026-11-10T04:30:00Z. */
        fun parseServerTime(text: String): Date =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                .apply { timeZone = TimeZone.getTimeZone("UTC") }
                .parse(text)!!
    }
}

data class UserProfile(val displayName: String, val email: String, val isAdmin: Boolean)

/** What the user typed in the add/edit form. */
data class RecordInput(
    val category: Category?,
    val title: String,
    val description: String,
    val locationName: String,
    val latitude: Double?,
    val longitude: Double?,
) {
    /** Returns the names of the fields that are missing. The server checks everything again. */
    fun missingFields(): Set<String> = buildSet {
        if (category == null) add("category")
        if (title.isBlank()) add("title")
        if (description.isBlank()) add("description")
        if (locationName.isBlank()) add("location_name")
        if (latitude == null || longitude == null) add("latitude")
    }

    fun toJson(): JSONObject = JSONObject()
        .put("category", category?.apiName)
        .put("title", title.trim())
        .put("description", description.trim())
        .put("location_name", locationName.trim())
        .put("latitude", latitude)
        .put("longitude", longitude)
}
