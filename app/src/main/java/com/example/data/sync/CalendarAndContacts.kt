package com.example.data.sync

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.data.model.AppointmentItem
import com.example.data.model.AppointmentSource
import com.example.data.model.DeviceCalendarInfo
import com.example.data.model.ResolvedContact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object PhoneNormalizer {
    private val PHONE_REGEX = Regex("""(\+?\d[\d\s\-().]{6,}\d)""")

    fun extractPhoneFromText(text: String): String? {
        if (text.isBlank()) return null
        return PHONE_REGEX.findAll(text)
            .map { it.value.trim() }
            .firstOrNull { candidate ->
                val digits = candidate.filter { it.isDigit() }
                digits.length in 7..15 && !looksLikeDate(candidate)
            }
    }

    private fun looksLikeDate(candidate: String): Boolean {
        val compact = candidate.trim()
        return Regex("""^\d{4}-\d{2}-\d{2}$""").matches(compact) ||
            Regex("""^\d{2}/\d{2}/\d{4}$""").matches(compact)
    }

    fun normalizeForWhatsApp(rawPhone: String, defaultCountryCode: String): String {
        val trimmed = rawPhone.trim()
        if (trimmed.isBlank()) return ""
        val hasPlus = trimmed.startsWith("+")
        var digits = trimmed.filter { it.isDigit() }
        if (digits.startsWith("00")) {
            digits = digits.drop(2)
            return digits
        }
        if (hasPlus) {
            return digits
        }
        val ccDigits = defaultCountryCode.filter { it.isDigit() }.ifBlank { "1" }
        return if (digits.length == 10 || (digits.startsWith("0") && digits.length in 10..11)) {
            val withoutTrunk = digits.trimStart('0')
            "$ccDigits$withoutTrunk"
        } else {
            digits
        }
    }

    fun formatDisplay(rawPhone: String): String = rawPhone.trim()
}

