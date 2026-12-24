package com.a4sizepaper.typing.texttopdf.domain

/** One thing the person fills in. The same field appears once in the form, however often the page uses it. */
data class TemplateField(val key: String, val en: String, val hi: String, val long: Boolean = false) {
    fun label(hindi: Boolean) = if (hindi) hi else en
}

enum class TemplateCategory(val en: String, val hi: String) {
    LETTERS("Letters", "पत्र"),
    SCHOOL("School", "स्कूल"),
    CAREER("Job", "नौकरी"),
    BUSINESS("Business", "व्यापार"),
    PERSONAL("Personal", "निजी"),
    OFFICE("Office", "दफ़्तर");

    fun label(hindi: Boolean) = if (hindi) hi else en
}

object Templates {
    private val fieldList = listOf(
        TemplateField("name", "Your name", "आपका नाम"),
        TemplateField("date", "Date", "दिनांक"),
        TemplateField("contact", "Mobile number", "मोबाइल नंबर"),
        TemplateField("email", "Email", "ईमेल"),
        TemplateField("address", "Your address", "आपका पता", true),
        TemplateField("place", "Place", "स्थान"),
        TemplateField("school", "School name", "विद्यालय का नाम"),
        TemplateField("college", "College name", "कॉलेज का नाम"),
        TemplateField("schoolAddress", "School address", "विद्यालय का पता"),
        TemplateField("collegeAddress", "College address", "कॉलेज का पता"),
        TemplateField("class", "Class and section", "कक्षा और वर्ग"),
        TemplateField("course", "Course and year", "कोर्स और वर्ष"),
        TemplateField("roll", "Roll number", "अनुक्रमांक"),
        TemplateField("reason", "Reason", "कारण", true),
        TemplateField("days", "Number of days", "कितने दिन"),
        TemplateField("from", "From date", "कब से"),
        TemplateField("to", "To date", "कब तक"),
        TemplateField("officer", "Officer or post", "अधिकारी या पद"),
        TemplateField("office", "Office name", "कार्यालय का नाम"),
        TemplateField("officeAddress", "Office address", "कार्यालय का पता"),
        TemplateField("subject", "Subject", "विषय"),
        TemplateField("prayer", "The action you want", "आप क्या कार्रवाई चाहते हैं", true),
        TemplateField("kind", "Heading", "मुख्य शीर्षक"),
        TemplateField("request", "What you are asking for", "आपका निवेदन", true),
        TemplateField("bank", "Bank name", "बैंक का नाम"),
        TemplateField("branch", "Branch", "शाखा"),
        TemplateField("account", "Last 4 digits of account", "खाते के आखिरी 4 अंक"),
        TemplateField("problem", "Problem in short", "समस्या, एक पंक्ति में"),
        TemplateField("details", "Details", "पूरा विवरण", true),
        TemplateField("since", "Since when", "कब से है"),
        TemplateField("consumer", "Consumer number", "उपभोक्ता संख्या"),
        TemplateField("company", "Company name", "कंपनी का नाम"),
        TemplateField("companyAddress", "Company address", "कंपनी का पता"),
        TemplateField("role", "Your post", "आपका पद"),
        TemplateField("recipient", "Recipient's name", "पाने वाले का नाम"),
        TemplateField("recipientRole", "Recipient's post", "पाने वाले का पद"),
        TemplateField("message", "Message", "संदेश", true),
        TemplateField("position", "Post you are applying for", "जिस पद के लिए आवेदन है"),
        TemplateField("experience", "Your experience", "आपका अनुभव", true),
        TemplateField("achievement", "Your best work", "आपका सबसे अच्छा काम", true),
        TemplateField("summary", "About you, 2–3 lines", "अपने बारे में, 2–3 पंक्तियाँ", true),
        TemplateField("jobTitle", "Last post", "पिछला पद"),
        TemplateField("employer", "Last employer", "पिछली कंपनी"),
        TemplateField("jobDates", "Worked from – to", "काम की अवधि"),
        TemplateField("qualification", "Qualification", "योग्यता"),
        TemplateField("institute", "School or college", "विद्यालय या कॉलेज"),
        TemplateField("year", "Year", "वर्ष"),
        TemplateField("marks", "Marks", "अंक"),
        TemplateField("skills", "Skills", "कौशल", true),
        TemplateField("languages", "Languages", "भाषाएँ"),
        TemplateField("lastDay", "Last working day", "काम का आखिरी दिन"),
        TemplateField("birth", "Date of birth", "जन्म तिथि"),
        TemplateField("father", "Father's name", "पिता का नाम"),
        TemplateField("mother", "Mother's name", "माता का नाम"),
        TemplateField("height", "Height", "कद"),
        TemplateField("work", "Occupation", "व्यवसाय"),
        TemplateField("family", "Family details", "परिवार का विवरण", true),
        TemplateField("hobbies", "Interests", "रुचियाँ"),
        TemplateField("statement", "What you declare", "घोषणा", true),
        TemplateField("organization", "Organisation", "संस्था का नाम"),
        TemplateField("announcement", "Announcement", "सूचना", true),
        TemplateField("when", "Day and time", "दिन और समय"),
        TemplateField("where", "Venue", "जगह"),
        TemplateField("meeting", "Meeting about", "बैठक का विषय"),
        TemplateField("attendees", "People present", "उपस्थित लोग", true),
        TemplateField("discussion", "Discussion", "चर्चा", true),
        TemplateField("decisions", "Decisions", "फ़ैसले", true),
        TemplateField("nextMeeting", "Next meeting", "अगली बैठक"),
        TemplateField("firstParty", "First party", "प्रथम पक्ष"),
        TemplateField("secondParty", "Second party", "द्वितीय पक्ष"),
        TemplateField("purpose", "Purpose", "उद्देश्य", true),
        TemplateField("duties", "Who does what", "ज़िम्मेदारियाँ", true),
        TemplateField("terms", "Terms", "शर्तें", true),
        TemplateField("ending", "How it can end", "समझौता कैसे खत्म होगा", true),
        TemplateField("business", "Your business name", "आपके व्यापार का नाम"),
        TemplateField("businessAddress", "Business address", "व्यापार का पता"),
        TemplateField("gstin", "GSTIN (if any)", "GSTIN (अगर हो)"),
        TemplateField("client", "Customer name", "ग्राहक का नाम"),
        TemplateField("clientAddress", "Customer address", "ग्राहक का पता"),
        TemplateField("number", "Number", "क्रमांक"),
        TemplateField("due", "Payment due by", "भुगतान की तारीख"),
        TemplateField("item", "First item", "पहला सामान या काम"),
        TemplateField("quantity", "Qty", "मात्रा"),
        TemplateField("rate", "Rate", "दर"),
        TemplateField("amount", "Amount", "राशि"),
        TemplateField("tax", "Tax", "कर"),
        TemplateField("total", "Total", "कुल राशि"),
        TemplateField("payment", "Payment details (UPI or bank)", "भुगतान का विवरण (UPI या बैंक)", true),
        TemplateField("validUntil", "Valid until", "कब तक मान्य"),
        TemplateField("topic", "Topic", "शीर्षक"),
        TemplateField("teacher", "Teacher's name", "शिक्षक का नाम"),
        TemplateField("tenant", "Tenant's name", "किराएदार का नाम"),
        TemplateField("landlord", "Landlord's name", "मकान मालिक का नाम"),
        TemplateField("property", "Address of the rented place", "किराए की जगह का पता", true),
        TemplateField("words", "Amount in words", "राशि शब्दों में"),
        TemplateField("mode", "Paid by (cash, UPI…)", "भुगतान का तरीका (नकद, UPI…)"),
        TemplateField("employee", "Employee's name", "कर्मचारी का नाम"),
        TemplateField("signatory", "Signed by", "हस्ताक्षर करने वाले का नाम"),
    )
    internal val fields = fieldList.associateBy { it.key }.also { check(it.size == fieldList.size) }

