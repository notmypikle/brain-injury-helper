package com.bih.app.data.local

import com.bih.app.data.PaperworkChecklist
import com.bih.app.data.PaperworkTemplate
import com.bih.app.data.TemplateField

// On-device paperwork wizard. Same templates and the same fill rules as
// services/api/app/paperwork.py, so a Play install (no Termux helper) can
// still fill forms, letters, and checklists. Letters are letters, never
// legal advice (risk S14).
internal object LocalPaperwork {

    const val BLANK = "____________________"

    private data class Form(
        val id: String,
        val title: String,
        val description: String,
        val fields: List<TemplateField>,
        val body: String,
    )

    private fun f(key: String, label: String, auto: Boolean) = TemplateField(key, label, auto)

    private val NAME = f("full_name", "Your full name", true)
    private val DOB = f("dob", "Date of birth", true)
    private val ADDRESS = f("address", "Home address", true)
    private val PHONE = f("phone", "Phone number", true)
    private val EMAIL = f("email", "Email address", true)

    private val FORMS = listOf(
        Form(
            "doctor-visit",
            "Doctor visit summary",
            "Bring this to an appointment so nothing is forgotten.",
            listOf(
                f("full_name", "Your full name", true),
                f("dob", "Date of birth", true),
                f("visit_date", "Date of the visit", false),
                f("doctor_name", "Doctor's name", true),
                f("reason", "Reason for the visit", false),
                f("symptoms", "Symptoms since last visit", false),
                f("questions", "Questions to ask", false),
            ),
            "DOCTOR VISIT SUMMARY\n" +
                "====================\n" +
                "Name: {full_name}\n" +
                "Date of birth: {dob}\n" +
                "Visit date: {visit_date}\n" +
                "Doctor: {doctor_name}\n" +
                "\nReason for visit:\n{reason}\n" +
                "\nSymptoms since last visit:\n{symptoms}\n" +
                "\nQuestions to ask:\n{questions}\n",
        ),
        Form(
            "medication-list",
            "Medication list",
            "An up-to-date list of medicines to hand over or copy from.",
            listOf(
                f("full_name", "Your full name", true),
                f("dob", "Date of birth", true),
                f("allergies", "Allergies", true),
                f("medications", "Medications (one per line: name, dose, when)", true),
                f("doctor_name", "Doctor's name", true),
                f("doctor_phone", "Doctor's phone", true),
            ),
            "MEDICATION LIST\n" +
                "===============\n" +
                "Name: {full_name}\n" +
                "Date of birth: {dob}\n" +
                "Allergies: {allergies}\n" +
                "\nMedications:\n{medications}\n" +
                "\nDoctor: {doctor_name}\n" +
                "Doctor's phone: {doctor_phone}\n",
        ),
        Form(
            "benefits-form",
            "Benefits / disability application answers",
            "For online benefits or disability forms: collect the answers " +
                "here, then copy each one into the web form, one box at a time.",
            listOf(
                f("full_name", "Your full name", true),
                f("dob", "Date of birth", true),
                f("address", "Home address", true),
                f("phone", "Phone number", true),
                f("email", "Email address", true),
                f("condition_description", "Your condition, in your own words", false),
                f("daily_challenges", "What is harder day to day because of it", false),
                f("work_impact", "How it affects work or study", false),
            ),
            "BENEFITS / DISABILITY APPLICATION — MY ANSWERS\n" +
                "==============================================\n" +
                "Copy each line below into the matching box of the online form.\n" +
                "\nFull name: {full_name}\n" +
                "Date of birth: {dob}\n" +
                "Address: {address}\n" +
                "Phone: {phone}\n" +
                "Email: {email}\n" +
                "\nAbout my condition:\n{condition_description}\n" +
                "\nDay-to-day difficulties:\n{daily_challenges}\n" +
                "\nEffect on work or study:\n{work_impact}\n",
        ),
        Form(
            "benefits-appeal-letter",
            "Benefits decision appeal letter",
            "Challenge a benefits decision you disagree with. This is a " +
                "letter template, not legal advice — free help: Citizens Advice " +
                "or a welfare rights adviser.",
            listOf(
                f("full_name", "Your full name", true),
                f("dob", "Date of birth", true),
                f("address", "Home address", true),
                f("phone", "Phone number", true),
                f("email", "Email address", true),
                f("reference", "Reference number on the decision letter", false),
                f("decision_date", "Date on the decision letter", false),
                f("what_disagree", "What decision are you challenging?", false),
                f("why_disagree", "Why is it wrong? (in your own words)", false),
            ),
            "{full_name}\n{address}\n{phone}\n{email}\n" +
                "\nDate of birth: {dob}\nReference: {reference}\n" +
                "\nTo whom it may concern,\n" +
                "\nI am writing to challenge the decision dated {decision_date} " +
                "(reference {reference}).\n" +
                "\nDecision I am challenging:\n{what_disagree}\n" +
                "\nWhy I believe the decision is wrong:\n{why_disagree}\n" +
                "\nPlease reconsider this decision and send me a written response.\n" +
                "\nYours faithfully,\n{full_name}\n",
        ),
        Form(
            "complaint-letter",
            "Formal complaint letter",
            "Complain to a company or service and say what you want done. " +
                "A letter template, not legal advice.",
            listOf(
                f("full_name", "Your full name", true),
                f("address", "Home address", true),
                f("email", "Email address", true),
                f("company", "Who are you complaining to?", false),
                f("what_happened", "What happened?", false),
                f("when_happened", "When did it happen?", false),
                f("what_you_want", "What do you want them to do?", false),
            ),
            "{full_name}\n{address}\n{email}\n" +
                "\nTo: {company}\n" +
                "\nDear Sir or Madam,\n" +
                "\nI am writing to make a formal complaint.\n" +
                "\nWhat happened:\n{what_happened}\n" +
                "\nWhen it happened: {when_happened}\n" +
                "\nWhat I would like you to do:\n{what_you_want}\n" +
                "\nPlease respond in writing within 14 days.\n" +
                "\nYours faithfully,\n{full_name}\n",
        ),
        Form(
            "records-request-letter",
            "Request for my records",
            "Ask an organisation for a copy of the records they hold about " +
                "you (a 'subject access request'). A letter template, not " +
                "legal advice.",
            listOf(
                f("full_name", "Your full name", true),
                f("dob", "Date of birth", true),
                f("address", "Home address", true),
                f("email", "Email address", true),
                f("organisation", "Which organisation? (e.g. hospital, council)", false),
                f("records_wanted", "Which records? (e.g. all medical notes)", false),
                f("date_range", "Dates covering (e.g. 2024 to now)", false),
            ),
            "{full_name}\n{address}\n{email}\n" +
                "\nTo: {organisation}\n" +
                "\nDear Sir or Madam,\n" +
                "\nI am requesting a copy of the personal data you hold about me. " +
                "This is a subject access request.\n" +
                "\nMy details:\nName: {full_name}\nDate of birth: {dob}\nAddress: {address}\n" +
                "\nRecords requested: {records_wanted}\nDates covering: {date_range}\n" +
                "\nPlease send the records to my address or email above.\n" +
                "\nYours faithfully,\n{full_name}\n",
        ),
        Form(
            "adjustments-request-letter",
            "Request for adjustments (work, housing, services)",
            "Ask an employer, landlord, or service for changes that make " +
                "things accessible for you. A letter template, not legal " +
                "advice — free help: Citizens Advice or a disability charity.",
            listOf(
                f("full_name", "Your full name", true),
                f("address", "Home address", true),
                f("email", "Email address", true),
                f("recipient", "Who is this to? (e.g. manager, landlord)", false),
                f("my_needs", "What do you find difficult?", false),
                f("adjustments", "What changes would help?", false),
            ),
            "{full_name}\n{address}\n{email}\n" +
                "\nTo: {recipient}\n" +
                "\nDear Sir or Madam,\n" +
                "\nI am writing to request adjustments so that I can manage " +
                "day to day.\n" +
                "\nWhat I find difficult:\n{my_needs}\n" +
                "\nChanges that would help me:\n{adjustments}\n" +
                "\nI am happy to discuss this at a time that suits you. " +
                "Please respond in writing.\n" +
                "\nYours faithfully,\n{full_name}\n",
        ),
        Form(
            "emergency-card",
            "Emergency information card",
            "Key facts for paramedics or hospital staff, all on one page.",
            listOf(
                f("full_name", "Your full name", true),
                f("dob", "Date of birth", true),
                f("blood_type", "Blood type (if known)", false),
                f("conditions", "Medical conditions", true),
                f("allergies", "Allergies", true),
                f("medications", "Current medications", true),
                f("emergency_contact_name", "Emergency contact name", true),
                f("emergency_contact_phone", "Emergency contact phone", true),
                f("doctor_name", "Doctor's name", true),
                f("doctor_phone", "Doctor's phone", true),
            ),
            "EMERGENCY INFORMATION\n" +
                "=====================\n" +
                "Name: {full_name}\n" +
                "Date of birth: {dob}\n" +
                "Blood type: {blood_type}\n" +
                "\nMedical conditions: {conditions}\n" +
                "Allergies: {allergies}\n" +
                "Current medications: {medications}\n" +
                "\nEMERGENCY CONTACT: {emergency_contact_name} — {emergency_contact_phone}\n" +
                "Doctor: {doctor_name} — {doctor_phone}\n",
        ),
    )

