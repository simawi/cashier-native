package com.moaz.cashier

import com.moaz.cashier.sync.JsonUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** JVM unit tests for the sync JSON writer/parser. */
class JsonUtilTest {

    @Test
    fun obj_buildsEscapedJson() {
        val json = JsonUtil.obj(
            listOf(
                "id" to 7L,
                "name" to "سكر \"خاص\"",
                "priceMinor" to 120_000L,
                "voided" to false,
                "customerId" to null
            )
        )
        assertEquals(
            "{\"id\":7,\"name\":\"سكر \\\"خاص\\\"\",\"priceMinor\":120000," +
                "\"voided\":false,\"customerId\":null}",
            json
        )
    }

    @Test
    fun parse_objectArrayAndScalars() {
        val parsed = JsonUtil.parse(
            "[{\"id\":1,\"name\":\"أرز\",\"priceMinor\":550000,\"voided\":false}," +
                "{\"id\":2,\"name\":\"شاي\",\"priceMinor\":100000,\"voided\":true}]"
        ) as List<*>
        assertEquals(2, parsed.size)
        val first = parsed[0] as Map<*, *>
        assertEquals(1L, first["id"])
        assertEquals("أرز", first["name"])
        assertEquals(550_000L, first["priceMinor"])
        assertEquals(false, first["voided"])
        val second = parsed[1] as Map<*, *>
        assertEquals(true, second["voided"])
    }

    @Test
    fun parse_roundTrip() {
        val original = JsonUtil.obj(
            listOf("id" to 42L, "note" to "سطر\nجديد", "amountMinor" to 99L)
        )
        val parsed = JsonUtil.parse(original) as Map<*, *>
        assertEquals(42L, parsed["id"])
        assertEquals("سطر\nجديد", parsed["note"])
        assertEquals(99L, parsed["amountMinor"])
    }

    @Test
    fun parse_malformedReturnsNull() {
        assertNull(JsonUtil.parse(""))
        assertNull(JsonUtil.parse("{not json"))
        assertNull(JsonUtil.parse("[1,2"))
        assertTrue(JsonUtil.parse("[]") is List<*>)
    }
}
