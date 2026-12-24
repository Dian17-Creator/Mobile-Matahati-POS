package id.my.matahati.pos.model

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Memastikan model Kotlin cocok dengan JSON api/pos/kitchen-orders dari backend. */
class KitchenOrderModelsTest {

    private val gson = Gson()

    // Diambil dari respons asli backend (GET api/pos/kitchen-orders?nid_outlet=1).
    private val listJson = """
        {
          "success": true,
          "message": "Pesanan dapur berhasil diambil",
          "data": {
            "server_time": "2026-12-09 11:23:27",
            "ctransaction_category": "ONLINE",
            "active": [
              {
                "nid": 4085,
                "ctransaction_category": "ONLINE",
                "cnotransaction": "KITCHEN-SAMPLE-1",
                "cordertype": "DINE_IN",
                "ctable": "7",
                "cname_customer": null,
                "nqueue": null,
                "cnote": "KAK CHELSE - DEPAN BAR 7",
                "cstatus": "PAID",
                "dtransaction": "2026-12-09 11:11:27",
                "dpayment_date": "2026-12-09 11:12:27",
                "dcompleted_at": null,
                "nitem_count": 3,
                "nserved_count": 2,
                "items": [
                  { "nid": 12584, "nid_product": 39, "nid_category": 18, "ccategory_name": "CATRIDGE",
                    "cname": "BAKMIE GORENG MATA HATI", "nqty": 2,
                    "cnote": "TIDAK PEDAS", "fserved": true, "dserved_at": "2026-12-09 11:23:27", "nid_served_by": 1 },
                  { "nid": 12585, "nid_product": 40, "nid_category": 45, "ccategory_name": "CATRIDGE",
                    "cname": "GALAXY ORANGE", "nqty": 1,
                    "cnote": null, "fserved": false, "dserved_at": null, "nid_served_by": null }
                ]
              }
            ],
            "completed": []
          }
        }
    """.trimIndent()

    @Test
    fun parsesKitchenOrdersResponse() {
        val type = object : TypeToken<BaseResponse<KitchenOrdersData>>() {}.type
        val response: BaseResponse<KitchenOrdersData> = gson.fromJson(listJson, type)

        assertTrue(response.success)
        val data = response.data!!
        assertEquals("2026-12-09 11:23:27", data.serverTime)
        assertEquals(1, data.active.size)
        assertTrue(data.completed.isEmpty())

        val order = data.active.first()
        assertEquals(4085L, order.id)
        assertEquals("ONLINE", order.transactionCategory)
        assertEquals("7", order.tableName)
        assertEquals("KAK CHELSE - DEPAN BAR 7", order.orderNote)
        assertEquals(3, order.itemCount)
        assertEquals(2, order.servedCount)
        assertEquals("2026-12-09 11:12:27", order.startedAt)
        assertFalse(order.canReopen)

        val (served, notServed) = order.items
        assertEquals(12584L, served.id)
        assertEquals(2, served.quantity)
        assertEquals("TIDAK PEDAS", served.note)
        assertTrue(served.isServed)
        assertEquals(1L, served.servedBy)
        assertFalse(notServed.isServed)
        assertNull(notServed.note)
        assertNull(notServed.servedBy)

        assertEquals(18L, served.categoryId)
        assertEquals("CATRIDGE", served.categoryLabel)
        // Id kategori berbeda tapi nama sama (data asli) -> satu kelompok filter.
        assertEquals(served.categoryKey, notServed.categoryKey)
    }

    @Test
    fun categoryKeyGroupsByNameAndFallsBackToLainnya() {
        val minumanA = KitchenOrderItem(categoryId = 1, categoryName = "Minuman")
        val minumanB = KitchenOrderItem(categoryId = 2, categoryName = " MINUMAN ")
        val noCategory = KitchenOrderItem(categoryId = null, categoryName = null)

        assertEquals(minumanA.categoryKey, minumanB.categoryKey)
        assertEquals("Minuman", minumanA.categoryLabel)
        assertEquals(KitchenOrderItem.UNCATEGORIZED_KEY, noCategory.categoryKey)
        assertEquals("Lainnya", noCategory.categoryLabel)
    }

    @Test
    fun startedAtFallsBackToTransactionDate() {
        val order = KitchenOrder(transactionDate = "2026-12-09 10:00:00", paymentDate = null)
        assertEquals("2026-12-09 10:00:00", order.startedAt)
    }

    @Test
    fun parsesCheckResponse() {
        val json = """
            { "success": true, "message": "Semua item tersaji, pesanan selesai.",
              "data": { "fcompleted": true, "order": { "nid": 7, "cstatus": "COMPLETED",
                "dcompleted_at": "2026-12-09 11:30:00", "items": [] } } }
        """.trimIndent()
        val type = object : TypeToken<BaseResponse<KitchenItemCheckData>>() {}.type
        val response: BaseResponse<KitchenItemCheckData> = gson.fromJson(json, type)

        assertTrue(response.data!!.isCompleted)
        assertEquals("COMPLETED", response.data!!.order!!.status)
        assertTrue(response.data!!.order!!.canReopen)
    }

    @Test
    fun checkRequestUsesBackendFieldNames() {
        val json = gson.toJson(KitchenItemCheckRequest(isServed = true, transactionCategory = "OFFLINE"))
        assertEquals("""{"fserved":true,"ctransaction_category":"OFFLINE"}""", json)
    }

    @Test
    fun checkRequestSendsServedQuantityForPartialServing() {
        val json = gson.toJson(
            KitchenItemCheckRequest(isServed = false, transactionCategory = "OFFLINE", servedQuantity = 1)
        )
        assertEquals("""{"fserved":false,"ctransaction_category":"OFFLINE","nqty_served":1}""", json)
    }

    @Test
    fun itemReadsSentAndServedQuantity() {
        val item = gson.fromJson(
            """{"nid":1,"cname":"Kopi","nqty":1,"nqty_sent":2,"nqty_served":1,"fserved":false}""",
            KitchenOrderItem::class.java
        )
        assertEquals(2, item.sentQuantity)
        assertEquals(1, item.servedQuantity)
    }

    @Test
    fun elapsedTimeBetweenServerDatesIsExact() {
        val paid = parseServerDateTimeMillis("2026-12-09 11:12:27")!!
        val now = parseServerDateTimeMillis("2026-12-09 11:23:27")!!
        assertEquals(11 * 60 * 1000L, now - paid)
        assertNull(parseServerDateTimeMillis(null))
        assertNull(parseServerDateTimeMillis("bukan tanggal"))
    }
}
