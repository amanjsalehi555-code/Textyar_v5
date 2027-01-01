package app.matn

import android.content.Context

object Lang {
    val codes = arrayOf("ckb", "ar", "en", "fa")
    val names = arrayOf("کوردی", "العربية", "English", "فارسی")
    fun get(c: Context) = c.getSharedPreferences("textyar", 0).getString("lang", "ckb")!!
    fun set(c: Context, v: String) = c.getSharedPreferences("textyar", 0).edit().putString("lang", v).apply()
    val map = HashMap<String, Array<String>>()
    private fun add(fa: String, ckb: String, ar: String, en: String) { map[fa] = arrayOf(ckb, ar, en) }
    init {
        add("دوربین", "کامێرا", "الكاميرا", "Camera")
        add("عکس بگیرید و متن را استخراج کنید", "وێنە بگرە و دەقەکە دەربهێنە", "التقط صورة واستخرج النص", "Take a photo and extract text")
        add("گالری", "گەلەری", "المعرض", "Gallery")
        add("متن را از عکس‌های موجود بخوانید", "دەق لە وێنەکانت بخوێنەوە", "اقرأ النص من صورك", "Read text from your photos")
        add("چند عکس و PDF", "چەند وێنە و PDF", "عدة صور و PDF", "Images and PDF")
        add("چند فایل را پشت سر هم بخوانید", "چەند فایل بەدوای یەکدا بخوێنەوە", "اقرأ عدة ملفات بالتتابع", "Read several files in a row")
        add("یادداشت‌ها", "تێبینییەکان", "الملاحظات", "Notes")
        add("متن‌های ذخیره‌شده را مدیریت کنید", "دەقە پاشەکەوتکراوەکان بەڕێوەببە", "إدارة النصوص المحفوظة", "Manage saved texts")
        add("تاریخچه", "مێژوو", "السجل", "History")
        add("متن‌های اخیراً کپی‌شده", "دەقە تازە کۆپیکراوەکان", "النصوص المنسوخة مؤخراً", "Recently copied texts")
        add("کپی از صفحه", "کۆپی لە شاشەوە", "النسخ من الشاشة", "Copy from screen")
        add("سرویس دسترسی‌پذیری را فعال کنید و کاشی «کپی متن» را به پنل سریع اضافه کنید.", "خزمەتگوزاری دەستڕاگەیشتن چالاک بکە و دوگمەی «کۆپی دەق» بخە ناو پانێڵی خێرا.", "فعّل خدمة إمكانية الوصول وأضف زر «نسخ النص» إلى اللوحة السريعة.", "Enable the accessibility service and add the “Copy text” tile to Quick Settings.")
        add("●  سرویس فعال است", "●  خزمەتگوزارییەکە چالاکە", "●  الخدمة مفعّلة", "●  Service is on")
        add("○  سرویس غیرفعال است", "○  خزمەتگوزارییەکە ناچالاکە", "○  الخدمة متوقفة", "○  Service is off")
        add("فعال‌سازی سرویس دسترسی‌پذیری", "چالاککردنی خزمەتگوزاری دەستڕاگەیشتن", "تفعيل خدمة إمكانية الوصول", "Enable accessibility service")
    }
}

fun Context.t(fa: String): String {
    val i = Lang.codes.indexOf(Lang.get(this))
    return Lang.map[fa]?.getOrNull(i) ?: fa
}
