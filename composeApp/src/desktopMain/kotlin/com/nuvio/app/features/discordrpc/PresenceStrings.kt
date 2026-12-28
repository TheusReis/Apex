package com.nuvio.app.features.discordrpc

import com.nuvio.app.AppScreenTab
import com.nuvio.app.features.settings.AppLanguage
import java.util.Locale

internal data class PresenceStrings(
    val home: String, val search: String, val library: String, val settings: String,
    val viewing: String, val paused: String, val browsing: String,
    val season: String, val episode: String,
) {
    fun tab(tab: AppScreenTab) = when (tab) {
        AppScreenTab.Home -> home
        AppScreenTab.Search -> search
        AppScreenTab.Library -> library
        AppScreenTab.Settings -> settings
    }

    fun episodeLabel(s: String, e: String) = when {
        this == translations["en"] -> "S$s, E$e"
        season == "季 " -> "第${s}季 • 第${e}集"
        else -> "$season$s • $episode$e"
    }
}

private val translations = mapOf(
    "en" to PresenceStrings("Browsing Home", "Browsing Search", "Browsing Library", "Browsing Settings", "Viewing", "Paused", "Browsing", "S", "E"),
    "pt-BR" to PresenceStrings("Navegando pelo início", "Pesquisando", "Na biblioteca", "Nas configurações", "Visualizando", "Pausado", "Navegando no", "T", "E"),
    "pt" to PresenceStrings("No início", "A pesquisar", "Na biblioteca", "Nas definições", "A ver", "Em pausa", "A navegar no", "T", "E"),
    "es" to PresenceStrings("En el inicio", "Buscando", "En la biblioteca", "En los ajustes", "Viendo", "En pausa", "Explorando", "T", "E"),
    "fr" to PresenceStrings("Accueil", "Recherche en cours", "Bibliothèque", "Paramètres", "Consultation de", "En pause", "Navigation dans", "S", "É"),
    "de" to PresenceStrings("Auf der Startseite", "Auf der Suche", "In der Mediathek", "In den Einstellungen", "Details zu", "Pausiert", "Unterwegs in", "S", "F"),
    "it" to PresenceStrings("Nella pagina iniziale", "Ricerca in corso", "Nella libreria", "Nelle impostazioni", "Visualizzazione di", "In pausa", "Esplorando", "S", "E"),
    "ar" to PresenceStrings("الصفحة الرئيسية", "يبحث الآن", "في المكتبة", "في الإعدادات", "يشاهد", "متوقف مؤقتًا", "يتصفح", "الموسم ", "الحلقة "),
    "bn" to PresenceStrings("হোম পৃষ্ঠায়", "খুঁজছেন", "লাইব্রেরিতে", "সেটিংসে", "দেখছেন", "বিরতিতে", "ব্রাউজ করছেন", "সিজন ", "পর্ব "),
    "bg" to PresenceStrings("На началната страница", "Търсене", "В библиотеката", "В настройките", "Преглежда", "На пауза", "Разглежда", "С", "Е"),
    "hr" to PresenceStrings("Na početnoj stranici", "Pretraživanje", "U zbirci", "U postavkama", "Pregledava", "Pauzirano", "Pregledava", "S", "E"),
    "cs" to PresenceStrings("Na úvodní stránce", "Vyhledávání", "V knihovně", "V nastavení", "Prohlíží", "Pozastaveno", "Prochází", "S", "E"),
    "nl" to PresenceStrings("Op de startpagina", "Aan het zoeken", "In de bibliotheek", "In de instellingen", "Bekijkt", "Gepauzeerd", "Verkent", "S", "A"),
    "el" to PresenceStrings("Στην αρχική σελίδα", "Αναζήτηση", "Στη βιβλιοθήκη", "Στις ρυθμίσεις", "Προβολή", "Σε παύση", "Περιήγηση στο", "Κ", "Ε"),
    "he" to PresenceStrings("בדף הבית", "בחיפוש", "בספרייה", "בהגדרות", "צפייה ב־", "מושהה", "גלישה ב־", "עונה ", "פרק "),
    "hu" to PresenceStrings("A kezdőlapon", "Keresés", "A könyvtárban", "A beállításokban", "Adatlap:", "Szüneteltetve", "Böngészés:", "É", "R"),
    "id" to PresenceStrings("Di beranda", "Mencari", "Di koleksi", "Di pengaturan", "Melihat", "Dijeda", "Menjelajahi", "S", "E"),
    "pl" to PresenceStrings("Na stronie głównej", "Wyszukiwanie", "W bibliotece", "W ustawieniach", "Przegląda", "Wstrzymano", "Przegląda", "S", "O"),
    "ro" to PresenceStrings("Pe pagina principală", "Căutare", "În bibliotecă", "În setări", "Vizualizează", "În pauză", "Explorează", "S", "E"),
    "ru" to PresenceStrings("На главной странице", "В поиске", "В медиатеке", "В настройках", "Просматривает", "На паузе", "Просматривает", "С", "Э"),
    "sk" to PresenceStrings("Na domovskej stránke", "Vyhľadávanie", "V knižnici", "V nastaveniach", "Prezerá", "Pozastavené", "Prehliada", "S", "E"),
    "ta" to PresenceStrings("முகப்பில்", "தேடுகிறது", "நூலகத்தில்", "அமைப்புகளில்", "பார்க்கிறது", "இடைநிறுத்தம்", "உலாவுகிறது", "சீசன் ", "பகுதி "),
    "tr" to PresenceStrings("Ana sayfada", "Arama yapıyor", "Kitaplıkta", "Ayarlarda", "İnceliyor:", "Duraklatıldı", "Geziniyor:", "S", "B"),
    "uk" to PresenceStrings("На головній сторінці", "У пошуку", "У бібліотеці", "У налаштуваннях", "Переглядає", "На паузі", "Переглядає", "С", "Е"),
    "ur" to PresenceStrings("مرکزی صفحے پر", "تلاش جاری ہے", "لائبریری میں", "ترتیبات میں", "دیکھ رہے ہیں", "عارضی توقف", "براؤز کر رہے ہیں", "سیزن ", "قسط "),
    "nb" to PresenceStrings("På startsiden", "Søker", "I biblioteket", "I innstillinger", "Viser", "På pause", "Utforsker", "S", "E"),
    "ja" to PresenceStrings("ホームを閲覧中", "検索中", "ライブラリを閲覧中", "設定を確認中", "詳細：", "一時停止中", "閲覧中：", "シーズン", "エピソード"),
    "vi" to PresenceStrings("Ở trang chủ", "Đang tìm kiếm", "Trong thư viện", "Trong cài đặt", "Đang xem", "Đã tạm dừng", "Đang duyệt", "Mùa ", "Tập "),
    "zh" to PresenceStrings("正在浏览首页", "正在搜索", "正在浏览媒体库", "正在查看设置", "正在查看", "已暂停", "正在浏览", "季 ", "集 "),
    "zh-Hant" to PresenceStrings("正在瀏覽首頁", "正在搜尋", "正在瀏覽媒體庫", "正在查看設定", "正在查看", "已暫停", "正在瀏覽", "季 ", "集 "),
)

internal fun presenceStrings(language: AppLanguage, device: Locale = Locale.getDefault()): PresenceStrings {
    if (language != AppLanguage.DEVICE) return translations.getValue(language.code)
    val key = when (device.language) {
        "pt" -> if (device.country == "PT") "pt" else "pt-BR"
        "zh" -> if (device.script == "Hant" || device.country in setOf("TW", "HK", "MO")) "zh-Hant" else "zh"
        "no" -> "nb"
        else -> device.language
    }
    return translations[key] ?: translations.getValue("en")
}
