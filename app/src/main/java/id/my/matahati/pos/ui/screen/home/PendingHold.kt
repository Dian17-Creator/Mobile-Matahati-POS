package id.my.matahati.pos.ui.screen.home

import id.my.matahati.pos.model.CartItem
import id.my.matahati.pos.model.TransactionModel
import id.my.matahati.pos.model.TransactionRequest

/**
 * Kiriman "gantung pesanan" yang hasilnya tidak diketahui (koneksi putus, timeout, atau error server):
 * draftnya bisa saja sudah tersimpan. Dipakai untuk mencari draft itu sebelum menyimpan lagi,
 * agar pesanan yang sama tidak tercatat dua kali.
 *
 * @param knownDraftIds draft yang sudah ada sebelum percobaan pertama; tidak mungkin berasal dari kiriman ini.
 * @param attempts semua isi yang pernah dicoba kirim dan gagal.
 */
data class PendingHold(
    val knownDraftIds: Set<String>,
    val attempts: List<TransactionRequest>
) {
    /** Draft di server yang kemungkinan besar berasal dari salah satu percobaan yang gagal. */
    fun findMatches(drafts: List<TransactionModel>): List<TransactionModel> =
        drafts.filter { draft ->
            draft.status.trim().equals("DRAFT", ignoreCase = true) &&
                draft.id !in knownDraftIds &&
                attempts.any { it.hasSameContentAs(draft) }
        }

    private fun TransactionRequest.hasSameContentAs(draft: TransactionModel): Boolean {
        val sameCustomer = when {
            draft.nidCustomer != null -> draft.nidCustomer == nidCustomer
            // Server tidak mengirim ID pelanggan: cocokkan lewat nama.
            nidCustomer != null -> draft.customerName?.trim().equals(customerName?.trim(), ignoreCase = true)
            else -> true
        }
        if (!sameCustomer || draft.tableName.orEmpty().trim() != tableName.orEmpty().trim()) return false

        val sent = quantityPerItem(details.map { Triple(it.productId, it.note, it.quantity) })
        val stored = quantityPerItem(draft.details.orEmpty().map { Triple(it.productId, it.note, it.quantity) })
        return sent == stored
    }

    /** Jumlah per (produk, catatan), tanpa penanda kirim dapur dan tanpa melihat urutan baris. */
    private fun quantityPerItem(lines: List<Triple<String, String?, Int>>): Map<Pair<String, String>, Int> =
        lines.groupBy { (productId, note, _) -> productId to CartItem.parseNoteAndSentQty(note).first }
            .mapValues { (_, sameItem) -> sameItem.sumOf { it.third } }
}