    private const val NAVY = "#1f3a5f"
    private const val SOFT = "#eaf0f7"
    private const val GREY = "#5b6472"
    private const val LINE = "#c5cdd8"

    private fun TemplateBody.datePlace() {
        plainTable {
            row(cell(t("Date: {{date}}", "दिनांक: {{date}}")), cell(t("Place: {{place}}", "स्थान: {{place}}"), "right"))
        }
    }

    private fun TemplateBody.subject(en: String, hi: String) = p("**Subject: $en**", "**विषय: $hi**", after = 12)

    private fun TemplateBody.sirMadam() = p("Dear Sir / Madam,", "महोदय / महोदया,")

    /** Closing block on the right, the way letters are signed in India. */
    private fun TemplateBody.sign(en: String, hi: String, vararg more: Pair<String, String>) {
        p(en, hi, align = "right", before = true, after = 26)
        p("(Signature)", "(हस्ताक्षर)", align = "right", color = GREY, size = 10, after = 2)
        p("**{{name}}**", "**{{name}}**", align = "right", after = 2)
        more.forEach { p(it.first, it.second, align = "right", after = 2) }
    }

    private fun TemplateBody.section(en: String, hi: String) =
        table(listOf(null), border = null) { row(cell(t(en, hi), bold = true, color = NAVY, fill = SOFT)) }

    /** Letterhead used by business papers. */
    private fun TemplateBody.businessHead(en: String, hi: String) {
        table(listOf(null, null), border = null) {
            row(
                cell("{{business}}", bold = true, size = 17, color = NAVY),
                cell(t(en, hi), "right", bold = true, size = 19, color = NAVY),
            )
            row(
                cell(t("{{businessAddress}}\nMobile: {{contact}}\nGSTIN: {{gstin}}", "{{businessAddress}}\nमोबाइल: {{contact}}\nGSTIN: {{gstin}}"), color = GREY, size = 10),
                cell(t("No.: {{number}}\nDate: {{date}}", "क्रमांक: {{number}}\nदिनांक: {{date}}"), "right", size = 11),
            )
        }
    }