class ContactResolver(private val context: Context) {
    private data class CachedContact(
        val id: Long,
        val name: String,
        val phone: String,
        val emails: Set<String>,
    )

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    suspend fun loadContactIndex(): List<ContactIndexEntry> = withContext(Dispatchers.IO) {
        if (!hasContactsPermission()) return@withContext emptyList()
        val resolver = context.contentResolver
        val phoneByContactId = mutableMapOf<Long, Pair<String, String>>() // id -> (name, phone)
        val emailsByContactId = mutableMapOf<Long, MutableSet<String>>()

        runCatching {
            resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.IS_PRIMARY,
                ),
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.IS_PRIMARY} DESC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val name = cursor.getString(nameIdx).orEmpty().trim()
                    val phone = cursor.getString(numIdx).orEmpty().trim()
                    if (phone.isNotBlank() && !phoneByContactId.containsKey(id)) {
                        phoneByContactId[id] = name to phone
                    }
                }
            }
        }

        runCatching {
            resolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Email.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Email.ADDRESS,
                ),
                null,
                null,
                null,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Email.CONTACT_ID)
                val addrIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Email.ADDRESS)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val email = cursor.getString(addrIdx).orEmpty().trim().lowercase()
                    if (email.isNotBlank()) {
                        emailsByContactId.getOrPut(id) { mutableSetOf() }.add(email)
                    }
                }
            }
        }

        phoneByContactId.map { (id, pair) ->
            ContactIndexEntry(
                name = pair.first,
                phone = pair.second,
                emails = emailsByContactId[id].orEmpty(),
            )
        }
    }

    fun resolveForEvent(
        title: String,
        description: String,
        location: String,
        attendeeEmails: List<String>,
        attendeeNames: List<String>,
        contacts: List<ContactIndexEntry>,
    ): ResolvedContact {
        // 1. Exact attendee email match against contacts
        val lowerEmails = attendeeEmails.map { it.lowercase().trim() }.filter { it.isNotBlank() }.toSet()
        if (lowerEmails.isNotEmpty()) {
            val emailMatch = contacts.firstOrNull { entry ->
                entry.emails.any { it in lowerEmails }
            }
            if (emailMatch != null) {
                return ResolvedContact(
                    name = emailMatch.name,
                    phoneNumber = emailMatch.phone,
                    email = emailMatch.emails.firstOrNull { it in lowerEmails }.orEmpty(),
                    source = "contact_email",
                )
            }
        }

        // 2. Attendee display name match against contacts
        for (rawAttendeeName in attendeeNames) {
            val candidate = rawAttendeeName.trim()
            if (candidate.length < 2) continue
            val nameMatch = contacts.firstOrNull {
                it.name.equals(candidate, ignoreCase = true) ||
                    it.name.contains(candidate, ignoreCase = true) ||
                    candidate.contains(it.name, ignoreCase = true)
            }
            if (nameMatch != null) {
                return ResolvedContact(
                    name = nameMatch.name,
                    phoneNumber = nameMatch.phone,
                    email = nameMatch.emails.firstOrNull().orEmpty(),
                    source = "contact_name",
                )
            }
        }

        // 3. Phone number written directly in event description, title, or location
        val combinedText = "$title\n$description\n$location"
        val extractedPhone = PhoneNormalizer.extractPhoneFromText(combinedText)
        if (extractedPhone != null) {
            val guessedName = attendeeNames.firstOrNull { it.isNotBlank() }
                ?: guessClientNameFromTitle(title)
            val matchedByDigits = contacts.firstOrNull {
                it.phone.filter { ch -> ch.isDigit() }.takeLast(8) ==
                    extractedPhone.filter { ch -> ch.isDigit() }.takeLast(8) &&
                    extractedPhone.filter { ch -> ch.isDigit() }.length >= 8
            }
            return ResolvedContact(
                name = matchedByDigits?.name ?: guessedName,
                phoneNumber = extractedPhone,
                source = "event_text",
            )
        }

        // 4. Match a known contact full name appearing inside the event title/description
        val textLower = "$title $description".lowercase()
        val textContactMatch = contacts
            .filter { it.name.trim().length >= 4 }
            .sortedByDescending { it.name.length }
            .firstOrNull { contact ->
                textLower.contains(contact.name.lowercase())
            }
        if (textContactMatch != null) {
            return ResolvedContact(
                name = textContactMatch.name,
                phoneNumber = textContactMatch.phone,
                email = textContactMatch.emails.firstOrNull().orEmpty(),
                source = "contact_name",
            )
        }

        // 5. Best-effort name fallback (no phone found yet)
        val fallbackName = attendeeNames.firstOrNull { it.isNotBlank() }
            ?: guessClientNameFromTitle(title)
        return ResolvedContact(
            name = fallbackName,
            phoneNumber = "",
            email = attendeeEmails.firstOrNull().orEmpty(),
            source = "manual",
        )
    }

    suspend fun resolvePickedContactUri(uri: Uri): ResolvedContact? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        runCatching {
            var contactId: String? = null
            var displayName = ""
            resolver.query(
                uri,
                arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    contactId = cursor.getString(0)
                    displayName = cursor.getString(1).orEmpty()
                }
            }
            if (contactId == null) return@withContext null

            var phone = ""
            resolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(contactId),
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    phone = cursor.getString(0).orEmpty().trim()
                }
            }

            ResolvedContact(
                name = displayName.trim(),
                phoneNumber = phone,
                source = "picked",
            )
        }.getOrNull()
    }

    private fun guessClientNameFromTitle(title: String): String {
        val separators = listOf(" - ", " with ", ": ", " / ", " | ")
        for (sep in separators) {
            if (title.contains(sep, ignoreCase = true)) {
                val parts = title.split(sep, ignoreCase = true, limit = 2)
                val right = parts.getOrNull(1)?.trim().orEmpty()
                val left = parts.getOrNull(0)?.trim().orEmpty()
                return if (sep.trim().equals("with", ignoreCase = true)) right
                else if (left.split(" ").size in 2..3 && right.length > left.length) left
                else right.takeIf { it.isNotBlank() } ?: left
            }
        }
        return ""
    }
}

data class ContactIndexEntry(
    val name: String,
    val phone: String,
    val emails: Set<String>,
)

