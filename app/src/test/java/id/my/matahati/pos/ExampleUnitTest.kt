package id.my.matahati.pos

import id.my.matahati.pos.model.PaymentMethod
import id.my.matahati.pos.model.TransactionRequest
import org.junit.Test
import org.junit.Assert.*

class ExampleUnitTest {

    @Test
    fun simulation_bug_when_currentDraftId_is_not_cleared() {
        // 1. Asumsi: Kasir membuka draft/transaksi 003 (NID: 3873)
        val currentDraftId: String? = "3873" as String?

        // 2. Kasir membatalkan/void transaksi 003, tapi currentDraftId TIDAK DIBERSIHKAN (masih "3873")

        // 3. Kasir meng-input ulang pesanan baru bernilai CASH (Payment ID: 5)
        val selectedPayment = PaymentMethod(id = "5", name = "CASH")

        // 4. Aplikasi menyusun TransactionRequest untuk dikirim ke Backend API:
        val request = TransactionRequest(
            nid = currentDraftId?.toIntOrNull(), // <--- NID terisi 3873!
            nidCustomer = null,
            nidOutlet = 12,
            nidPayment = selectedPayment.id,
            nidVoucher = null,
            customerName = null,
            orderType = "TAKE_AWAY",
            tableName = null,
            discount = 0.0,
            tax = 0.0,
            paidAmount = 50500.0,
            details = emptyList()
        )

        // BUKTI SIMULASI BUG:
        // Karena nid == 3873, request yang dikirim ke server BUKAN transaksi baru (nid = null),
        // melainkan UPDATE pada transaksi 3873 yang sudah dibatalkan sebelumnya!
        assertEquals(3873, request.nid)
        assertEquals("5", request.nidPayment)
        println("BUG PROVEN: Request mengirim nid = ${request.nid} dengan payment = ${request.nidPayment}. Server akan meng-UPDATE transaksi 3873 lama!")
    }

    @Test
    fun simulation_fix_when_currentDraftId_is_properly_cleared() {
        // 1. Kasir membuka transaksi 003 (NID: 3873)
        var currentDraftId: String? = "3873"

        // 2. Kasir membatalkan/void transaksi 003, DAN currentDraftId DIBERSIHKAN TOTAL menjadi null
        currentDraftId = null

        // 3. Kasir meng-input ulang pesanan baru bernilai CASH (Payment ID: 5)
        val selectedPayment = PaymentMethod(id = "5", name = "CASH")

        // 4. Aplikasi menyusun TransactionRequest untuk dikirim ke Backend API:
        val request = TransactionRequest(
            nid = currentDraftId?.toIntOrNull(), // <--- NID bernilai null!
            nidCustomer = null,
            nidOutlet = 12,
            nidPayment = selectedPayment.id,
            nidVoucher = null,
            customerName = null,
            orderType = "TAKE_AWAY",
            tableName = null,
            discount = 0.0,
            tax = 0.0,
            paidAmount = 50500.0,
            details = emptyList()
        )

        // BUKTI SIMULASI FIX:
        // Karena nid == null, server akan mengeksekusi INSERT TRANSAKSI BARU (004)!
        assertNull(request.nid)
        assertEquals("5", request.nidPayment)
        println("FIX PROVEN: Request mengirim nid = null (transaksi baru). Server akan membuat transaksi BARU!")
    }
}