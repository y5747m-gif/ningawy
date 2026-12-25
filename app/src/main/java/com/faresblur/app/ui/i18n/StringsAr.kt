package com.faresblur.app.ui.i18n

import com.faresblur.app.blur.BlurOverlayManager
import com.faresblur.app.features.social_protection.Compatibility
import com.faresblur.app.features.social_protection.ProtectionFeature
import com.faresblur.app.permissions.CapabilityKind

object StringsAr : FaresStrings {

    override val appName = "فارس بلور"
    override val tagline = "احمِ عينيك. تحكّم في ما تراه."
    override val navDashboard = "الرئيسية"
    override val navSocial = "التطبيقات"
    override val navWeb = "الويب"
    override val navHistory = "السجل"
    override val navSettings = "الإعدادات"

    override val onboardSkip = "تخطّي"
    override val onboardNext = "متابعة"
    override val onboardStart = "تهيئة الأذونات"
    override val ob1Title = "حماية ترافقك أينما ذهبت"
    override val ob1Body =
        "فارس بلور يفحص التطبيقات التي تستخدمها فعلاً — المنشورات والفيديو والمحادثات والمتصفحات — ويُخفي المحتوى غير اللائق لحظة ظهوره."
    override val ob2Title = "محرّك واحد وخمسة أحكام"
    override val ob2Body =
        "فارس فيجن يصنّف كل إطار إلى: آمن، مثير، عُري جزئي، عُري صريح، أو محتوى جنسي، مع درجة ثقة تضبطها أنت."
    override val ob3Title = "لا شيء يخرج من هاتفك"
    override val ob3Body =
        "التحليل يعمل على الجهاز فقط. لا تُرفع أي صورة، ولا تُحفظ أي لقطة، والسجل يحتفظ بالأسباب فقط — لا بالصور."

    override val permTitle = "تهيئة الأذونات"
    override val permSubtitle =
        "فارس بلور لا يحمي إلا ما يسمح أندرويد برؤيته. كل عنصر أدناه يوضّح سبب الحاجة إليه بالضبط — وما الذي يتوقف بدونه."
    override val permGrant = "منح"
    override val permGranted = "ممنوح"
    override val permDenied = "غير ممنوح"
    override val permContinue = "الانتقال إلى الرئيسية"
    override val permCoreWarning = "الحماية الأساسية غير مكتملة حتى تُمنح أذونات الطبقة العلوية وإمكانية الوصول والالتقاط وVPN."
    override val permRevokeNote = "يمكن لأندرويد سحب أي إذن في أي وقت. عد إلى هنا لإعادة الفحص — لوحة التحكم تعرض الحالة الحقيقية دائماً."

    override val dashTitle = "الحماية"
    override val dashProtectionOn = "الحماية مفعّلة"
    override val dashProtectionOff = "الحماية متوقفة"
    override val dashEnable = "تفعيل الحماية"
    override val dashDisable = "إيقاف مؤقت"
    override val dashHeroHint = "التمويه والتصفية والفحص تعمل في الخلفية بعد التفعيل."
    override val dashLayersTitle = "طبقات الحماية"
    override val dashRecentTitle = "أحدث أحداث الحماية"
    override val dashNoRecent = "لا توجد أحداث مسجّلة. هذه علامة جيدة — أو أن الحماية غير مفعّلة."
    override val dashHealthTitle = "حالة الخدمات"
    override val dashHealthy = "سليمة"
    override val dashDegraded = "ضعيفة"
    override val dashFailed = "متوقفة"
    override val dashEngine = "محرّك الذكاء"
    override val dashImage = "حماية الصور"
    override val dashVideo = "حماية الفيديو"
    override val dashSocial = "حماية تطبيقات التواصل"
    override val dashWeb = "تصفية المواقع"
    override val dashSearch = "حماية البحث"
    override val dashSamples = "تم تحليل %1\$d إطاراً"
    override val dashLatency = "متوسط التحليل %1\$d م.ث"
    override val dashPermissionWarning = "أذونات ناقصة تُضعف الحماية الآن."
    override val dashOpenSettings = "فتح التهيئة"

