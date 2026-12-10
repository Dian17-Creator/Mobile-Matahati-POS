package id.my.matahati.pos.model

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoyaltyModelsTest {

    private val gson = Gson()

    private fun discountReward(id: Int, type: String, value: Double, points: Double = 10.0) = LoyaltyRewardDto(
        nid = id,
        name = "Diskon $id",
        type = LoyaltyRewardDto.TYPE_DISCOUNT,
        pointRequired = points,
        discountType = type,
        discountValue = value
    )

    @Test
    fun `diskon nominal dibatasi dasar diskon`() {
        val total = LoyaltyCalculator.discountFor(listOf(discountReward(1, "AMOUNT", 10000.0)), 4000.0)
        assertEquals(4000.0, total, 0.001)
    }

    @Test
    fun `diskon persen dihitung dari dasar setelah voucher`() {
        val total = LoyaltyCalculator.discountFor(listOf(discountReward(1, "PERCENT", 10.0)), 50000.0)
        assertEquals(5000.0, total, 0.001)
    }

    @Test
    fun `beberapa diskon tidak membuat total minus`() {
        val rewards = listOf(
            discountReward(1, "AMOUNT", 8000.0),
            discountReward(2, "AMOUNT", 8000.0)
        )
        assertEquals(10000.0, LoyaltyCalculator.discountFor(rewards, 10000.0), 0.001)
    }

    @Test
    fun `reward produk tidak memberi diskon`() {
        val product = LoyaltyRewardDto(
            nid = 3, name = "Free Es Teh", type = LoyaltyRewardDto.TYPE_PRODUCT,
            pointRequired = 25.0, productId = 9, productQty = 1.0
        )
        assertEquals(0.0, LoyaltyCalculator.discountFor(listOf(product), 100000.0), 0.001)
        assertTrue(product.isProductReward)
        assertEquals(1, product.freeQuantity)
    }

    @Test
    fun `setiap unit tebusan dikirim sendiri dengan catatannya`() {
        val a = discountReward(1, "AMOUNT", 1000.0)
        val b = discountReward(2, "AMOUNT", 1000.0)
        val requests = LoyaltyCalculator.toRequests(
            listOf(RedeemedReward(a, note = "less ice"), RedeemedReward(b), RedeemedReward(a, note = "  "))
        )
        assertEquals(3, requests.size)
        assertEquals(listOf(1, 2, 1), requests.map { it.nidReward })
        assertTrue(requests.all { it.qty == 1 })
        assertEquals("less ice", requests[0].note)
        assertEquals(null, requests[1].note)
        assertEquals(null, requests[2].note)
    }

    @Test
    fun `baris tebusan membawa jumlah unit dan diperluas untuk hitung poin`() {
        val a = discountReward(1, "AMOUNT", 1000.0, points = 20.0)
        val entries = listOf(RedeemedReward(a, units = 2, note = "less ice"), RedeemedReward(discountReward(2, "AMOUNT", 500.0, points = 5.0)))
        assertEquals(3, entries.expanded().size)
        assertEquals(45.0, LoyaltyCalculator.pointsFor(entries.expanded()), 0.001)
        val requests = LoyaltyCalculator.toRequests(entries)
        assertEquals(2, requests.size)
        assertEquals(2, requests[0].qty)
        assertEquals("less ice", requests[0].note)
    }

    @Test
    fun `respons reward dari backend terbaca`() {
        val json = """
            {"success":true,"data":{
              "customer":{"nid":12,"cphone_norm":"62812","has_phone":true},
              "redemption_enabled":true,"balance":536.0,
              "rewards":[
                {"nid":3,"cname":"Free 1 Tahu","ctype":"PRODUCT","npoint_required":25.0,
                 "cdiscount_type":null,"ndiscount_value":null,"nid_product":7,"nproduct_qty":1.0,
                 "product_name":"Tahu","redeemable":true,"reason":null},
                {"nid":4,"cname":"Free Kebab","ctype":"PRODUCT","npoint_required":600.0,
                 "nid_product":8,"nproduct_qty":1.0,"redeemable":false,"reason":"INSUFFICIENT_POINTS"}
              ]}}
        """.trimIndent()

        val response = gson.fromJson(json, LoyaltyRewardsResponse::class.java)
        val data = response.data!!
        assertEquals(536.0, data.balance, 0.001)
        assertEquals(2, data.rewards.size)
        assertTrue(data.rewards[0].redeemable)
        assertFalse(data.rewards[1].redeemable)
        assertEquals("INSUFFICIENT_POINTS", data.rewards[1].reason)
    }

    @Test
    fun `detail transaksi menandai baris reward`() {
        val json = """{"nid":"5","nid_product":"7","cname":"Tahu","nqty":1,"nprice":"0.00","nsubtotal":"0.00","bis_reward":1}"""
        val detail = gson.fromJson(json, TransactionDetailModel::class.java)
        assertTrue(detail.isReward)

        val plain = gson.fromJson("""{"nid":"6","cname":"Es Teh","nqty":1}""", TransactionDetailModel::class.java)
        assertFalse(plain.isReward)
    }

    @Test
    fun `request lama tanpa tebusan tidak mengirim field loyalty`() {
        val request = TransactionRequest(
            nidCustomer = null, nidOutlet = 1, nidPayment = null, nidVoucher = null, customerName = null,
            orderType = "DINE_IN", tableName = null, discount = 0.0, tax = 0.0, paidAmount = 0.0,
            details = emptyList()
        )
        val json = gson.toJson(request)
        assertFalse(json.contains("loyalty"))
    }
}