    private fun TemplateBody.itemsTable() {
        table(listOf(34, null, 58, 72, 84), border = LINE) {
            row(
                cell(t("No.", "क्र."), "center", bold = true, color = "#ffffff", fill = NAVY, size = 10),
                cell(t("Item", "सामान / काम"), bold = true, color = "#ffffff", fill = NAVY, size = 10),
                cell(t("Qty", "मात्रा"), "center", bold = true, color = "#ffffff", fill = NAVY, size = 10),
                cell(t("Rate", "दर"), "right", bold = true, color = "#ffffff", fill = NAVY, size = 10),
                cell(t("Amount", "राशि"), "right", bold = true, color = "#ffffff", fill = NAVY, size = 10),
            )
            row(cell("1", "center"), cell("{{item}}"), cell("{{quantity}}", "center"), cell("{{rate}}", "right"), cell("{{amount}}", "right"))
            for (n in 2..5) row(cell("$n", "center"), cell(""), cell("", "center"), cell("", "right"), cell("", "right"))
        }
    }

    private fun TemplateBody.totals() {
        table(listOf(null, 110, 110), border = null) {
            row(cell(""), cell(t("Tax", "कर"), "right"), cell("{{tax}}", "right"))
            row(cell(""), cell(t("Total", "कुल राशि"), "right", bold = true, color = NAVY, fill = SOFT), cell("₹ {{total}}", "right", bold = true, color = NAVY, fill = SOFT))
        }
    }

    private fun TemplateBody.details(vararg rows: Pair<String, String>) {
        table(listOf(120, null), border = LINE) {
            rows.forEach { (label, value) -> row(cell(label, bold = true, fill = SOFT, color = NAVY, size = 11), cell(value)) }
        }
    }