    val CHECKLISTS = listOf(
        PaperworkChecklist(
            "benefits-application",
            "Benefits / disability application",
            listOf("The main benefit application (the office or its website names it)"),
            listOf(
                "Photo ID",
                "Social Security / national insurance number",
                "Medical records or a doctor's letter",
                "Diagnosis / treatment history",
                "Work history",
                "Bank details (for payments)",
                "Housing costs (rent statement or lease)",
            ),
            "Save copies of everything in the Verification documents folder before submitting.",
            listOf(
                NAME, DOB, ADDRESS, PHONE, EMAIL,
                f("conditions", "Medical conditions", true),
                f("last_job", "Last job or work history", false),
                f("bank_name", "Bank name for payments", false),
            ),
        ),
        PaperworkChecklist(
            "benefits-appeal",
            "Benefits appeal",
            listOf("The appeal form named in the decision letter"),
            listOf(
                "The decision letter itself",
                "Any deadlines written in it (mark them as reminders!)",
                "Medical evidence",
                "Your dated incident/symptom notes",
                "Statements from people who know your situation",
            ),
            "Deadlines matter most — set a reminder the day the letter arrives.",
            listOf(
                NAME, ADDRESS,
                f("decision_date", "Date on the decision letter", false),
                f("appeal_reason", "Why you disagree with the decision", false),
            ),
        ),
        PaperworkChecklist(
            "housing-support",
            "Housing / rent assistance",
            listOf("The local housing program's application (the housing office names it)"),
            listOf(
                "Lease or rental agreement",
                "Ledger of what you owe",
                "Income proof",
                "Any eviction or notice paperwork",
                "Photo ID",
            ),
            "Keep every notice you receive — dated paperwork wins cases.",
            listOf(
                NAME, DOB, ADDRESS, PHONE, EMAIL,
                f("household_size", "How many people live in the home", false),
                f("monthly_income", "Monthly income", false),
                f("monthly_rent", "Monthly rent", false),
                f("landlord_name", "Landlord or housing office name", false),
            ),
        ),
        PaperworkChecklist(
            "medical-records-request",
            "Medical records request",
            listOf("The provider's records-release form (their office or patient portal has it)"),
            listOf(
                "Photo ID",
                "Dates of treatment (approximate is fine)",
                "Which records you need (visits, scans, notes)",
                "Where records should be sent",
            ),
            "You have a legal right to your own records. If refused, ask for the refusal in writing.",
            listOf(
                NAME, DOB,
                f("provider_name", "Doctor or hospital", false),
                f("treatment_dates", "Dates of treatment", false),
                f("records_needed", "Which records you need", false),
                f("send_records_to", "Where the records should be sent", false),
            ),
        ),
        PaperworkChecklist(
            "identity-verification",
            "Identity verification",
            listOf("The requesting organization's own form"),
            listOf(
                "Photo ID",
                "Proof of address (utility bill, bank statement)",
                "Birth certificate or Social Security card (only when required)",
            ),
            "Share identity documents only through the organization's official site — check the web address carefully.",
            listOf(NAME, DOB, ADDRESS, PHONE),
        ),
    )

    fun templates(): List<PaperworkTemplate> =
        FORMS.map { PaperworkTemplate(it.id, it.title, it.description, it.fields) }

    fun checklists(): List<PaperworkChecklist> = CHECKLISTS

    fun title(templateId: String): String? = FORMS.firstOrNull { it.id == templateId }?.title

    /** values win over the profile. An explicit blank does NOT fall back to
     *  the saved profile (the old value must not come back). */
    fun render(
        templateId: String,
        profile: Map<String, String>,
        values: Map<String, String>,
    ): Pair<String, List<String>>? {
        val form = FORMS.firstOrNull { it.id == templateId } ?: return null
        val merged = mutableMapOf<String, String>()
        val missing = mutableListOf<String>()
        for (field in form.fields) {
            val value = when {
                field.key in values -> values[field.key].orEmpty().trim()
                field.auto -> profile[field.key].orEmpty().trim()
                else -> ""
            }
            if (value.isNotEmpty()) {
                merged[field.key] = value
            } else {
                merged[field.key] = BLANK
                missing.add(field.key)
            }
        }
        var content = form.body
        for ((key, value) in merged) {
            content = content.replace("{$key}", value)
        }
        return content to missing
    }
}
