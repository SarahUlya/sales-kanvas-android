package com.mhyddnn.mubarokappmobile.core.common

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Helper format khusus layer UI. Logika/penyimpanan tetap memakai angka rupiah mentah (Long)
 * dan tanggal string `YYYY-MM-DD`.
 *
 * Semua formatter immutable & thread-safe (`java.time`), kecuali [NumberFormat] — aman di sini
 * karena hanya dipakai dari main thread (Compose). `java.time` di minSdk 24 butuh core library
 * desugaring (aktif di `app/build.gradle.kts`).
 */
object Formatters {

    private val rupiah: NumberFormat =
        NumberFormat.getCurrencyInstance(Locale("in", "ID")).apply {
            maximumFractionDigits = 0
        }

    /** API mengirim tanggal sebagai string `YYYY-MM-DD`. */
    val apiDate: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    private val displayDate: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("in", "ID"))

    /** 983000 -> "Rp 983.000". Menerima Long agar aman dari pembulatan. */
    fun rupiah(amount: Long): String = rupiah.format(amount)

    /**
     * Memetakan string decimal backend (mis. "150000.00", "150000", null, "") ke nilai Long rupiah mentah secara aman.
     * Mengembalikan 0L jika input null, kosong, atau format tidak valid (bebas dari NumberFormatException).
     */
    fun parseDecimalToLong(raw: String?): Long = runCatching {
        val trimmed = raw.orEmpty().trim()
        if (trimmed.isEmpty()) 0L
        else BigDecimal(trimmed).toLong()
    }.getOrDefault(0L)

    /**
     * Memformat string decimal backend (mis. "150000.00", "150000") langsung ke string Rupiah (mis. "Rp 150.000").
     */
    fun rupiahDecimal(raw: String?): String = rupiah(parseDecimalToLong(raw))

    /** "2026-06-12" -> "12 Jun 2026"; format lain dikembalikan apa adanya (tidak pernah crash). */
    fun displayDate(isoDate: String?): String =
        runCatching { LocalDate.parse(isoDate.orEmpty(), apiDate).format(displayDate) }
            .getOrDefault(isoDate.orEmpty())

    /**
     * "2026-06-02T00:00:00.000Z" -> "02 Jun 2026". Menerima tanggal ISO maupun date-time
     * (mengambil bagian tanggalnya saja). Aman juga untuk input `YYYY-MM-DD` atau `null`.
     */
    fun displayIsoDate(iso: String?): String = displayDate(iso.orEmpty().take(10))

    /** LocalDate -> "2026-06-12" untuk dikirim ke API. */
    fun toApiDate(date: LocalDate): String = date.format(apiDate)
}