    override val healthOverlay = "طبقة التمويه"
    override val healthAccessibility = "خدمة إمكانية الوصول"
    override val healthVpn = "تصفية DNS (VPN)"
    override val healthCapture = "التقاط الشاشة"
    override val healthEngine = "محرّك الرؤية"
    override val healthDatabase = "قاعدة البيانات المحلية"

    override val socialTitle = "حماية التطبيقات"
    override val socialSubtitle =
        "تقرير صادق لقدرات كل تطبيق. التوافق يعكس طريقة عرض التطبيق لشاشته أمام أندرويد — وليس وعداً تسويقياً."
    override val socialInstalled = "مثبّت"
    override val socialNotInstalled = "غير مثبّت"
    override val socialNoApps = "لم يتم العثور على تطبيقات مدعومة على هذا الجهاز."
    override val socialFeatures = "الطبقات الفعّالة"
    override val socialLimits = "القيود"
    override val socialProtectToggle = "مراقبة هذا التطبيق"
    override val socialDnsOnlyNotice = "هذا التطبيق يمنع التقاط الشاشة. تصفية DNS والتنبيهات فقط."
    override val socialCatSocial = "تواصل اجتماعي"
    override val socialCatMessaging = "محادثات"
    override val socialCatVideo = "فيديو"
    override val socialCatBrowser = "متصفحات"

    override val aiTitle = "فارس فيجن AI"
    override val aiSubtitle = "حساسية الكشف وحدود القرار والمحرّك الذي يعمل على الجهاز."
    override val aiSensitivity = "الحساسية"
    override val sensLow = "منخفضة"
    override val sensBalanced = "متوازنة"
    override val sensHigh = "عالية"
    override val sensCustom = "مخصّصة"
    override val aiExplicitThreshold = "حد المحتوى الصريح"
    override val aiSuggestiveThreshold = "حد المحتوى المثير"
    override val aiBlurIntensity = "شدة التمويه"
    override val aiUncertainBehavior = "عند الشك"
    override val uncertainBlur = "تمويه حذر"
    override val uncertainAllow = "السماح"
    override val uncertainBlock = "الحجب"
    override val aiEngineTitle = "المحرّك"
    override val aiEngineModel = "نموذج TFLite"
    override val aiEngineHeuristic = "محرّك مدمج (تحليلي)"
    override val aiModelImport = "استيراد نموذج TFLite"
    override val aiModelClear = "حذف النموذج المستورد"
    override val aiModelNone = "لا يوجد ملف نموذج"
    override val aiModelDegraded = "فشل تحميل النموذج"
    override val aiImportFailed = "فشل الاستيراد"
    override val aiModelHint =
        "يمكنك استيراد أي مصنّف صور بصيغة .tflite (224×224 أو أي مقاس مربع). فارس بلور يقرأ أبعاد التنسورات بنفسه ويتحقق من الملف قبل تبديل المحرّك."
    override val aiInferences = "عمليات التحليل"

    override val imageTitle = "حماية الصور"
    override val imageSubtitle = "الإطارات الثابتة: المصغّرات والصور والمعارض."
    override val imageEnable = "تمويه الصور الصريحة"
    override val imageNote =
        "الكشف يحدث بعد وصول الإطار إلى مسار الالتقاط، لذا قد يظهر جزء من الثانية قبل الحجب. فارس بلور لا يدعي الكشف قبل الظهور."

    override val videoTitle = "حماية الفيديو"
    override val videoSubtitle = "أخذ عينات تكيّفي مع إبقاء التمويه طالما بقي المشهد صريحاً."
    override val videoEnable = "تمويه الفيديو الصريح"
    override val videoSampling = "فاصل أخذ العينات"
    override val videoSamplingHint =
        "الفاصل يتكيّف مع فئة الجهاز والبطارية والحرارة. يبقى التمويه ثابتاً بين العينات، لذا فإن إطالة الفاصل تزيد زمن الكشف فقط، ولا تزيد زمن التعرّض."
    override val videoHold = "زمن التثبيت بعد الكشف"

