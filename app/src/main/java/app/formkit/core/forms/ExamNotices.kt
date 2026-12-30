package app.formkit.core.forms

import androidx.annotation.StringRes
import app.formkit.R

/** What only a person can see in a finished file. [site] is its name in docs/site/rules.json, which SiteRulesTest compares. */
enum class Look(val site: String, @StringRes val text: Int) {
    RecentColour("recentColour", R.string.look_recent_colour),
    LightBackground("lightBackground", R.string.look_light_background),
    NoCapDarkGlasses("noCapDarkGlasses", R.string.look_no_cap_dark_glasses),
    StraightLook("straightLook", R.string.look_straight_look),
    WhiteBest("whiteBest", R.string.look_white_best),
    NoShadowRedEye("noShadowRedEye", R.string.look_no_shadow_red_eye),
    BlackInkWhitePaper("blackInkWhitePaper", R.string.look_black_ink_white_paper),
    NotCapitals("notCapitals", R.string.look_not_capitals),
    Clear("clear", R.string.look_clear),
    LeftThumb("leftThumb", R.string.look_left_thumb),
    ThumbInk("thumbInk", R.string.look_thumb_ink),
    OwnHandEnglish("ownHandEnglish", R.string.look_own_hand_english),
    NoticeWords("noticeWords", R.string.look_notice_words),
    Readable("readable", R.string.look_readable),
    SixByTwo("sixByTwo", R.string.look_six_by_two),
    NotBlurredTiny("notBlurredTiny", R.string.look_not_blurred_tiny),
    JoinedHand("joinedHand", R.string.look_joined_hand),
    WholeSignature("wholeSignature", R.string.look_whole_signature),
    ValidCertificate("validCertificate", R.string.look_valid_certificate),
    PlainWhite("plainWhite", R.string.look_plain_white),
    FaceThreeQuarters("faceThreeQuarters", R.string.look_face_three_quarters),
    EarsStraight("earsStraight", R.string.look_ears_straight),
    NoShadowGlare("noShadowGlare", R.string.look_no_shadow_glare),
    ThreeSignatures("threeSignatures", R.string.look_three_signatures),
    BlackInkNoLines("blackInkNoLines", R.string.look_black_ink_no_lines),
    NotTurned("notTurned", R.string.look_not_turned),
    White("white", R.string.look_white),
    FaceEighty("faceEighty", R.string.look_face_eighty),
    AfterJanuary("afterJanuary", R.string.look_after_january),
    BothHands("bothHands", R.string.look_both_hands),
}

/**
 * One recruitment notice: which year's rules these are, where they were read, and when that was last
 * confirmed. The rules themselves are the [form]'s, because the notices listed here share them.
 */
