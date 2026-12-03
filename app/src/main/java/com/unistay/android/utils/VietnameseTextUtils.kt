package com.unistay.android.utils

import java.text.Normalizer
import java.util.Locale

object VietnameseTextUtils {

    private val DIACRITICS_REGEX = "\\p{InCombiningDiacriticalMarks}+".toRegex()

    /**
     * Chuẩn hóa chuỗi tiếng Việt: bỏ dấu, chuyển đ/Đ -> d, lowercase và trim.
     */
    fun normalizeForSearch(input: String?): String {
        if (input.isNullOrBlank()) return ""
        val replacedD = input.replace('đ', 'd').replace('Đ', 'D')
        val normalized = Normalizer.normalize(replacedD, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(normalized, "")
            .lowercase(Locale.getDefault())
            .trim()
    }

    /**
     * Kiểm tra chuỗi nguồn có chứa từ khóa không (hỗ trợ cả có dấu và không dấu).
     */
    fun containsIgnoreAccent(source: String?, query: String): Boolean {
        val cleanQuery = normalizeForSearch(query)
        if (cleanQuery.isEmpty()) return true
        val cleanSource = normalizeForSearch(source)
        return cleanSource.contains(cleanQuery)
    }
}
