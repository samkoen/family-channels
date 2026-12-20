package com.familychannels.ui.i18n

data class Strings(
    val appName: String,
    val enterCode: String,
    val continueLabel: String,
    val chooseProfile: String,
    val leave: String,
    val channels: String,
    val videos: String,
    val timeLeft: String,
    val timeOver: String,
    val language: String,
    val joinHint: String,
    val back: String,
    val loading: String,
    val serverWaking: String,
    val serverWakingHint: String,
    val networkError: String,
    val familyNotFound: String,
    val loadFailed: String,
    val childPin: String,
    val invalidChildPin: String,
    val moreVideos: String,
)

object AppStrings {
    val supported = listOf("fr", "en", "he")

    fun of(lang: String): Strings = when (normalize(lang)) {
        "en" -> en
        "he" -> he
        else -> fr
    }

    fun normalize(lang: String): String =
        lang.lowercase().takeIf { it in supported } ?: "fr"

    fun next(lang: String): String {
        val current = normalize(lang)
        val index = supported.indexOf(current)
        return supported[(index + 1) % supported.size]
    }

    fun isRtl(lang: String): Boolean = normalize(lang) == "he"

    fun Strings.messageForError(code: String?): String = when (code) {
        "timeout_server_waking" -> serverWaking
        "network_error" -> networkError
        "family_not_found", "invalid_code" -> familyNotFound
        "invalid_child_pin" -> invalidChildPin
        "load_failed", "join_failed", "session_failed" -> loadFailed
        null -> loadFailed
        else -> if (code.startsWith("server_error_")) loadFailed else code
    }

    private val fr = Strings(
        appName = "Family Channels",
        enterCode = "Code famille",
        continueLabel = "Continuer",
        chooseProfile = "Qui regarde ?",
        leave = "Quitter",
        channels = "Chaînes",
        videos = "Vidéos",
        timeLeft = "%d min restantes",
        timeOver = "Temps écoulé pour aujourd’hui",
        language = "Langue",
        joinHint = "Entre ton code famille pour voir tes chaînes.",
        back = "Retour",
        loading = "Chargement…",
        serverWaking = "Le serveur démarre…",
        serverWakingHint = "Cela peut prendre jusqu’à une minute.",
        networkError = "Pas de connexion. Réessaie.",
        familyNotFound = "Code famille introuvable.",
        loadFailed = "Chargement impossible. Réessaie.",
        childPin = "PIN du profil",
        invalidChildPin = "PIN incorrect.",
        moreVideos = "Plus de vidéos",
    )

    private val en = Strings(
        appName = "Family Channels",
        enterCode = "Family code",
        continueLabel = "Continue",
        chooseProfile = "Who is watching?",
        leave = "Leave",
        channels = "Channels",
        videos = "Videos",
        timeLeft = "%d min left",
        timeOver = "Time is up for today",
        language = "Language",
        joinHint = "Enter your family code to see your channels.",
        back = "Back",
        loading = "Loading…",
        serverWaking = "Server is waking up…",
        serverWakingHint = "This can take up to a minute.",
        networkError = "No connection. Try again.",
        familyNotFound = "Family code not found.",
        loadFailed = "Could not load. Try again.",
        childPin = "Profile PIN",
        invalidChildPin = "Incorrect PIN.",
        moreVideos = "More videos",
    )

    private val he = Strings(
        appName = "Family Channels",
        enterCode = "קוד משפחה",
        continueLabel = "המשך",
        chooseProfile = "מי צופה?",
        leave = "יציאה",
        channels = "ערוצים",
        videos = "סרטונים",
        timeLeft = "נותרו %d דק׳",
        timeOver = "הזמן להיום הסתיים",
        language = "שפה",
        joinHint = "הזינו את קוד המשפחה כדי לראות את הערוצים.",
        back = "חזרה",
        loading = "טוען…",
        serverWaking = "השרת מתעורר…",
        serverWakingHint = "זה עשוי לקחת עד דקה.",
        networkError = "אין חיבור. נסו שוב.",
        familyNotFound = "קוד המשפחה לא נמצא.",
        loadFailed = "לא ניתן לטעון. נסו שוב.",
        childPin = "PIN לפרופיל",
        invalidChildPin = "PIN שגוי.",
        moreVideos = "עוד סרטונים",
    )
}