data class ExamNotice(
    val id: String,
    val form: ExamForm,
    val name: String,
    /** The notice's own reference, or null when it prints none. */
    val number: String?,
    val title: String,
    /** yyyy-MM-dd, or yyyy-MM when the notice gives no day. */
    val date: String,
    val url: String,
    /** When it was last opened again and still said the same. Null when the site didn't allow it. */
    val confirmed: String?,
    /** Other words people search it by. */
    val find: String,
    /** The notice gives two sizes for the signature. */
    val twoSignatureSizes: Boolean = false,
) {
    /** True when every word of [query] is in the exam's name, number or usual names. */
    fun matches(query: String): Boolean {
        val text = "$name ${number.orEmpty()} $title $find".lowercase()
        return query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }.all { it in text }
    }

    companion object {
        val all: List<ExamNotice> = listOf(
            ExamNotice(
                "ibps-clerk-2026", ExamForm.Ibps, "IBPS Clerk 2026", "CRP CSA-XVI",
                "IBPS Clerk notice, CRP CSA-XVI", "2026-08-01",
                "https://www.ibps.in/wp-content/uploads/Notification_CRP_CSA_XVI-Final.pdf",
                confirmed = "2026-12-29", find = "bank clerk csa customer service associate",
            ),
            ExamNotice(
                "ibps-po-2026", ExamForm.Ibps, "IBPS PO 2026", "CRP PO/MT-XVI",
                "IBPS PO notice, CRP PO/MT-XVI", "2026-06-30",
                "https://www.ibps.in/wp-content/uploads/Detailed-Notification_CRP-PO-XVI_Final_V1_30.06.2026.pdf",
                confirmed = "2026-12-29", find = "bank po mt officer",
            ),
            ExamNotice(
                "ibps-rrb-2026", ExamForm.Ibps, "IBPS RRB 2026", "CRP RRBs-XV",
                "IBPS RRB notice, CRP RRBs-XV", "2026-09-01",
                "https://www.ibps.in/wp-content/uploads/CRP-RRBs-XV-notification.pdf",
                confirmed = "2026-12-29", find = "bank gramin regional rural office assistant clerk officer scale",
            ),
            ExamNotice(
                "sbi-clerk-2026", ExamForm.Sbi, "SBI Clerk 2026", "CRPD/CR/2026-27/17",
                "SBI Clerk notice, CRPD/CR/2026-27/17", "2026-08",
                "https://sbi.bank.in/webfiles/uploads/files_2627/08/JA_2026_Detailed_Advt_Eng.pdf",
                confirmed = "2026-12-29", find = "state bank clerk ja junior associate",
            ),
            ExamNotice(
                "sbi-po-2026", ExamForm.Sbi, "SBI PO 2026", null,
                "SBI PO application instructions", "2026-06",
                "https://ibpsreg.ibps.in/sbipojun26/uploads/loadpdf.php?file=k7m5p+fQ15e7vNTj0NPa2JucmdWyp5rXppSo3aRx&t=zLjIrOLC1Ni005njxc8%3D",
                confirmed = "2026-12-29", find = "state bank po probationary officer",
            ),
            ExamNotice(
                "ssc-cgl-2026", ExamForm.Ssc, "SSC CGL 2026", "HQ-C11018/1/2026-C-1",
                "SSC CGL 2026 notice", "2026-05-21",
                "https://ssc.gov.in/api/attachment/uploads/masterData/NoticeBoards/Notice_of_adv_cgl_2026.pdf",
                confirmed = "2026-12-29", find = "staff selection commission graduate cgl", twoSignatureSizes = true,
            ),
            ExamNotice(
                "ssc-chsl-2026", ExamForm.Ssc, "SSC CHSL 2026", "HQ-C1102/5/2026-C-1",
                "SSC CHSL 2026 notice", "2026-09-07",
                "https://ssc.gov.in/api/attachment/uploads/masterData/NoticeBoards/Notice_of_adv_chsl_2026.pdf",
                confirmed = "2026-12-29", find = "staff selection commission 12th chsl ldc", twoSignatureSizes = true,
            ),
            ExamNotice(
                "ssc-capf-2026", ExamForm.Ssc, "SSC CPO (SI) 2026", null,
                "SSC notice for SI in Delhi Police and CAPFs", "2026-09-10",
                "https://ssc.gov.in/api/attachment/uploads/masterData/NoticeBoards/Notice_of_adv_capf_2026.pdf",
                confirmed = "2026-12-29", find = "staff selection commission cpo si sub inspector delhi police capf", twoSignatureSizes = true,
            ),
            ExamNotice(
                "ssc-je-2026", ExamForm.Ssc, "SSC JE 2026", "HQ-C-3019/1/2026-C-3",
                "SSC JE 2026 notice", "2026-09-02",
                "https://ssc.gov.in/api/attachment/uploads/masterData/NoticeBoards/Notice_of_adv_je_2026.pdf",
                confirmed = "2026-12-29", find = "staff selection commission junior engineer",
            ),
            ExamNotice(
                "ssc-steno-2026", ExamForm.Ssc, "SSC Stenographer 2026", "E/13/2026-C-2",
                "SSC Stenographer 2026 notice", "2026-04-24",
                "https://ssc.gov.in/api/attachment/uploads/masterData/NoticeBoards/Notice_of_adv_steno_2026.pdf",
                confirmed = "2026-12-29", find = "staff selection commission stenographer",
            ),
            ExamNotice(
                "rrb-ntpc-2026", ExamForm.Railway, "RRB NTPC Graduate 2026", "CEN 06/2026",
                "RRB NTPC Graduate notice, CEN 06/2026", "2026-10-07",
                "https://rrb.indianrailways.gov.in/-/image/1791375679144CEN_06_2026_NTPC_G.pdf/examsDocuments",
                confirmed = null, find = "railway rrb ntpc station master goods guard clerk graduate",
            ),
            ExamNotice(
                "rrb-station-master-2026", ExamForm.Railway, "RRB Station Master 2026", "CEN 08/2026",
                "RRB Station Master notice, CEN 08/2026", "2026-10",
                "https://rrb.indianrailways.gov.in/-/image/1793016771817CEN_08_2026_StationMaster.pdf/examsDocuments",
                confirmed = null, find = "railway rrb ntpc station master",
            ),
            ExamNotice(
                "upsc-2026", ExamForm.Upsc, "UPSC exams 2026-27", null,
                "UPSC photo and signature instructions", "2026-02",
                "https://upsconline.nic.in/caf/assets/PDF/instruction-photo-signature-upload-upsc.pdf",
                confirmed = "2026-12-29", find = "civil services ias nda cds",
            ),
            ExamNotice(
                "neet-ug-2026", ExamForm.Neet, "NEET UG 2026", null,
                "NEET (UG) 2026 bulletin", "2026-02",
                "https://cdnbbsr.s3waas.gov.in/s37bc1ec1d9c3426357e69acd5bf320061/uploads/2026/02/202602231394640855.pdf",
                confirmed = "2026-12-29", find = "medical mbbs nta doctor",
            ),
        )

        fun of(form: ExamForm): List<ExamNotice> = all.filter { it.form == form }

        fun byId(id: String?): ExamNotice? = all.firstOrNull { it.id == id }
    }
}
