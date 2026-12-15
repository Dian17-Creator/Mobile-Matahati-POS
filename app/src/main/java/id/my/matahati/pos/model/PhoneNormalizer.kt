package id.my.matahati.pos.model

/**
 * Normalisasi nomor HP agar sama dengan aturan server (MposCust::normalizePhone):
 * hanya angka, awalan 0 atau 8 diubah menjadi 62, panjang valid 10-15 digit.
 * Sehingga +6282239191783, 6282239191783, dan 082239191783 dianggap nomor yang sama.
 */
object PhoneNormalizer {

    /** Hanya angka, lalu awalan 0 atau 8 diubah menjadi 62. Tidak memvalidasi panjang (dipakai untuk pencarian parsial). */
    fun canonicalDigits(value: String): String {
        val digits = value.filter { it.isDigit() }
        return when {
            digits.startsWith("62") -> digits
            digits.startsWith("0") -> "62" + digits.drop(1)
            digits.startsWith("8") -> "62$digits"
            else -> digits
        }
    }

    /** Nomor lengkap ternormalisasi, atau null bila kosong / panjangnya tidak valid. */
    fun normalize(phone: String?): String? {
        val canonical = canonicalDigits(phone.orEmpty())
        return if (canonical.length in 10..15) canonical else null
    }

    /** True bila keyword hanya berisi angka dan tanda baca nomor telepon (+, -, spasi, kurung). */
    fun isPhoneQuery(query: String): Boolean {
        val trimmed = query.trim()
        return trimmed.isNotEmpty() &&
            trimmed.any { it.isDigit() } &&
            trimmed.all { it.isDigit() || it in "+-() " }
    }

    /**
     * Cocokkan keyword pencarian dengan nomor tersimpan. Keyword boleh parsial dan boleh diawali 0, 62, atau +62,
     * misalnya "082239" cocok dengan "+6282239191783".
     */
    fun matchesSearch(storedPhone: String, query: String): Boolean {
        if (!isPhoneQuery(query)) return false

        val storedDigits = storedPhone.filter { it.isDigit() }
        if (storedDigits.isEmpty()) return false

        val rawQuery = query.filter { it.isDigit() }
        return storedDigits.contains(rawQuery) ||
            canonicalDigits(storedPhone).contains(canonicalDigits(query))
    }
}
