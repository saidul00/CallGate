package com.example.callfilter.domain.phone

/**
 * Pure Kotlin phone number sanitization, candidate generation, and strict equivalence matching.
 *
 * Designed to avoid false-positive contact matches on short codes or trailing-digit collisions
 * while handling E.164, IDD `00` prefixes, trunk `0` prefixes, `tel:` parameters, and `sip:` URIs.
 */
object PhoneNumberNormalizer {

    private const val MIN_FULL_NUMBER_DIGITS = 7
    private const val MIN_COUNTRY_CODE_DIGITS = 1
    private const val MAX_COUNTRY_CODE_DIGITS = 3

    private val SCHEME_PREFIX_REGEX = Regex("^(tel|sip|sips):", RegexOption.IGNORE_CASE)

    /**
     * Extracts a clean dialable phone number (digits with optional single leading `+`)
     * from raw Telecom/SIP/tel handles, or returns `null` if the handle is blank,
     * placeholder text (e.g., "anonymous", "restricted"), or non-dialable.
     */
    fun extractDialableHandle(rawHandle: String?): String? {
        if (rawHandle.isNullOrBlank()) return null

        val decoded = decodeBasicPercentEscapes(rawHandle.trim())
        val withoutScheme = SCHEME_PREFIX_REGEX.replace(decoded, "")

        // Strip URI/telephony parameters (e.g. ";cpc=ordinary", ";user=phone", ";ext=123", ",123")
        val withoutParams = withoutScheme.substringBefore(';').substringBefore(',')

        // For SIP/IMS URIs like "+919876543210@ims.carrier.net", keep only the user portion
        val userPart = withoutParams.substringBefore('@').trim()
        if (userPart.isEmpty()) return null

        // Reject alphabetic handles like "anonymous", "restricted", "unknown", or SIP usernames
        if (userPart.any { it.isLetter() }) return null

        val sb = StringBuilder(userPart.length)
        for (ch in userPart) {
            when {
                ch == '+' && sb.isEmpty() -> sb.append(ch)
                ch.isDigit() -> sb.append(ch)
            }
        }

        val cleaned = sb.toString()
        val digitCount = cleaned.count { it.isDigit() }
        if (digitCount == 0) return null

        return cleaned
    }

    /**
     * Builds ordered, deduplicated lookup candidates for Android's indexed PhoneLookup query.
     */
    fun buildLookupCandidates(extractedNumber: String): List<String> {
        val candidates = linkedSetOf<String>()
        candidates.add(extractedNumber)

        val e164FromIdd = convertIddZeroZeroToPlus(extractedNumber)
        if (e164FromIdd != extractedNumber) {
            candidates.add(e164FromIdd)
        }

        if (!extractedNumber.startsWith("+") &&
            extractedNumber.startsWith("0") &&
            !extractedNumber.startsWith("00")
        ) {
            val withoutTrunkZero = extractedNumber.trimStart('0')
            if (withoutTrunkZero.length >= MIN_FULL_NUMBER_DIGITS) {
                candidates.add(withoutTrunkZero)
            }
        }

        return candidates.toList()
    }

    /**
     * Strictly determines whether a stored contact number and an incoming call handle refer
     * to the same phone number.
     */
    fun areNumbersEquivalent(contactRaw: String?, incomingRaw: String?): Boolean {
        val contactClean = extractDialableHandle(contactRaw) ?: return false
        val incomingClean = extractDialableHandle(incomingRaw) ?: return false

        val contactNorm = convertIddZeroZeroToPlus(contactClean)
        val incomingNorm = convertIddZeroZeroToPlus(incomingClean)

        if (contactNorm == incomingNorm) return true

        val contactHasPlus = contactNorm.startsWith("+")
        val incomingHasPlus = incomingNorm.startsWith("+")
        val contactDigits = contactNorm.trimStart('+')
        val incomingDigits = incomingNorm.trimStart('+')

        // Short codes (< 7 digits, e.g., 100, 112, 198) must match exact digits only.
        if (contactDigits.length < MIN_FULL_NUMBER_DIGITS || incomingDigits.length < MIN_FULL_NUMBER_DIGITS) {
            return contactDigits == incomingDigits && contactHasPlus == incomingHasPlus
        }

        // If both have explicit country codes and differ, they are distinct international numbers.
        if (contactHasPlus && incomingHasPlus) {
            return contactDigits == incomingDigits
        }

        // One has an explicit country code (+CC...) and the other is a national format number.
        if (contactHasPlus || incomingHasPlus) {
            val plusDigits = if (contactHasPlus) contactDigits else incomingDigits
            val nationalDigits = (if (contactHasPlus) incomingDigits else contactDigits).trimStart('0')

            if (nationalDigits.length < MIN_FULL_NUMBER_DIGITS) return false

            val countryCodeLength = plusDigits.length - nationalDigits.length
            return countryCodeLength in MIN_COUNTRY_CODE_DIGITS..MAX_COUNTRY_CODE_DIGITS &&
                plusDigits.endsWith(nationalDigits)
        }

        // Neither has a country code: compare after stripping optional trunk '0' prefix.
        val contactNational = contactDigits.trimStart('0')
        val incomingNational = incomingDigits.trimStart('0')
        return contactNational.length >= MIN_FULL_NUMBER_DIGITS && contactNational == incomingNational
    }

    private fun convertIddZeroZeroToPlus(cleaned: String): String {
        if (!cleaned.startsWith("+") && cleaned.startsWith("00") && cleaned.length > MIN_FULL_NUMBER_DIGITS + 2) {
            return "+${cleaned.drop(2)}"
        }
        return cleaned
    }

    private fun decodeBasicPercentEscapes(value: String): String {
        if (!value.contains('%')) return value
        return value
            .replace("%2B", "+", ignoreCase = true)
            .replace("%20", " ")
            .replace("%40", "@")
            .replace("%3B", ";", ignoreCase = true)
    }
}
