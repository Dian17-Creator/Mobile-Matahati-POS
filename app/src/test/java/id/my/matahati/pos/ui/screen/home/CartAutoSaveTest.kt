package id.my.matahati.pos.ui.screen.home

import id.my.matahati.pos.model.CartItem
import id.my.matahati.pos.model.Product
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CartAutoSaveTest {

    private val item = CartItem(
        product = Product(id = "7", name = "Es Teh", price = 5000.0, categoryId = "2", stock = 3),
        quantity = 2,
        note = "tanpa gula",
        sentQuantity = 1,
        isTakeAway = true
    )

    private val snapshot = CartSnapshot(
        outletId = "1", items = listOf(item), orderType = "DINE IN", tableName = "A1", visitorCount = 2,
        orderNote = "cepat", orderRemark = "", customer = null, voucher = null, manualDiscount = "1000",
        isTaxExempt = false, shippingCost = 0.0, shippingCourier = "", draftId = "15",
        draftDpAmount = null, draftPaymentId = null, draftPaymentDualId = null
    )

    @Test
    fun `keranjang kembali utuh setelah disimpan`() {
        assertEquals(snapshot, CartAutoSave.decode(CartAutoSave.encode(snapshot)))
    }

    @Test
    fun `data kosong atau rusak diabaikan`() {
        assertNull(CartAutoSave.decode(null))
        assertNull(CartAutoSave.decode("{rusak"))
        assertNull(CartAutoSave.decode("{}"))
    }
}
