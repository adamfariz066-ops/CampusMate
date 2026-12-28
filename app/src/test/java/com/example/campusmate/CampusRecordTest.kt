package com.example.campusmate

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CampusRecordTest {

    private val complete = RecordInput(Category.ISSUE, " Broken light ", "Off for three days.", "Library", 3.0738, 101.5183)

    @Test
    fun `reads a record sent by the API`() {
        val record = CampusRecord.fromJson(
            JSONObject(
                """{"record_id":7,"title":"Broken light","description":"Off","category":"Campus Issues","status":"Verified",
                "location_name":"Library","latitude":3.0738,"longitude":101.5183,"timestamp":"1970-01-02T00:00:00Z",
                "created_by":"Aina","is_owner":true,"can_update_status":false}"""
            )
        )
        assertEquals(7, record.id)
        assertEquals(Category.ISSUE, record.category)
        assertEquals(Status.VERIFIED, record.status)
        assertEquals(86_400_000L, record.createdAt.time)
        assertTrue(record.isOwner)
    }

    @Test
    fun `complete form has no missing fields`() = assertEquals(emptySet<String>(), complete.missingFields())

    @Test
    fun `blank text and missing choices are reported`() {
        val empty = RecordInput(null, " ", "", "\n", 3.0, null)
        assertEquals(setOf("category", "title", "description", "location_name", "latitude"), empty.missingFields())
    }

    @Test
    fun `form is sent with the names the API expects`() {
        val json = complete.toJson()
        assertEquals("Campus Issues", json.getString("category"))
        assertEquals("Broken light", json.getString("title"))
        assertEquals(101.5183, json.getDouble("longitude"), 0.0)
    }
}
