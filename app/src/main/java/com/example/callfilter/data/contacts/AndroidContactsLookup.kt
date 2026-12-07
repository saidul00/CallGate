package com.example.callfilter.data.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.callfilter.domain.phone.PhoneNumberNormalizer
import com.example.callfilter.domain.usecase.ContactsLookup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Fast, indexed contact lookup backed by [ContactsContract.PhoneLookup.CONTENT_FILTER_URI].
 *
 * Uses O(1)/indexed SQLite lookups instead of full-table contact scans so call screening
 * completes within a few milliseconds, well under Android's 5-second CallScreeningService timeout.
 */
class AndroidContactsLookup(
    private val context: Context,
) : ContactsLookup {

    override fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    override suspend fun isContact(extractedNumber: String): Boolean = withContext(Dispatchers.IO) {
        if (!hasContactsPermission()) return@withContext false

        val candidates = PhoneNumberNormalizer.buildLookupCandidates(extractedNumber)
        val projection = arrayOf(
            ContactsContract.PhoneLookup.NUMBER,
            ContactsContract.PhoneLookup.NORMALIZED_NUMBER,
        )

        for (candidate in candidates) {
            val matched = queryPhoneLookupCandidate(
                candidate = candidate,
                incomingNumber = extractedNumber,
                projection = projection,
            )
            if (matched) return@withContext true
        }
        false
    }

    private fun queryPhoneLookupCandidate(
        candidate: String,
        incomingNumber: String,
        projection: Array<String>,
    ): Boolean {
        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(candidate),
        )

        return try {
            context.contentResolver.query(lookupUri, projection, null, null, null)?.use { cursor ->
                val numberIndex = cursor.getColumnIndex(ContactsContract.PhoneLookup.NUMBER)
                val normalizedIndex = cursor.getColumnIndex(ContactsContract.PhoneLookup.NORMALIZED_NUMBER)

                while (cursor.moveToNext()) {
                    val rawContactNumber = if (numberIndex >= 0) cursor.getString(numberIndex) else null
                    val normalizedContactNumber = if (normalizedIndex >= 0) cursor.getString(normalizedIndex) else null

                    if (isStrictMatch(rawContactNumber, incomingNumber) ||
                        isStrictMatch(normalizedContactNumber, incomingNumber)
                    ) {
                        return@use true
                    }
                }
                false
            } ?: false
        } catch (e: SecurityException) {
            Log.w(TAG, "READ_CONTACTS permission missing during lookup", e)
            false
        } catch (e: SQLiteException) {
            Log.e(TAG, "Database error during PhoneLookup", e)
            false
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during PhoneLookup", e)
            false
        }
    }

    private fun isStrictMatch(contactNumber: String?, incomingNumber: String): Boolean {
        if (contactNumber.isNullOrBlank()) return false
        if (PhoneNumberNormalizer.areNumbersEquivalent(contactNumber, incomingNumber)) {
            return true
        }
        // Secondary verification via Android's libphonenumber-backed matcher for full numbers (>= 7 digits)
        val incomingDigits = incomingNumber.count { it.isDigit() }
        val contactDigits = contactNumber.count { it.isDigit() }
        if (incomingDigits >= 7 && contactDigits >= 7) {
            val countryIso = resolveCountryIso()
            if (countryIso.length == 2) {
                return PhoneNumberUtils.areSamePhoneNumber(contactNumber, incomingNumber, countryIso)
            }
        }
        return false
    }

    private fun resolveCountryIso(): String {
        val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val rawIso = telephonyManager?.networkCountryIso?.takeIf { it.isNotBlank() }
            ?: telephonyManager?.simCountryIso?.takeIf { it.isNotBlank() }
            ?: Locale.getDefault().country
        return rawIso.uppercase(Locale.US)
    }

    companion object {
        private const val TAG = "AndroidContactsLookup"
    }
}
