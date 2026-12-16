package com.roguex.app

data class VehicleSpec(val label: String, val value: String)
data class VehiclePart(val name: String, val number: String, val note: String)
data class VehicleSensor(val name: String, val location: String, val relatedCodes: String)
data class VehicleFuse(val box: String, val number: String, val rating: String, val circuit: String)
data class FuseBox(val name: String, val location: String, val purpose: String)
data class DiagnosticPlaybook(val code: String, val title: String, val firstChecks: String, val relatedFuse: String, val nextAction: String)

/**
 * Vehicle-specific reference data for VIN 5N1AT2MV4KC809849.
 * Parts and fuse positions are reference data; verify the label on the vehicle and VIN fitment before repair or purchase.
 */
object Rogue2019Guide {
    const val vin = "5N1AT2MV4KC809849"
    const val vehicleName = "Nissan Rogue 2019 — QR25DE 2.5L AWD"

    val specs = listOf(
        VehicleSpec("المحرك", "QR25DE، 4 أسطوانات خطية، DOHC"),
        VehicleSpec("السعة", "2.5 لتر / 2,488 سم³"),
        VehicleSpec("القوة", "170 حصان عند 6,000 rpm"),
        VehicleSpec("العزم", "175 lb-ft / 237 Nm عند 4,400 rpm"),
        VehicleSpec("ناقل الحركة", "Xtronic CVT"),
        VehicleSpec("الدفع", "4WD / AWD حسب فك الـVIN"),
        VehicleSpec("الوقود", "بنزين عادي Unleaded"),
        VehicleSpec("البطارية", "12V"),
        VehicleSpec("الدينامو", "110A"),
        VehicleSpec("زيت المحرك", "4.9 qt تقريباً مع الفلتر"),
        VehicleSpec("سائل التبريد", "7.1 qt تقريباً"),
        VehicleSpec("خزان الوقود", "14.5 gal تقريباً"),
        VehicleSpec("السرعة القصوى للمحرك", "6,200 rpm")
    )

    val sensors = listOf(
        VehicleSensor("MAF / IAT", "على مجرى الهواء قرب علبة فلتر الهواء", "P0101, P0113"),
        VehicleSensor("حساس حرارة سائل التبريد ECT", "على مجرى/بيت الماء في أعلى المحرك", "P0117, P0118, P0128"),
        VehicleSensor("حساس الكرنك CKP", "أسفل/جانب المحرك قرب منطقة عمود المرفق", "P0335"),
        VehicleSensor("حساسات الكامات CMP", "على رأس المحرك قرب غطاء الصمامات", "P0340, P0011"),
        VehicleSensor("حساس الخانق TPS", "مدمج مع جسم الخانق على مجرى السحب", "P0122, P0123"),
        VehicleSensor("حساسات الأكسجين A/F و O2", "على مجمع/أنبوب العادم قبل وبعد المحول الحفاز", "P0131, P0137, P0138, P0420"),
        VehicleSensor("حساسات سرعة ناقل CVT", "داخل/على ناقل الحركة وتظهر عبر وحدة TCM", "P0715, P0746, P0868"),
        VehicleSensor("حساسات ABS للعجلات", "عند كل صرة/عجلة", "أكواد C متخصصة، لا تظهر كلها عبر OBD العام"),
        VehicleSensor("رادار النقطة العمياء", "خلف الصدامين/الزوايا الخلفية حسب التجهيز", "أعطال BSW وBSD"),
        VehicleSensor("رادار/كاميرا أنظمة AEB", "أمام السيارة أو أعلى الزجاج حسب التجهيز", "تحذير انسداد الرادار أو الكاميرا")
    )

    val fuses = listOf(
        VehicleFuse("لوحة المقصورة", "1", "20A", "نظام الصوت"),
        VehicleFuse("لوحة المقصورة", "2 / 32", "20A", "ولاعة / منفذ كهرباء"),
        VehicleFuse("لوحة المقصورة", "8", "10A", "مصابيح الفرامل"),
        VehicleFuse("لوحة المقصورة", "11", "10A", "وحدة التحكم بالهيكل BCM"),
        VehicleFuse("لوحة المقصورة", "16", "5A", "نظام الدفع الرباعي AWD"),
        VehicleFuse("لوحة المقصورة", "19", "10A", "نظام الوسائد الهوائية"),
        VehicleFuse("لوحة المقصورة", "24 / 34", "15A", "مروحة المكيف"),
        VehicleFuse("حجرة المحرك — الصندوق 1", "51", "10A", "Active Grille Shutter و ECM"),
        VehicleFuse("حجرة المحرك — الصندوق 1", "52", "15A", "ECM، EVAP، الكويلات، MAF، حساس الأكسجين والبخاخات"),
        VehicleFuse("حجرة المحرك — الصندوق 1", "53", "15A", "ريليه محرك الخانق"),
        VehicleFuse("حجرة المحرك — الصندوق 1", "61", "20A", "ريليه مضخة الوقود"),
        VehicleFuse("حجرة المحرك — الصندوق 1", "63", "10A", "TCM وحساسات سرعة ناقل الحركة"),
        VehicleFuse("حجرة المحرك — الصندوق 1", "66", "10A", "الوسائد الهوائية وABS"),
        VehicleFuse("حجرة المحرك — الصندوق 2", "G / K", "MPF2", "ABS / VDC"),
        VehicleFuse("حجرة المحرك — الصندوق 3", "R / S / T", "MPF", "مراوح التبريد وECM وIPDM")
    )