    override val webTitle = "حماية المواقع"
    override val webSubtitle = "تصفية على مستوى DNS عبر خدمة VPN في أندرويد، على جهازك."
    override val webToggle = "حجب المواقع الإباحية"
    override val webAddDomain = "إضافة نطاق"
    override val webDomainHint = "example.com"
    override val webRemoteUrl = "رابط قائمة حجب خارجية"
    override val webUpdateNow = "تحديث القائمة الآن"
    override val webRules = "%1\$d قاعدة نطاق محمّلة"
    override val webSafeSearch = "فرض البحث الآمن"
    override val webSafeSearchNote =
        "يفرض نقاط البحث الآمن في جوجل ويوتيوب وبينج عبر تعديل إجابات DNS. المتصفحات التي تُفعّل DNS-over-HTTPS تتجاوز ذلك — أوقف DoH للحماية الكاملة."
    override val webClearRemote = "حذف القائمة المنزّلة"
    override val webLimitations =
        "تصفية DNS تحجب النطاقات لا الصفحات داخل النطاق. الشبكات الخاصة والبروكسي تتجاوزها بالكامل."
    override val webBlockedTotal = "المحجوب اليوم"
    override val webCustomTitle = "نطاقاتك"

    override val searchTitle = "حماية البحث"
    override val searchSubtitle = "تصنيف سياقي للاستعلامات بالعربية والإنجليزية، على الجهاز."
    override val searchPlaceholder = "اكتب استعلاماً لتصنيفه…"
    override val searchTest = "تصنيف"
    override val searchResultSafe = "آمن"
    override val searchResultSuggestive = "مثير"
    override val searchResultExplicit = "صريح"
    override val searchNote =
        "تصنيف البحث يُستخدم للاستعلامات المكتوبة داخل فارس بلور وللنصوص التي تلتقطها خدمة إمكانية الوصول. لا يُرسل أي استعلام إلى أي مكان."
    override val searchEnable = "تصنيف استعلامات البحث"

    override val historyTitle = "سجل الحماية"
    override val historySubtitle = "إحصاءات مجمّعة تحفظ الخصوصية. لا صور ولا محتوى صفحات."
    override val historyTotal = "إجمالي الأحداث"
    override val historyImages = "صور"
    override val historyVideos = "فيديو"
    override val historyWebsites = "مواقع"
    override val historySearches = "بحث"
    override val historyText = "نصوص"
    override val historySystem = "النظام"
    override val historyClear = "حذف كل السجل"
    override val historyRetention = "مدة الاحتفاظ بالسجل"
    override val historyEmpty = "لا يوجد شيء مسجّل بعد."
    override val historyPrivacy = "فارس بلور يحفظ الأسباب والعدادات فقط — لا إطارات ولا لقطات ولا نصوص رسائل."
    override val historyExport = "تصدير الإحصاءات (JSON)"
    override val historyTopApps = "أكثر التطبيقات حماية"

    override val privacyTitle = "مركز الخصوصية"
    override val privacySubtitle = "كل ما يفعله فارس بلور بالبيانات، بلغة واضحة."
    override val privacyDataTitle = "ما الذي يُعالج"
    override val privacyDataBody =
        "إطارات الشاشة (فقط أثناء جلسة التقاط نشطة تمنحها أنت)، أسماء التطبيقات الأمامية، النطاقات التي يحلّها مرشّح DNS، والنصوص التي تختار فحصها."
    override val privacyPermsTitle = "الأذونات المستخدمة"
    override val privacyNetworkTitle = "الشبكة"
    override val privacyNetworkBody =
        "لا تُرفع أي بيانات شاشة إطلاقاً. الطلبات الشبكية الوحيدة هي تنزيل قوائم الحجب التي تطلبها أنت، واستعلامات DNS التي يجريها جهازك أصلاً."
    override val privacyStoreTitle = "ما يُخزَّن محلياً"
    override val privacyStoreBody =
        "الإعدادات، وسجل أسباب وعدادات، وقواعد الحجب، ونموذج TFLite إن استوردته. الإعدادات الحساسة مشفّرة بمفتاح مدعوم بالعتاد."
    override val privacyDeleteAll = "محو كل البيانات المحلية"
    override val privacyNoImages = "لا تُكتب أي صور أو لقطات شاشة إلى التخزين."