class CalendarSyncManager(
    private val context: Context,
    private val contactResolver: ContactResolver,
) {
    fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    suspend fun loadCalendars(): List<DeviceCalendarInfo> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext emptyList()
        val result = mutableListOf<DeviceCalendarInfo>()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.VISIBLE,
        )
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                null,
                null,
                "${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                val accNameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                val accTypeIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_TYPE)
                val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)
                while (cursor.moveToNext()) {
                    val accType = cursor.getString(accTypeIdx).orEmpty()
                    val isGoogle = accType.equals("com.google", ignoreCase = true) ||
                        accType.contains("google", ignoreCase = true)
                    result.add(
                        DeviceCalendarInfo(
                            id = cursor.getLong(idIdx).toString(),
                            displayName = cursor.getString(nameIdx).orEmpty().ifBlank { "Calendar" },
                            accountName = cursor.getString(accNameIdx).orEmpty(),
                            accountType = accType,
                            colorInt = cursor.getInt(colorIdx),
                            isGoogleAccount = isGoogle,
                        ),
                    )
                }
            }
        }
        result
    }

    suspend fun loadUpcomingEvents(
        daysAhead: Int,
        onlyGoogleCalendars: Boolean,
        selectedCalendarIds: Set<String>,
        autoMatchContacts: Boolean,
    ): List<AppointmentItem> = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext emptyList()
        val calendars = loadCalendars().associateBy { it.id }
        val contactIndex = if (autoMatchContacts) contactResolver.loadContactIndex() else emptyList()

        val now = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(2)
        val end = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(daysAhead.toLong().coerceIn(7L, 180L))

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, now)
        ContentUris.appendId(builder, end)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.ALL_DAY,
        )

        val events = mutableListOf<AppointmentItem>()
        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { cursor ->
                val eventIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val calIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
                val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val descIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DESCRIPTION)
                val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)
                val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.DISPLAY_COLOR)

                while (cursor.moveToNext()) {
                    val calId = cursor.getLong(calIdIdx).toString()
                    val calInfo = calendars[calId]
                    if (onlyGoogleCalendars && calInfo != null && !calInfo.isGoogleAccount) continue
                    if (selectedCalendarIds.isNotEmpty() && calId !in selectedCalendarIds) continue

                    val eventId = cursor.getLong(eventIdIdx)
                    val title = cursor.getString(titleIdx).orEmpty().ifBlank { "Untitled Appointment" }
                    val description = cursor.getString(descIdx).orEmpty()
                    val location = cursor.getString(locIdx).orEmpty()
                    val startMillis = cursor.getLong(beginIdx)
                    val endMillis = cursor.getLong(endIdx)
                    val color = cursor.getInt(colorIdx)

                    val (attNames, attEmails) = loadAttendees(context.contentResolver, eventId)
                    val resolved = if (autoMatchContacts) {
                        contactResolver.resolveForEvent(
                            title = title,
                            description = description,
                            location = location,
                            attendeeEmails = attEmails,
                            attendeeNames = attNames,
                            contacts = contactIndex,
                        )
                    } else {
                        ResolvedContact(
                            name = attNames.firstOrNull().orEmpty(),
                            phoneNumber = PhoneNormalizer.extractPhoneFromText("$title\n$description\n$location").orEmpty(),
                            email = attEmails.firstOrNull().orEmpty(),
                            source = "manual",
                        )
                    }

                    events.add(
                        AppointmentItem(
                            key = "gcal_${eventId}_$startMillis",
                            title = title,
                            description = description,
                            location = location,
                            startTimeMillis = startMillis,
                            endTimeMillis = endMillis,
                            calendarName = calInfo?.displayName ?: "Calendar",
                            calendarColor = if (color != 0) color else (calInfo?.colorInt ?: 0),
                            source = if (calInfo?.isGoogleAccount == true) AppointmentSource.GOOGLE_CALENDAR
                            else AppointmentSource.DEVICE_CALENDAR,
                            attendeeEmails = attEmails,
                            attendeeNames = attNames,
                            resolvedContact = resolved,
                        ),
                    )
                }
            }
        }
        events
    }

    private fun loadAttendees(resolver: ContentResolver, eventId: Long): Pair<List<String>, List<String>> {
        val names = mutableListOf<String>()
        val emails = mutableListOf<String>()
        runCatching {
            resolver.query(
                CalendarContract.Attendees.CONTENT_URI,
                arrayOf(
                    CalendarContract.Attendees.ATTENDEE_NAME,
                    CalendarContract.Attendees.ATTENDEE_EMAIL,
                    CalendarContract.Attendees.ATTENDEE_RELATIONSHIP,
                ),
                "${CalendarContract.Attendees.EVENT_ID} = ?",
                arrayOf(eventId.toString()),
                null,
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Attendees.ATTENDEE_NAME)
                val emailIdx = cursor.getColumnIndexOrThrow(CalendarContract.Attendees.ATTENDEE_EMAIL)
                val relIdx = cursor.getColumnIndexOrThrow(CalendarContract.Attendees.ATTENDEE_RELATIONSHIP)
                while (cursor.moveToNext()) {
                    val rel = cursor.getInt(relIdx)
                    // Skip the organizer if there are other attendees
                    if (rel == CalendarContract.Attendees.RELATIONSHIP_ORGANIZER && cursor.count > 1) continue
                    val n = cursor.getString(nameIdx).orEmpty().trim()
                    val e = cursor.getString(emailIdx).orEmpty().trim()
                    if (n.isNotBlank()) names.add(n)
                    if (e.isNotBlank()) emails.add(e)
                }
            }
        }
        return names to emails
    }
}