    val fuseBoxes = listOf(
        FuseBox("لوحة المقصورة", "داخل المقصورة خلف غطاء لوحة العدادات", "BCM، الإنارة، الصوت، المنافذ، الوسائد، المكيف وبعض أنظمة الدفع"),
        FuseBox("حجرة المحرك — الصندوق 1", "داخل حجرة المحرك قرب البطارية", "ECM، الحساسات، البخاخات، EVAP، مضخة الوقود وTCM"),
        FuseBox("حجرة المحرك — الصندوق 2", "بجانب صندوق حجرة المحرك الرئيسي", "ABS/VDC، EPS، البوري، النوافذ والفرامل الكهربائية حسب التجهيز"),
        FuseBox("حجرة المحرك — الصندوق 3", "وحدة IPDM والمرحلات في حجرة المحرك", "مراوح التبريد، مرحل التشغيل، ECM، مضخة الوقود والمرحلات الرئيسية")
    )

    val playbooks = listOf(
        DiagnosticPlaybook("P0335", "حساس الكرنك", "راقب RPM أثناء التشغيل، وافحص الفيشة والأسلاك وقرب الحساس من الحرارة والزيت.", "52 و65 — ECM", "إذا كان RPM يساوي صفراً أثناء التدوير، ابدأ بفحص الحساس والضفيرة قبل تبديل القطعة."),
        DiagnosticPlaybook("P0101", "MAF / تسريب هواء", "افحص فلتر الهواء، خرطوم السحب بعد MAF، ونظافة الحساس. قارن MAF وLTFT على الخمول.", "52 — MAF وECM", "لا تنظف MAF بمنظف فرامل؛ استخدم منظف MAF واتركه يجف تماماً."),
        DiagnosticPlaybook("P0117/P0118", "حساس حرارة المحرك", "قارن حرارة ECT مع حرارة الجو والسيارة باردة، ثم افحص الفيشة والأسلاك.", "52 و54 — ECM", "قراءة ثابتة -40° أو 140° تقريباً تشير غالباً إلى دائرة مفتوحة أو قصر."),
        DiagnosticPlaybook("P0562/P0563", "جهد النظام", "قس الجهد والسيارة مطفأة ثم أثناء التشغيل ومع الأحمال. افحص الأطراف والأرضي والسير.", "61 ليس سبباً مباشراً؛ راجع البطارية والدينامو", "أوقف اختبار القطع قبل تبديل ECM؛ معظم هذه الأعطال تبدأ من البطارية أو الشحن."),
        DiagnosticPlaybook("P0715/P0746/P0868", "ناقل CVT", "افحص مستوى وحالة زيت CVT، الجهد، الأكواد المساندة، وسلوك RPM مقابل السرعة.", "63 — TCM وحساسات السرعة", "البيانات المتقدمة لحرارة وضغط CVT قد تحتاج Nissan Consult أو جهازاً يدعم Nissan-specific PIDs."),
        DiagnosticPlaybook("P0420", "كفاءة المحول الحفاز", "ابحث عن تسريب عادم، راقب O2 قبل/بعد المحول، وتأكد من عدم وجود misfire سابق.", "52 و55 — O2/ECM", "لا تستبدل المحول قبل معالجة أي تسريب أو احتراق ناقص."),
        DiagnosticPlaybook("U0100", "فقدان اتصال ECM", "ابدأ بقياس البطارية والأرضيات ثم افحص الفيوزات وشبكة CAN والفيش.", "51 و52 و54 و55 و65", "لا تمسح الكود قبل حفظ لقطة الجهد وحالة الشبكة؛ انخفاض الجهد يسبب أكواد U متعددة.")
    )

    val parts = listOf(
        VehiclePart("حساس الكرنك QR25DE", "23731-JA11C / 23731-JA11B", "توجد بدائل/استبدالات؛ تحقق بالـVIN قبل الطلب"),
        VehiclePart("حساس الكرنك QR25DE", "23731-JA00C", "رقم آخر ظاهر لبعض تطبيقات Rogue 2.5L"),
        VehiclePart("بكرة عمود المرفق", "12303-3TA1A", "ظهر في كتالوج قطع Rogue 2.5L"),
        VehiclePart("غطاء الصمامات", "13264-4JM0A", "تطبيق USA-built 2.5L بحسب الكتالوج"),
        VehiclePart("جلدة غطاء الصمامات", "13270-3TS0A", "تطبيق Rogue 2.5L"),
        VehiclePart("وحدة نظام السونار", "28532-7FM2B", "تخص التجهيزات التي تحتوي نظام ركن/سونار"),
        VehiclePart("فلتر زيت / بواجي / فلاتر", "حسب رقم المحرك والتجهيز", "لا تعتمد رقمًا عامًا دون مطابقة VIN")
    )
}
