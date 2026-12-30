package com.saeed.simplesms.util

object OtpExtractor {
    private val otpRegex = Regex("""(?<!\d)(\d{4,8})(?!\d)""")
    private val keywords = listOf(
        "code", "otp", "pin", "verify", "verification", "passcode", "auth",
        "رمز", "كود", "تفعيل", "التحقق", "تحقق",
        "kod", "doğrulama", "código", "код", "验证码", "인증"
    )

    fun extract(body: String): String? {
        val normalized = TextNormalizer.toAsciiDigits(body)
        val lower = normalized.lowercase()
        if (keywords.none { lower.contains(it) }) return null
        return otpRegex.find(normalized)?.groupValues?.get(1)
    }
}
