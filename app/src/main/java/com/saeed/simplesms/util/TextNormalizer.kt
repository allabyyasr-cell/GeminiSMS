package com.saeed.simplesms.util

import java.text.Normalizer

object TextNormalizer {
    fun toAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val digit = Character.getNumericValue(ch)
            if (Character.isDigit(ch) && digit in 0..9) {
                sb.append(('0'.code + digit).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizePhoneNumber(input: String): String {
        val ascii = toAsciiDigits(input)
        val sb = StringBuilder()
        for (ch in ascii) {
            if (ch in '0'..'9' || ch == '+' || ch == '*' || ch == '#') {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizeForSearch(input: String): String {
        val asciiDigits = toAsciiDigits(input)
        val nfd = Normalizer.normalize(asciiDigits, Normalizer.Form.NFD)
        val noMarks = nfd.replace(Regex("\\p{Mn}+"), "")
        return noMarks
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .lowercase()
    }
}