    val all = listOf(
        Template("formal", TemplateCategory.LETTERS, "Application", "प्रार्थना पत्र", "For any office or officer", "किसी भी कार्यालय या अधिकारी के लिए") {
            p("To,", "सेवा में,", after = 2)
            p("{{officer}},", "{{officer}} महोदय / महोदया,", after = 2)
            p("{{office}},", "{{office}},", after = 2)
            p("{{officeAddress}}", "{{officeAddress}}", after = 14)
            subject("{{subject}}", "{{subject}}")
            sirMadam()
            p("With due respect, I, {{name}}, resident of {{address}}, wish to bring the following matter to your kind attention.", "सविनय निवेदन है कि मैं, {{name}}, निवासी {{address}}, आपका ध्यान निम्नलिखित विषय की ओर आकर्षित करना चाहता / चाहती हूँ।", align = "justify")
            p("{{request}}", "{{request}}", align = "justify")
            p("I therefore request you to {{prayer}}. I shall be highly obliged.", "अतः श्रीमान / श्रीमती से विनम्र निवेदन है कि {{prayer}}। आपकी अति कृपा होगी।", align = "justify")
            p("Thank you.", "धन्यवाद।")
            datePlace()
            sign("Yours faithfully,", "भवदीय / भवदीया,", "Mobile: {{contact}}" to "मोबाइल: {{contact}}")
        },
        Template("school", TemplateCategory.SCHOOL, "School leave", "स्कूल से छुट्टी", "Leave application to the principal", "प्रधानाचार्य को छुट्टी का आवेदन") {
            p("To,", "सेवा में,", after = 2)
            p("The Principal,", "प्रधानाचार्य महोदय / महोदया,", after = 2)
            p("{{school}},", "{{school}},", after = 2)
            p("{{schoolAddress}}", "{{schoolAddress}}", after = 14)
            subject("Leave application for {{days}} day(s)", "{{days}} दिन के अवकाश के लिए प्रार्थना पत्र")
            sirMadam()
            p("I beg to state that I am {{name}}, a student of class {{class}} of your school. {{reason}} For this reason I will not be able to attend school from {{from}} to {{to}}.", "सविनय निवेदन है कि मैं, {{name}}, आपके विद्यालय की कक्षा {{class}} में अध्ययनरत हूँ। {{reason}} इस कारण दिनांक {{from}} से {{to}} तक मेरा विद्यालय में उपस्थित होना संभव नहीं है।", align = "justify")
            p("I will complete the lessons and homework of these days soon after I return.", "इन दिनों का छूटा हुआ पाठ एवं गृहकार्य लौटने के बाद शीघ्र पूरा कर लिया जाएगा।", align = "justify")
            p("I therefore request you to kindly grant me leave for {{days}} day(s). I shall be highly obliged.", "अतः श्रीमान / श्रीमती से विनम्र प्रार्थना है कि मुझे {{days}} दिन का अवकाश प्रदान करने की कृपा करें। आपकी अति कृपा होगी।", align = "justify")
            p("Thank you.", "धन्यवाद।")
            p("Date: {{date}}", "दिनांक: {{date}}")
            sign("Yours obediently,", "आपका / आपकी आज्ञाकारी विद्यार्थी,", "Class: {{class}}" to "कक्षा: {{class}}", "Roll number: {{roll}}" to "अनुक्रमांक: {{roll}}")
            p("Parent's / guardian's signature: ______________________", "अभिभावक के हस्ताक्षर: ______________________", before = true)
        },
        Template("college", TemplateCategory.SCHOOL, "College leave", "कॉलेज से छुट्टी", "Leave application to the head of department", "विभागाध्यक्ष को छुट्टी का आवेदन") {
            p("To,", "सेवा में,", after = 2)
            p("The Head of Department,", "विभागाध्यक्ष महोदय / महोदया,", after = 2)
            p("{{college}},", "{{college}},", after = 2)
            p("{{collegeAddress}}", "{{collegeAddress}}", after = 14)
            subject("Request for leave from {{from}} to {{to}}", "{{from}} से {{to}} तक अवकाश के लिए आवेदन")
            sirMadam()
            p("With due respect, I, {{name}}, am a student of {{course}} (roll number {{roll}}) in your department. {{reason}} I will therefore be unable to attend classes from {{from}} to {{to}}.", "सविनय निवेदन है कि मैं, {{name}}, आपके विभाग में {{course}} (अनुक्रमांक {{roll}}) में अध्ययनरत हूँ। {{reason}} इस कारण दिनांक {{from}} से {{to}} तक मेरा कक्षाओं में उपस्थित होना संभव नहीं है।", align = "justify")
            p("I will take the notes from my classmates and submit all pending assignments and practical work after my return, so that my studies are not affected.", "लौटने के बाद सहपाठियों से नोट्स लेकर सभी लंबित असाइनमेंट एवं प्रायोगिक कार्य पूरे कर लिए जाएँगे, ताकि पढ़ाई प्रभावित न हो।", align = "justify")
            p("I request you to kindly grant me leave for this period and consider my attendance sympathetically.", "अतः निवेदन है कि मुझे उक्त अवधि का अवकाश प्रदान करने तथा उपस्थिति के विषय में सहानुभूतिपूर्वक विचार करने की कृपा करें।", align = "justify")
            p("Thank you.", "धन्यवाद।")
            p("Date: {{date}}", "दिनांक: {{date}}")
            sign("Yours sincerely,", "भवदीय / भवदीया,", "Mobile: {{contact}}" to "मोबाइल: {{contact}}")
        },
        Template("assignment", TemplateCategory.SCHOOL, "Assignment cover", "असाइनमेंट कवर", "Front page for a project or file", "प्रोजेक्ट या फ़ाइल का पहला पेज") {
            table(listOf(null), border = NAVY, thick = true) {
                row(
                    cell(
                        t("\n{{institute}}\n\n\n\n{{kind}}\n\n{{subject}}\n\n{{topic}}\n\n\n", "\n{{institute}}\n\n\n\n{{kind}}\n\n{{subject}}\n\n{{topic}}\n\n\n"),
                        "center", bold = true, size = 20, color = NAVY,
                    ),
                )
            }
            p("", "", after = 10)
            table(listOf(null, null), border = LINE) {
                row(cell(t("Submitted by", "प्रस्तुतकर्ता"), bold = true, color = NAVY, fill = SOFT), cell(t("Submitted to", "प्राप्तकर्ता"), bold = true, color = NAVY, fill = SOFT))
                row(
                    cell(t("**{{name}}**\n{{course}}\nRoll number: {{roll}}", "**{{name}}**\n{{course}}\nअनुक्रमांक: {{roll}}")),
                    cell(t("**{{teacher}}**\nDate: {{date}}", "**{{teacher}}**\nदिनांक: {{date}}")),
                )
            }
        },
        Template("bank", TemplateCategory.LETTERS, "Bank letter", "बैंक को पत्र", "Any request to your branch manager", "शाखा प्रबंधक से कोई भी निवेदन") {
            p("To,", "सेवा में,", after = 2)
            p("The Branch Manager,", "शाखा प्रबंधक महोदय / महोदया,", after = 2)
            p("{{bank}},", "{{bank}},", after = 2)
            p("{{branch}}", "{{branch}}", after = 14)
            subject("{{subject}}", "{{subject}}")
            sirMadam()
            p("With due respect, I, {{name}}, hold an account in your branch. The last four digits of my account number are {{account}}.", "सविनय निवेदन है कि मैं, {{name}}, आपकी शाखा का / की खाताधारक हूँ। मेरे खाता क्रमांक के अंतिम चार अंक {{account}} हैं।", align = "justify")
            p("{{request}}", "{{request}}", align = "justify")
            p("If any form or document is required for this, kindly inform me on the mobile number given below. I shall be obliged for early action.", "इस संबंध में किसी प्रपत्र या दस्तावेज़ की आवश्यकता हो तो कृपया नीचे दिए मोबाइल नंबर पर सूचित करें। शीघ्र कार्रवाई के लिए आपकी अति कृपा होगी।", align = "justify")
            p("Thank you.", "धन्यवाद।")
            p("Date: {{date}}", "दिनांक: {{date}}")
            sign("Yours faithfully,", "भवदीय / भवदीया,", "Mobile: {{contact}}" to "मोबाइल: {{contact}}", "{{address}}" to "{{address}}")
        },
        Template("electricity", TemplateCategory.LETTERS, "Electricity complaint", "बिजली की शिकायत", "Fault, supply or bill problem", "खराबी, सप्लाई या बिल की समस्या") {
            p("To,", "सेवा में,", after = 2)
            p("The Junior Engineer,", "कनिष्ठ अभियंता महोदय / महोदया,", after = 2)
            p("{{office}},", "{{office}},", after = 2)
            p("{{officeAddress}}", "{{officeAddress}}", after = 14)
            subject("Complaint about {{problem}}", "{{problem}} की शिकायत")
            sirMadam()
            p("I wish to bring to your notice that this problem has continued since {{since}} at the connection given below.", "आपका ध्यान इस ओर आकर्षित करना है कि नीचे दिए गए विद्युत कनेक्शन पर {{since}} से यह समस्या बनी हुई है।", align = "justify")
            p("{{details}}", "{{details}}", align = "justify")
            details(
                t("Consumer number", "उपभोक्ता संख्या") to "{{consumer}}",
                t("Address", "पता") to "{{address}}",
                t("Mobile", "मोबाइल") to "{{contact}}",
            )
            p("I therefore request you to have the matter examined without delay, resolve it permanently and inform me of the action taken.", "अतः निवेदन है कि मामले की अविलंब जाँच कराकर स्थायी समाधान करने तथा की गई कार्रवाई से मुझे अवगत कराने की कृपा करें।", align = "justify")
            p("Date: {{date}}", "दिनांक: {{date}}")
            sign("Yours faithfully,", "भवदीय / भवदीया,")
        },
        Template("office", TemplateCategory.OFFICE, "Office letter", "कार्यालय का पत्र", "Letter on company letterhead", "कंपनी के लेटरहेड पर पत्र") {
            p("{{company}}", "{{company}}", align = "center", size = 19, bold = true, color = NAVY, after = 2)
            p("{{companyAddress}}  •  {{contact}}  •  {{email}}", "{{companyAddress}}  •  {{contact}}  •  {{email}}", align = "center", size = 10, color = GREY, after = 6)
            rule(NAVY)
            plainTable { row(cell(t("Ref. no.: {{number}}", "पत्रांक: {{number}}")), cell(t("Date: {{date}}", "दिनांक: {{date}}"), "right")) }
            p("To,", "सेवा में,", after = 2)
            p("{{recipient}},", "{{recipient}},", after = 2)
            p("{{recipientRole}}", "{{recipientRole}}", after = 14)
            subject("{{subject}}", "{{subject}}")
            sirMadam()
            p("{{message}}", "{{message}}", align = "justify")
            p("We look forward to your positive response.", "आपके सकारात्मक उत्तर की प्रतीक्षा रहेगी।")
            sign("For {{company}},", "{{company}} की ओर से,", "{{role}}" to "{{role}}")
        },
        Template("cover", TemplateCategory.CAREER, "Job application", "नौकरी के लिए आवेदन", "Cover letter to send with a resume", "रेज़्यूमे के साथ भेजने का पत्र") {
            p("{{name}}", "{{name}}", size = 20, bold = true, color = NAVY, after = 2)
            p("{{contact}}  •  {{email}}", "{{contact}}  •  {{email}}", size = 10, color = GREY, after = 6)
            rule(NAVY)
            p("Date: {{date}}", "दिनांक: {{date}}")
            p("To,", "सेवा में,", after = 2)
            p("The HR Manager,", "मानव संसाधन प्रबंधक,", after = 2)
            p("{{company}}", "{{company}}", after = 14)
            subject("Application for the post of {{position}}", "{{position}} पद के लिए आवेदन")
            sirMadam()
            p("I wish to apply for the post of {{position}} in your organisation. I believe my abilities match the needs of this post.", "मैं आपकी संस्था में {{position}} पद के लिए अपना आवेदन प्रस्तुत कर रहा / रही हूँ। मुझे विश्वास है कि मेरी योग्यता इस पद की आवश्यकताओं के अनुरूप है।", align = "justify")
            p("{{experience}}", "{{experience}}", align = "justify")
            p("{{achievement}}", "{{achievement}}", align = "justify")
            p("My resume is enclosed for your consideration. I would be grateful for the opportunity of an interview.", "मेरा रेज़्यूमे आपके अवलोकन हेतु संलग्न है। साक्षात्कार का अवसर प्रदान करने पर मैं आपका आभारी रहूँगा / रहूँगी।", align = "justify")
            p("Thank you for your time.", "आपके समय के लिए धन्यवाद।")
            sign("Yours sincerely,", "भवदीय / भवदीया,")
        },
        Template("resume", TemplateCategory.CAREER, "Resume", "रेज़्यूमे", "One page, ready for any job", "एक पेज, हर नौकरी के लिए") {
            p("{{name}}", "{{name}}", size = 26, bold = true, color = NAVY, after = 2)
            p("{{contact}}  •  {{email}}  •  {{address}}", "{{contact}}  •  {{email}}  •  {{address}}", size = 10, color = GREY, after = 12)
            section("PROFILE", "परिचय")
            p("{{summary}}", "{{summary}}", after = 12)
            section("WORK EXPERIENCE", "काम का अनुभव")
            plainTable { row(cell("**{{jobTitle}}**, {{employer}}"), cell("{{jobDates}}", "right", color = GREY)) }
            p("{{experience}}", "{{experience}}", after = 12)
            section("EDUCATION", "शिक्षा")
            table(listOf(null, null, 60, 64), border = LINE) {
                row(
                    cell(t("Qualification", "योग्यता"), bold = true, size = 10), cell(t("School / College", "विद्यालय / कॉलेज"), bold = true, size = 10),
                    cell(t("Year", "वर्ष"), "center", bold = true, size = 10), cell(t("Marks", "अंक"), "center", bold = true, size = 10),
                )
                row(cell("{{qualification}}"), cell("{{institute}}"), cell("{{year}}", "center"), cell("{{marks}}", "center"))
                row(cell(""), cell(""), cell(""), cell(""))
            }
            section("SKILLS", "कौशल")
            p("{{skills}}", "{{skills}}", after = 12)
            section("LANGUAGES", "भाषाएँ")
            p("{{languages}}", "{{languages}}")
        },
        Template("resignation", TemplateCategory.CAREER, "Resignation", "इस्तीफ़ा", "Leave a job politely, with notice", "नोटिस के साथ नौकरी छोड़ने का पत्र") {
            p("Date: {{date}}", "दिनांक: {{date}}")
            p("To,", "सेवा में,", after = 2)
            p("{{recipient}},", "{{recipient}},", after = 2)
            p("{{recipientRole}},", "{{recipientRole}},", after = 2)
            p("{{company}}", "{{company}}", after = 14)
            subject("Resignation from the post of {{role}}", "{{role}} पद से त्यागपत्र")
            sirMadam()
            p("Please accept this letter as my formal resignation from the post of {{role}} at {{company}}. {{reason}}", "कृपया इस पत्र को {{company}} में {{role}} पद से मेरा औपचारिक त्यागपत्र स्वीकार करें। {{reason}}", align = "justify")
            p("As per the notice period, my last working day will be {{lastDay}}.", "नोटिस अवधि के अनुसार मेरा अंतिम कार्य दिवस {{lastDay}} होगा।", align = "justify")
            p("Until then I will complete my pending work and hand over all responsibilities, files and company property properly. I am sincerely thankful for the guidance, cooperation and learning I received here.", "तब तक मैं अपने लंबित कार्य पूरे कर सभी ज़िम्मेदारियाँ, फ़ाइलें एवं कंपनी की संपत्ति विधिवत सौंप दूँगा / दूँगी। यहाँ मिले मार्गदर्शन, सहयोग और सीखने के अवसर के लिए मैं हृदय से आभारी हूँ।", align = "justify")
            p("Kindly accept my resignation, settle my dues and issue my relieving letter and experience certificate.", "कृपया मेरा त्यागपत्र स्वीकार कर बकाया भुगतान का निपटारा करने तथा कार्यमुक्ति पत्र एवं अनुभव प्रमाण पत्र जारी करने की कृपा करें।", align = "justify")
            sign("Yours sincerely,", "भवदीय / भवदीया,", "{{role}}" to "{{role}}", "Mobile: {{contact}}" to "मोबाइल: {{contact}}")
        },
        Template("experience", TemplateCategory.CAREER, "Experience certificate", "अनुभव प्रमाण पत्र", "Given by a company to its employee", "कंपनी की ओर से कर्मचारी के लिए") {
            p("{{company}}", "{{company}}", align = "center", size = 19, bold = true, color = NAVY, after = 2)
            p("{{companyAddress}}", "{{companyAddress}}", align = "center", size = 10, color = GREY, after = 6)
            rule(NAVY)
            p("Date: {{date}}", "दिनांक: {{date}}", align = "right", after = 20)
            p("EXPERIENCE CERTIFICATE", "अनुभव प्रमाण पत्र", align = "center", size = 17, bold = true, after = 4)
            p("To whom it may concern", "जिस किसी से संबंधित हो", align = "center", color = GREY, after = 20)
            p("This is to certify that **{{employee}}** worked with {{company}} as **{{jobTitle}}** from {{from}} to {{to}}.", "प्रमाणित किया जाता है कि **{{employee}}** ने {{company}} में **{{jobTitle}}** के पद पर {{from}} से {{to}} तक काम किया।", align = "justify")
            p("During this period the employee's conduct was good, and all assigned duties were carried out with sincerity, honesty and skill. The employee has no dues pending with the organisation.", "इस अवधि में इनका आचरण उत्तम रहा और इन्होंने सौंपे गए सभी दायित्व निष्ठा, ईमानदारी एवं कुशलता से निभाए। संस्था का इन पर कोई बकाया नहीं है।", align = "justify")
            p("This certificate is issued at the employee's own request. We wish them every success in the future.", "यह प्रमाण पत्र इनके स्वयं के अनुरोध पर जारी किया जा रहा है। हम इनके उज्ज्वल भविष्य की कामना करते हैं।", align = "justify", after = 30)
            p("For {{company}},", "{{company}} की ओर से,", align = "right", after = 26)
            p("(Signature and stamp)", "(हस्ताक्षर और मुहर)", align = "right", color = GREY, size = 10, after = 2)
            p("**{{signatory}}**", "**{{signatory}}**", align = "right")
        },
        Template("biodata", TemplateCategory.PERSONAL, "Biodata", "बायोडाटा", "Personal and family details", "निजी और परिवार की जानकारी") {
            p("BIODATA", "बायोडाटा", align = "center", size = 20, bold = true, color = NAVY, after = 14)
            section("Personal details", "निजी जानकारी")
            details(
                t("Name", "नाम") to "{{name}}",
                t("Date of birth", "जन्म तिथि") to "{{birth}}",
                t("Height", "कद") to "{{height}}",
                t("Education", "शिक्षा") to "{{qualification}}",
                t("Occupation", "व्यवसाय") to "{{work}}",
                t("Languages", "भाषाएँ") to "{{languages}}",
                t("Interests", "रुचियाँ") to "{{hobbies}}",
            )
            section("Family details", "परिवार की जानकारी")
            details(
                t("Father", "पिता") to "{{father}}",
                t("Mother", "माता") to "{{mother}}",
                t("Family", "परिवार") to "{{family}}",
            )
            section("Contact", "संपर्क")
            details(
                t("Mobile", "मोबाइल") to "{{contact}}",
                t("Address", "पता") to "{{address}}",
            )
        },
        Template("declaration", TemplateCategory.PERSONAL, "Self declaration", "स्व-घोषणा पत्र", "Signed statement of facts", "तथ्यों की हस्ताक्षर सहित घोषणा") {
            p("SELF DECLARATION", "स्व-घोषणा पत्र", align = "center", size = 18, bold = true, after = 22)
            p("I, **{{name}}**, son / daughter of {{father}}, resident of {{address}}, make the following declaration.", "मैं, **{{name}}**, पुत्र / पुत्री {{father}}, निवासी {{address}}, यह घोषणा करता / करती हूँ।", align = "justify")
            p("I solemnly declare that {{statement}}", "मैं सत्यनिष्ठा से घोषणा करता / करती हूँ कि {{statement}}", align = "justify")
            p("The information given above is true to the best of my knowledge and belief. Nothing has been hidden. I will be responsible if any part of it is found to be false.", "ऊपर दी गई जानकारी मेरे ज्ञान और विश्वास के अनुसार सत्य है। इसमें कुछ भी छिपाया नहीं गया है। कोई जानकारी गलत पाई गई तो इसकी ज़िम्मेदारी मेरी होगी।", align = "justify", after = 20)
            datePlace()
            sign("Declared by,", "घोषणाकर्ता,", "Mobile: {{contact}}" to "मोबाइल: {{contact}}")
        },
        Template("rent", TemplateCategory.PERSONAL, "Rent receipt", "किराए की रसीद", "Monthly proof of rent paid", "हर महीने के किराए का सबूत") {
            table(listOf(null, null), border = null) {
                row(
                    cell(t("RENT RECEIPT", "किराए की रसीद"), bold = true, size = 19, color = NAVY),
                    cell(t("No.: {{number}}\nDate: {{date}}", "क्रमांक: {{number}}\nदिनांक: {{date}}"), "right"),
                )
            }
            rule(NAVY)
            p("Received **₹ {{amount}}** ({{words}}) from **{{tenant}}** as rent for the place given below.", "**{{tenant}}** से नीचे दी गई जगह के किराए के रूप में **₹ {{amount}}** ({{words}}) प्राप्त हुए।", align = "justify", after = 12)
            details(
                t("Rented place", "किराए की जगह") to "{{property}}",
                t("Rent period", "किराए की अवधि") to t("{{from}} to {{to}}", "{{from}} से {{to}} तक"),
                t("Paid by", "भुगतान का तरीका") to "{{mode}}",
                t("Landlord", "मकान मालिक") to "{{landlord}}",
            )
            p("(Landlord's signature)", "(मकान मालिक के हस्ताक्षर)", align = "right", color = GREY, size = 10, before = true, after = 2)
            p("**{{landlord}}**", "**{{landlord}}**", align = "right")
        },
        Template("notice", TemplateCategory.OFFICE, "Notice", "सूचना", "For a notice board or group", "नोटिस बोर्ड या समूह के लिए") {
            p("{{organization}}", "{{organization}}", align = "center", size = 18, bold = true, color = NAVY, after = 6)
            rule(NAVY)
            p("NOTICE", "सूचना", align = "center", size = 22, bold = true, after = 6)
            p("Date: {{date}}", "दिनांक: {{date}}", align = "right")
            p("**{{subject}}**", "**{{subject}}**", align = "center", size = 14, after = 12)
            p("{{announcement}}", "{{announcement}}", align = "justify", after = 14)
            details(
                t("When", "कब") to "{{when}}",
                t("Where", "कहाँ") to "{{where}}",
                t("Contact", "संपर्क") to "{{contact}}",
            )
            p("(Signature)", "(हस्ताक्षर)", align = "right", color = GREY, size = 10, before = true, after = 2)
            p("**{{signatory}}**", "**{{signatory}}**", align = "right")
        },
        Template("meeting", TemplateCategory.OFFICE, "Meeting notes", "बैठक का विवरण", "Decisions and who will do what", "फ़ैसले और किसे क्या करना है") {
            p("MEETING NOTES", "बैठक का विवरण", size = 20, bold = true, color = NAVY, after = 8)
            details(
                t("About", "विषय") to "{{meeting}}",
                t("Date", "दिनांक") to "{{date}}",
                t("Place", "स्थान") to "{{place}}",
                t("Present", "उपस्थित") to "{{attendees}}",
            )
            section("Discussion", "चर्चा")
            p("{{discussion}}", "{{discussion}}", after = 12)
            section("Decisions", "फ़ैसले")
            p("{{decisions}}", "{{decisions}}", after = 12)
            section("Next steps", "आगे के काम")
            table(listOf(34, null, 90, 84), border = LINE) {
                row(
                    cell(t("No.", "क्र."), "center", bold = true, size = 10), cell(t("Work", "काम"), bold = true, size = 10),
                    cell(t("Who", "कौन"), bold = true, size = 10), cell(t("By when", "कब तक"), bold = true, size = 10),
                )
                for (n in 1..4) row(cell("$n", "center"), cell(""), cell(""), cell(""))
            }
            p("**Next meeting:** {{nextMeeting}}", "**अगली बैठक:** {{nextMeeting}}")
        },
        Template("agreement", TemplateCategory.BUSINESS, "Agreement", "समझौता पत्र", "Simple draft between two parties", "दो पक्षों के बीच सादा मसौदा") {
            p("AGREEMENT", "समझौता पत्र", align = "center", size = 20, bold = true, after = 14)
            p("This agreement is made on {{date}} at {{place}} between:", "यह समझौता {{date}} को {{place}} में इनके बीच किया गया:")
            table(listOf(null, null), border = LINE) {
                row(cell(t("First party", "प्रथम पक्ष"), bold = true, color = NAVY, fill = SOFT), cell(t("Second party", "द्वितीय पक्ष"), bold = true, color = NAVY, fill = SOFT))
                row(cell("{{firstParty}}"), cell("{{secondParty}}"))
            }
            p("**1. Purpose**", "**1. उद्देश्य**", after = 2)
            p("{{purpose}}", "{{purpose}}", align = "justify")
            p("**2. Responsibilities**", "**2. ज़िम्मेदारियाँ**", after = 2)
            p("{{duties}}", "{{duties}}", align = "justify")
            p("**3. Payment and time**", "**3. भुगतान और समय**", after = 2)
            p("{{terms}}", "{{terms}}", align = "justify")
            p("**4. Ending the agreement**", "**4. समझौता खत्म करना**", after = 2)
            p("{{ending}}", "{{ending}}", align = "justify", after = 14)
            table(listOf(null, null), border = LINE) {
                row(
                    cell(t("\n\nFirst party's signature", "\n\nप्रथम पक्ष के हस्ताक्षर"), "center"),
                    cell(t("\n\nSecond party's signature", "\n\nद्वितीय पक्ष के हस्ताक्षर"), "center"),
                )
                row(cell(t("Witness 1:\n", "गवाह 1:\n")), cell(t("Witness 2:\n", "गवाह 2:\n")))
            }
            p("This is a general draft, not legal advice. Take proper advice before signing.", "यह सामान्य मसौदा है, कानूनी सलाह नहीं। हस्ताक्षर से पहले उचित सलाह लें।", size = 9, color = GREY, align = "center")
        },
        Template("invoice", TemplateCategory.BUSINESS, "Bill / Invoice", "बिल / इनवॉइस", "Items, tax and total in a table", "सामान, कर और कुल राशि की टेबल") {
            businessHead("INVOICE", "बिल")
            rule(NAVY)
            table(listOf(null, null), border = null) {
                row(
                    cell(t("**Bill to**\n{{client}}\n{{clientAddress}}", "**ग्राहक**\n{{client}}\n{{clientAddress}}")),
                    cell(t("**Payment due by**\n{{due}}", "**भुगतान की तारीख**\n{{due}}"), "right"),
                )
            }
            itemsTable()
            totals()
            p("**Payment details**", "**भुगतान का विवरण**", after = 2)
            p("{{payment}}", "{{payment}}", after = 24)
            p("For {{business}}", "{{business}} की ओर से", align = "right", after = 24)
            p("(Signature)", "(हस्ताक्षर)", align = "right", color = GREY, size = 10)
        },
        Template("quotation", TemplateCategory.BUSINESS, "Quotation", "कोटेशन", "Prices offered to a customer", "ग्राहक को दिए गए दाम") {
            businessHead("QUOTATION", "कोटेशन")
            rule(NAVY)
            table(listOf(null, null), border = null) {
                row(
                    cell(t("**Prepared for**\n{{client}}\n{{clientAddress}}", "**ग्राहक**\n{{client}}\n{{clientAddress}}")),
                    cell(t("**Valid until**\n{{validUntil}}", "**कब तक मान्य**\n{{validUntil}}"), "right"),
                )
            }
            itemsTable()
            totals()
            p("**Terms**", "**शर्तें**", after = 2)
            p("{{terms}}", "{{terms}}", after = 24)
            table(listOf(null, null), border = null) {
                row(
                    cell(t("Accepted by customer\n\n(Signature)", "ग्राहक की स्वीकृति\n\n(हस्ताक्षर)")),
                    cell(t("For {{business}}\n\n(Signature)", "{{business}} की ओर से\n\n(हस्ताक्षर)"), "right"),
                )
            }
        },
    )
}