    override val settingsTitle = "الإعدادات"
    override val settingsLanguage = "اللغة"
    override val settingsTheme = "المظهر"
    override val themeOled = "أسود AMOLED"
    override val themeMidnight = "أزرق ليلي"
    override val settingsNotifications = "الإشعارات"
    override val settingsDiagnostics = "التشخيص"
    override val settingsRunSelfTest = "تشغيل الفحص الذاتي"
    override val settingsLogs = "سجل المحرّك الأخير"
    override val settingsAbout = "حول التطبيق"
    override val settingsVersion = "الإصدار"
    override val settingsReset = "إعادة ضبط كل الإعدادات"
    override val settingsRetentionDays = "مدة الاحتفاظ بالسجل (أيام)"
    override val settingsVpnNote =
        "أندرويد يطلب موافقتك على VPN في كل مرة يُشغّل فيها. شغّله من لوحة التحكم، وسينبّهك فارس بلور إذا توقف."
    override val settingsDeviceProfile = "بيانات الجهاز"

    override val overlayTitleExplicit = "تم إخفاء محتوى صريح"
    override val overlayBodyExplicit =
        "اكتشف فارس فيجن محتوى صريحاً وطبّق التمويه الواقي. لم يُحفظ أي شيء."
    override val overlayTitleUncertain = "تم الإخفاء — بانتظار التحقق"
    override val overlayBodyUncertain =
        "لم يستطع المحرّك الحسم بثقة، لذا طُبّق السلوك الحذر الذي اخترته."
    override val overlayTitleSite = "تم حجب الموقع"
    override val overlayBodySite = "هذا النطاق موجود في قائمة الحماية."
    override val overlayTitleText = "تم اكتشاف نص حساس"
    override val overlayBodyText = "طابق فحص النصوص مصطلحات صريحة، فتمت تغطية الشاشة لحمايتك."
    override val overlayTitleManual = "طبقة الحماية مفعّلة"
    override val overlayBodyManual = "شغّلت طبقة الحماية يدوياً."
    override val overlayAction = "إظهار 10 ثوانٍ"

    override val notifChannelProtection = "حالة الحماية"
    override val notifProtectionActive = "الحماية مفعّلة — فحص التطبيقات المدعومة"
    override val notifProtectionPaused = "الحماية متوقفة"
    override val notifCaptureStopped = "أوقف النظام التقاط الشاشة. اضغط لإعادة التصريح."
    override val notifVpnStopped = "توقفت تصفية DNS. اضغط لإعادة التشغيل."
    override val notifActionStop = "إيقاف"
    override val toastThrottled = "انتظر لحظة من فضلك"

    override val commonOn = "مفعّل"
    override val commonOff = "معطّل"
    override val commonBack = "رجوع"
    override val commonCancel = "إلغاء"
    override val commonAdd = "إضافة"
    override val commonRemove = "حذف"
    override val commonSave = "حفظ"
    override val commonDone = "تم"
    override val commonRefresh = "تحديث"
    override val commonOk = "حسناً"
    override val commonUnknown = "غير معروف"
    override val commonEnabled = "مُفعّل"
    override val commonDisabled = "مُعطّل"

    override fun capabilityTitle(kind: CapabilityKind): String = when (kind) {
        CapabilityKind.NOTIFICATIONS -> "الإشعارات"
        CapabilityKind.OVERLAY -> "العرض فوق التطبيقات"
        CapabilityKind.ACCESSIBILITY -> "خدمة إمكانية الوصول"
        CapabilityKind.VPN_CONSENT -> "تصفية DNS (موافقة VPN)"
        CapabilityKind.SCREEN_CAPTURE -> "موافقة التقاط الشاشة"
        CapabilityKind.BATTERY_UNRESTRICTED -> "استثناء تحسين البطارية"
        CapabilityKind.USAGE_ACCESS -> "الوصول إلى الاستخدام (اختياري)"
    }

