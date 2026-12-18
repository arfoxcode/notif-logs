package com.arfoxcode.notiflogs.util

object TextCleaner {
    /**
     * Penanda judul kosong yang disimpan di database (identitas thread). Nilainya sengaja tidak diubah agar data lama
     * tetap cocok; tampilan memakai L.displayTitle() sehingga mengikuti bahasa pengguna.
     */
    const val UNTITLED = "(tanpa judul)"

    fun clean(value: CharSequence?, max: Int = 4000): String {
        if (value == null) return ""
        return value.toString()
            .replace('\u0000', ' ')
            .replace(Regex("[\\r\\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
            .take(max)
    }

    fun normalizeTitle(value: String): String {
        val cleaned = value.trim()
        return if (cleaned.isEmpty()) UNTITLED else cleaned
    }
}
