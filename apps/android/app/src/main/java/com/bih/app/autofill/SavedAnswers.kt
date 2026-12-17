package com.bih.app.autofill

import com.bih.app.data.TemplateField
import com.bih.app.data.local.LocalPaperwork

/**
 * The saved answers Mary can drop into a form. Built only from values
 * already on the phone. Blank values and anything that looks like a
 * password or a card number are left out.
 */
object SavedAnswers {

    enum class Group(val title: String) {
        PERSONAL("Personal details"),
        CONTACT("Contact"),
        FORM("Form answers"),
    }

    data class Item(
        val key: String,
        val label: String,
        val value: String,
        val group: Group,
    )

    data class Section(val title: String, val items: List<Item>)

    private val PERSONAL_KEYS = listOf(
        "full_name",
        "dob",
        "address",
        "doctor_name",
        "allergies",
        "conditions",
        "medications",
    )

    private val CONTACT_KEYS = listOf(
        "phone",
        "email",
        "doctor_phone",
        "emergency_contact_name",
        "emergency_contact_phone",
    )

    private val DETAIL_LABELS = mapOf(
        "full_name" to "Full name",
        "dob" to "Date of birth",
        "address" to "Home address",
        "phone" to "Phone number",
        "email" to "Email address",
        "doctor_name" to "Doctor's name",
        "doctor_phone" to "Doctor's phone",
        "emergency_contact_name" to "Emergency contact name",
        "emergency_contact_phone" to "Emergency contact phone",
        "allergies" to "Allergies",
        "conditions" to "Medical conditions",
        "medications" to "Current medications",
    )

    private val SECRET_KEY = Regex(
        """(?i)(password|passcode|passphrase|\bpin\b|cvv|cvc|card_number|credit_card|ssn|social_security)""",
    )

    fun collect(
        profile: Map<String, String>,
        labels: Map<String, String> = guideLabels(),
    ): List<Item> {
        val mergedLabels = labels + DETAIL_LABELS
        return profile.mapNotNull { (key, raw) ->
            val value = raw.trim()
            if (value.isEmpty() || SECRET_KEY.containsMatchIn(key)) return@mapNotNull null
            val group = when (key) {
                in PERSONAL_KEYS -> Group.PERSONAL
                in CONTACT_KEYS -> Group.CONTACT
                else -> Group.FORM
            }
            Item(
                key = key,
                label = mergedLabels[key] ?: humanize(key),
                value = value,
                group = group,
            )
        }.sortedWith(
            compareBy<Item> { it.group.ordinal }
                .thenBy { rank(it) }
                .thenBy { it.label.lowercase() },
        )
    }

    fun filter(items: List<Item>, query: String): List<Item> {
        val q = query.trim()
        if (q.isEmpty()) return items
        return items.filter {
            it.label.contains(q, ignoreCase = true) || it.value.contains(q, ignoreCase = true)
        }
    }

    fun sections(items: List<Item>): List<Section> =
        Group.entries.mapNotNull { group ->
            val rows = items.filter { it.group == group }
            if (rows.isEmpty()) null else Section(group.title, rows)
        }

    /** Labels from the paperwork guides, so a saved form answer keeps its question. */
    fun guideLabels(
        asks: List<TemplateField> = LocalPaperwork.checklists().flatMap { it.asks },
        fields: List<TemplateField> = LocalPaperwork.templates().flatMap { it.fields },
    ): Map<String, String> {
        val labels = linkedMapOf<String, String>()
        (asks + fields).forEach { field ->
            if (field.key !in labels) labels[field.key] = field.label
        }
        return labels
    }

    private fun rank(item: Item): Int {
        val order = when (item.group) {
            Group.PERSONAL -> PERSONAL_KEYS
            Group.CONTACT -> CONTACT_KEYS
            Group.FORM -> emptyList()
        }
        val at = order.indexOf(item.key)
        return if (at < 0) Int.MAX_VALUE else at
    }

    private fun humanize(key: String): String {
        val words = key.split('_').filter { it.isNotBlank() }.joinToString(" ")
        return words.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
        }
    }
}