    override fun capabilityWhy(kind: CapabilityKind): String = when (kind) {
        CapabilityKind.NOTIFICATIONS ->
            "يعرض حالة الحماية الدائمة وينبّهك لحظة توقف أي طبقة."
        CapabilityKind.OVERLAY ->
            "طبقة التمويه الواقية نظامية. بدونها يستطيع فارس بلور الكشف لكنه لا يستطيع الإخفاء."
        CapabilityKind.ACCESSIBILITY ->
            "يخبر فارس بلور بالتطبيق الظاهر في المقدمة ويمكّنه من كشف النصوص الصريحة. لا يستطيع قراءة كلمات المرور، ويمكنك استثناء أي تطبيق."
        CapabilityKind.VPN_CONSENT ->
            "تُستخدم خدمة VPN لاعتراض استعلامات DNS فقط ليجيب التطبيق محلياً عن النطاقات الإباحية. لا تُوجَّه حركة المرور إلى أي مكان آخر ولا يُرفع أي شيء."
        CapabilityKind.SCREEN_CAPTURE ->
            "التقاط الشاشة هو الطريقة المشروعة الوحيدة لرؤية شاشة تطبيق آخر. أندرويد يطلب موافقتك لكل جلسة — وفارس بلور يعرض ذلك بصدق."
        CapabilityKind.BATTERY_UNRESTRICTED ->
            "اختياري. بدونه قد توقف بعض الشركات خدمة الفحص في الخلفية."
        CapabilityKind.USAGE_ACCESS ->
            "بديل اختياري لمعرفة التطبيق الأمامي عند إيقاف خدمة إمكانية الوصول."
    }

    override fun compatibilityLabel(compatibility: Compatibility): String = when (compatibility) {
        Compatibility.CAPTURE_SUPPORTED -> "الالتقاط مدعوم"
        Compatibility.PARTIAL -> "مدعوم جزئياً"
        Compatibility.CAPTURE_BLOCKED -> "الالتقاط محجوب من التطبيق"
        Compatibility.DNS_PRIMARY -> "حماية DNS أساسية"
    }

    override fun featureLabel(feature: ProtectionFeature): String = when (feature) {
        ProtectionFeature.SCREEN_CAPTURE_BLUR -> "تمويه الشاشة"
        ProtectionFeature.ADAPTIVE_VIDEO_BLUR -> "حماية الفيديو"
        ProtectionFeature.TEXT_SCAN -> "فحص النصوص"
        ProtectionFeature.DNS_FILTER -> "تصفية DNS"
        ProtectionFeature.SAFE_SEARCH -> "البحث الآمن"
    }

    override fun overlayCopy(reason: BlurOverlayManager.OverlayReason): BlurOverlayManager.OverlayCopy =
        when (reason) {
            BlurOverlayManager.OverlayReason.EXPLICIT_IMAGE,
            BlurOverlayManager.OverlayReason.EXPLICIT_VIDEO,
            -> BlurOverlayManager.OverlayCopy(overlayTitleExplicit, overlayBodyExplicit, overlayAction)

            BlurOverlayManager.OverlayReason.UNCERTAIN ->
                BlurOverlayManager.OverlayCopy(overlayTitleUncertain, overlayBodyUncertain, overlayAction)

            BlurOverlayManager.OverlayReason.BLOCKED_SITE ->
                BlurOverlayManager.OverlayCopy(overlayTitleSite, overlayBodySite, overlayAction)

            BlurOverlayManager.OverlayReason.EXPLICIT_TEXT ->
                BlurOverlayManager.OverlayCopy(overlayTitleText, overlayBodyText, overlayAction)

            BlurOverlayManager.OverlayReason.MANUAL ->
                BlurOverlayManager.OverlayCopy(overlayTitleManual, overlayBodyManual, overlayAction)
        }
}
