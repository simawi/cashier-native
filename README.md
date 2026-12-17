## v1.15.6

- Full piece-by-piece review fixes: fiscal closing guard in the
  repository (void/delete dated records), payroll deductions on
  their own account 2210 with settlement, dead budget period tiles
  removed, zakat cash+bank combined clip and permanent new-hawl
  button, FINANCE AI manual cash flow, scrollable accounting
  dialogs, purchase remaining after later supplier payments (FIFO),
  return receipt discount/split portions and sale currency, cart
  discount snapshot, variant/weighted stock display, credit to a
  deleted customer refused, purchase quantity text sync, FIFO debt
  age, WhatsApp number validation, calculator negative result and
  weight comma handling, EditorSheet touch consumption, Firestore
  manager-creates-employee membership rule, membership email
  lower-casing, exchange-rate text precision, CSV date thread
  safety and employee period row, crash report preservation.

## v1.15.5

- PDF save/share fix: off-screen WebView rendering no longer hangs
  until timeout; detailed PDF error is shown and logged.
- Precise all-sections review fixes: budget period per record,
  return refund follows original payment method, wipe queues empty
  accounting docs, restore skips device state keys, atomic
  auto-backup, CSV export null for non-manager, WhatsApp phone
  normalization, Firestore membership rule hardening.

## v1.12.4

- «الإعدادات الافتراضية» button at the end of «تظبيط الاستايل»:
  after a confirmation dialog it resets appearance only — style
  preset (teal), font size (medium), icon size (medium), display
  density (comfortable), card shape (rounded), home layout
  (indicators first) and theme mode (system) — applied immediately
  and persisted; app language and shop data are untouched. A failed
  save reverts with an Arabic error. New texts translated.

## v1.12.3

- Home-layout buttons fixed: «مؤشرات أولاً» previously still placed
  quick actions above the indicators, «مختصر» barely differed, and
  the Settings preview never showed the order — so the buttons looked
  broken. Dashboard sections are now composable blocks truly
  reordered per layout for manager and employee (indicators first /
  recent sales under the hero / compact: actions + summary + alerts +
  3 recent sales, no chart, tighter spacing). Appearance choices now
  apply optimistically the moment a chip is tapped (all style chips
  verified: preset, font, icons, density, card shape, layout), then
  persist to settings; a failed save reverts with an Arabic error.
  Settings shows a live mini-preview of the home order.

## v1.12.2

- Compact list FABs: «منتج جديد» on Products shrunk from the default
  56dp extended FAB to a shared 44dp pill (18dp icon, labelMedium,
  tighter padding) so it no longer covers filter chips or list rows;
  same compact FAB applied to «عميل جديد» (Customers) and «مصروف
  جديد» (Expenses) after auditing them for the same crowding. List
  bottom padding reduced 112dp to 84dp accordingly. Functions kept.

## v1.12.1

- Urgent bottom-navigation fix: the v1.11.3 fixed 56dp total height
  included the system navigation-bar inset, so on 3-button navigation
  icons/labels were clipped and hidden. Bottom bar is now a 64dp
  content row above the inset (navigationBarsPadding once, inside the
  coloured surface extending underneath), top bar stays compact 56dp,
  and system contrast scrims are disabled so no white strip is painted
  over the transparent system bars. Style settings from v1.12.0 kept.
  Also fixes the v1.12.0 build failure: missing imports for the
  `calculateStartPadding`/`calculateEndPadding` extension functions
  used by AppCard density scaling in Common.kt.

## v1.12.0

- Professional appearance customization inside Settings («تظبيط
  الاستايل»): eight ready style presets (teal, royal blue, purple, warm
  orange, emerald, burgundy, gold, dark) changing primary/accent/top-bar colours app-wide, font
  size (small/medium/large) scaling typography, and icon size
  (small/medium/large) applied to shared icon badges, buttons, top bar
  and bottom navigation. All persisted in the settings store with a
  live preview; buttons are smaller by default (48dp, compact 40dp).
  Also display density (compact/comfortable, scaling shared card
  padding), card shape (rounded/sharp, via Material shapes + shared
  AppCard), and home layout (indicators first / sales first / compact:
  recent sales move under the hero, or chart hidden with 3 recent
  sales) — all persisted with preview.

## v1.11.3

- Removed white edge lines around top/bottom bars (light dividers and default white surface); navy top bar and pale bottom nav are full-bleed edge-to-edge with no tonal/shadow strips, both bars equal compact 56dp content height, small icons kept.

# CASHIER by MZ — Android Studio Project

تطبيق **CASHIER by MZ** التجاري لإدارة المحلات التجارية — كاشير ونقاط بيع عربي (RTL) يعمل
بالكامل دون إنترنت، بقاعدة بيانات محلية Room/SQLite، مع مزامنة سحابية
اختيارية عبر Cloud Firestore.


## 1.11.2 — إصلاح تداخل نقطة البيع وتصغير الشريطين (versionCode 41)

- سبب التداخل: رأس نقطة البيع والسلة الثابتان كانا يأكلان أغلب الشاشة
  فلا يظهر من الشبكة إلا شريط صغير وتُغطى البطاقات أعلى وأسفل أثناء
  التمرير، مع بطاقات متغيرة الارتفاع. الآن رأس مضغوط في صفوف قصيرة،
  شبكة واحدة بوزن كامل وحشوة سفلية، بطاقات بارتفاع ثابت 168dp دون قص،
  وشريط سلة مضغوط فوق التنقل.
- الشريط العلوي أصغر بكثير (50dp وأيقونات/شعار أصغر) والسفلي أصغر
  قليلاً (64dp). لا تغيير في الوظائف.

## 1.11.1 — قائمة إعدادات وبطاقات بيع وأيقونات أصغر (versionCode 40)

- الإعدادات أصبحت قائمة صفوف بيضاء مستديرة بأيقونة تركوازية صغيرة
  وعنوان وسهم كما في صورة المالك؛ الضغط يفتح القسم في مكانه وكل
  الوظائف كما هي (بيانات المحل، الموظفون، المزامنة والنسخ الاحتياطي،
  اللغة والعملات، الطابعات، الأمان/سجل التدقيق، حول CASHIER والدعم).
- بطاقات منتجات نقطة البيع كما في المرجع: بيضاء مستديرة، أيقونة
  تركوازية صغيرة، اسم وسعر ومخزون وزر + تركوازي، دون قص؛ الشبكة
  أوسع (بطاقتان في الهاتف) وارتفاع البطاقة لا يتمدد فيقص المحتوى.
- أيقونات أصغر احترافية في التطبيق كله (شريط علوي وتنقّل وبطاقات
  وقوائم، نحو 20–22dp) مع بقاء مساحات اللمس 48dp فأكثر.

## 1.11.0 — استايل مرجعي جديد (versionCode 39)

- تطبيق استايل صور المالك على التطبيق كله: شريط علوي كحلي داكن، خلفية
  شاحبة، بطاقات بيضاء مستديرة، أساسي تركوازي، أيقونات ملوّنة ممتلئة
  (أزرق/تركوازي/برتقالي/بنفسجي)، بطاقات مؤشرات بأيقونة ملوّنة وقيمة
  كبيرة، بحث أبيض مستدير، أزرار حبّة تركوازية، تنقّل سفلي شاحب بمؤشر
  تركوازي، وأيقونات دائرية شاحبة في القوائم والإعدادات.
- الوضع الداكن كحلي غامق مقروء. لا تغيير في الوظائف أو البيانات.

## 1.10.24 — إصلاح فشل بناء 1.10.23 (versionCode 38)

- إصلاح `compact` في `Common.kt`: أُضيف كمعامل لـ`PrimaryButton` (كان مستخدماً دون تعريف) وأصبح `SecondaryButton` يطبّقه كاملاً (ارتفاع 44dp، أيقونة ونص أصغر، سطر واحد) لأزرار حفظ PDF/مشاركة/نسخ.

## 1.10.23 — دعم وأزرار أصغر (versionCode 37)

- إزالة سطر الدعم السفلي غير الضروري من «حول» مع بقاء MZ والهاتف بهدوء.
- أزرار حفظ PDF/مشاركة/نسخ في نجاح البيع أصغر دون قص النص.
- أيقونات دعم: واتساب wa.me/249999699906، تيليجرام t.me/Mzth3Bot، بريد moazth3.0@gmail.com.

## المزايا

- **حسابات حقيقية للمدير والموظفين:** كل مستخدم يدخل بإيميله وكلمة سره
  عبر Firebase Auth، مع رابط تأكيد يصل الإيميل، واستعادة كلمة السر
  بالإيميل. لا يوجد رقم سري PIN. بعد تسجيل الدخول يعمل التطبيق دون
  إنترنت.
- **لوحة التحكم:** تحية واسم المحل، مبيعات وربح ومصروفات وديون اليوم،
  رسم آخر 7 أيام، تنبيهات مخزون، أحدث المبيعات، وإجراءات سريعة. للموظف
  لوحة عمل مبسطة دون مؤشرات المدير.
- **الكاشير:** شبكة منتجات سريعة بفلاتر فئات وبحث، إضافة بلمسة واحدة،
  سلة دفع سفلية، خصم، حساب الباقي للزبون، بيع نقداً / تحويل / دين،
  و**طباعة الفاتورة** (إطار طباعة أندرويد) أو نسخها أو مشاركتها، مع
  إعادة طباعة أي فاتورة من أحدث المبيعات في الرئيسية.
- **المنتجات:** إضافة وتعديل وحذف، مخزون، تنبيه قرب النفاد، بحث بالباركود،
  تصفية "الكل / منخفض المخزون".
- **العملاء:** تسجيل عملاء، متابعة الديون، وتسجيل دفعات.
- **المصروفات:** تسجيل مصروفات المحل حسب الفئة، مع مجموع اليوم والشهر.
- **التقارير:** مبيعات وأرباح يومية وشهرية، الديون المستحقة، رسم بياني
  لآخر 14 يوماً، والأكثر مبيعاً، مع العرض بعملة أخرى.
- **الإعدادات:** بيانات المحل مع **شعار المحل الخاص** (يظهر في الفواتير
  المطبوعة وأعلى التطبيق)، المظهر (فاتح/داكن/حسب النظام)، **لغة التطبيق
  (العربية/English)** باتجاه واجهة صحيح لكل لغة، العملات وأسعار الصرف،
  المستخدمون والصلاحيات، المزامنة السحابية، وقسم «عن التطبيق» هادئ في
  الأسفل بمعلومات الشركة المطوّرة MZ ورقم التواصل +249999699906.
- يبدأ التطبيق فارغاً، وفيه زر **بيانات تجريبية** للعرض على أصحاب المحلات
  وزر **حذف البيانات التجريبية فقط** يشيلها دون المساس ببيانات المحل
  الحقيقية (وفي 1.5.0 تُنظَّف البيانات التجريبية القديمة تلقائياً مرة
  واحدة عند أول تشغيل)، وزر **مسح كل البيانات** للبدء من الصفر بعد البيع
  (بتأكيد مزدوج + كتابة كلمة «حذف»).

## إصلاح القفلة المفاجئة وسجل آخر خطأ (1.10.14)

- أبلغ المالك أن التطبيق أغلق بنفسه مرتين أثناء مراجعة الشاشات دون
  رسالة خطأ. أُضيف مسجّل أعطال: أي استثناء غير معالَج يُكتب (الوقت،
  الإصدار، الخيط، الاستثناء وتتبّعه) في ملف داخلي قبل أن يغلق
  التطبيق كالمعتاد، ويظهر في الإعدادات أسفل «حول» زر
  **«آخر خطأ — اضغط للعرض والإرسال»** مع نسخ ومشاركة وحذف السجل.
  إن أُغلق التطبيق دون سجل فذلك يشير إلى قتل النظام للعملية
  (ذاكرة/بطارية) لا إلى عطل برمجي.
- تقليل الذاكرة: معاينة شعار المحل أصبحت نسخة واحدة مخزّنة مؤقتاً
  بحجم 512px تُشارك بين كل الأسطح بدل فكّ 1024px منفصل لكل سطح،
  وفحص وجود الشعار يقرأ الأبعاد فقط دون فكّ البكسلات.
- `OutOfMemoryError` عند فكّ الشعار (حفظ/معاينة/فاتورة/طابعة
  حرارية) يُلتقط الآن ويُفشل العملية بهدوء بدل قتل التطبيق.
- كل تدفقات Room في الـ ViewModel (25 تدفقاً) لها `catch` يعرض
  رسالة عربية بدل أن ينهار التطبيق عند خطأ قراءة.

## لا أزرار ميتة (1.10.8)

- زر **تحديث قائمة البلوتوث** أصبح له رد فعل واضح في كل ضغطة:
  مؤشر تحميل ونص «جارٍ التحديث…»، طلب إذن BLUETOOTH_CONNECT إن
  كان مرفوضاً، طلب تشغيل البلوتوث إن كان متوقفاً، ثم رسالة نتيجة
  («تم التحديث — لا توجد أجهزة مقترنة» أو عدد الأجهزة) تظهر في
  الشاشة ورسالة عابرة. نفس السلوك لزر **تحديث قائمة USB**،
  واختيار شريحة بلوتوث/USB يحدّث القائمة بنفس الرد.
- تدقيق كل الأزرار والشرائح والمفاتيح وعناصر القوائم في التطبيق:
  لا توجد معالجات فارغة أو TODO؛ كل عنصر له وظيفة أو حالة معطّلة
  مفسّرة بنص مجاور.

## سجل تدقيق مضغوط (1.10.7)

- سجل التدقيق في الإعدادات أصبح مطوياً افتراضياً: العنوان يعرض عدد
  العمليات وآخر نشاط فقط، فلا يأخذ مساحة من الشاشة.
- عند فتحه: صفوف مضغوطة بسطر واحد (العملية والمستخدم والوقت
  النسبي)، بحث بالعملية أو المستخدم أو التفاصيل، و«عرض المزيد»
  عشراً عشراً. الضغط على أي سجل يفتح تفاصيله الكاملة.
- تفاصيل حركة الكاش بالعربية («إيداع/سحب») بدل in/out، بما فيها
  السجلات القديمة عند العرض.

## إصلاحات الفاتورة وحوار النجاح (1.10.6)

- حوار «تم البيع بنجاح» أصبح حواراً مخصصاً: بطاقة الفاتورة تُمرَّر في
  المنتصف المرن، وكل الأزرار (طباعة، حفظ PDF/مشاركة/نسخ، بيع جديد)
  ظاهرة بالكامل دون قصّ — كان AlertDialog يضغط منطقة النص فيقصّ أعلى
  البطاقة وصف الأزرار.
- كلمة «الإجمالي» في شريط الإجمالي الأزرق لم تعد تنكسر عمودياً:
  العنوان ثابت بسطر واحد والمبلغ يتكيّف بجانبه.
- الشريط الأزرق العلوي في فاتورة A4/PDF أصبح بعرض الفاتورة الكامل
  (مقفل لنهايتها)، وشعار المحل واسمه وهاتفه مدمجة داخله بالأبيض،
  مع تلميع تنسيق الجدول (صفوف متناوبة) وشريط مجموع أزرق. نفس الشريط
  الكامل في بطاقة داخل التطبيق (مع الهاتف داخل الشريط) والإيصال
  الحراري (شريط أسود كامل العرض أصلاً).

## حفظ الفاتورة PDF (1.10.5)

- زر **حفظ PDF** في حوار «تم البيع بنجاح» وتفاصيل الفاتورة: يولّد
  ملف PDF حقيقياً بنفس تصميم فاتورة A4 البريميوم (PdfDocument) ويُحفظ
  عبر منتقي ملفات النظام SAF باسم `invoice-<رقم>.pdf` — المستخدم
  يختار المكان، دون أي إذن تخزين، ويعمل دون إنترنت.
- زر **مشاركة** يرسل ملف PDF نفسه (عبر FileProvider) لواتساب وغيره،
  وزر **نسخ** يبقى للنص. إيصال المرتجع له حفظ/مشاركة PDF أيضاً
  (`return-<رقم>.pdf`). الفواتير الطويلة تتوزع على صفحات A4.
- رسائل نجاح/فشل واضحة بالعربية والإنجليزية.

## إصلاح تداخل النصوص (1.10.4)

- السبب الجذري: محتوى `AppCard` كان يُرسم داخل `Box` فتتراكب العناصر المتعددة فوق بعضها (شاشة الوردية: فتح/ملخص/حركة كاش/إغلاق، وكل بطاقة متعددة العناصر). الآن المحتوى داخل `Column` فيتكدّس عمودياً بمسافات واضحة.
- ارتفاعات الأزرار الثابتة (48/52dp) وشريط التنقل (86dp) أصبحت حداً أدنى مرناً حتى لا تُقصّ النصوص عند تكبير الخط.

## الاسم في الواجهات (1.10.3)

- بطلب المالك: الاسم في الواجهات الرئيسية **CASHIER** فقط دون «by MZ» —
  شارة بطاقة الرئيسية، شاشات الدخول، اسم التطبيق على المشغّل، شاشة
  التجهيز، وفوتر الفواتير (A4/PDF والحراري وبطاقة داخل التطبيق
  والنسخ/المشاركة). بيانات المطوّر MZ ورقم التواصل تبقى بهدوء في قسم
  «عن التطبيق» أسفل الإعدادات فقط.

## تصميم فواتير بريميوم (1.10.2)

- الهيكل على نموذج اختاره المالك: شريط داكن كبير فيه «فاتورة» بيضاء
  ضخمة وشعار/اسم المحل مقابله، «فاتورة إلى:» للعميل، رقم # وتاريخ،
  جدول NO/اسم الصنف/سعر القطعة/العدد/المجموع، قواعد وتعليمات
  الاسترجاع (14 يوماً) مقابل المجاميع، «مع خالص الشكر»، وشريط تذييل
  داكن بهاتف المحل — بألوان MZ الزرقاء.

- **A4/A5 وPDF:** شريط تدرّج بهوية MZ (أزرق غامق/أزرق الشعار/سماوي)
  فيه شعار المحل واسم المحل والهاتف، شارة رقم فاتورة، بطاقات بيانات
  (تاريخ/عميل/دفع/بائع)، جدول أصناف بصفوف متناوبة وأنواع وإضافات
  ووزن، بطاقة مجاميع بإجمالي كبير متدرّج، وفوتر شكر + CASHIER by MZ
  قرب أسفل الصفحة فلا تبدو فاتورة الصنف الواحد فارغة.
- **الحراري 58/80:** نفس الهوية أبيض/أسود — شريط علوي/سفلي، رقم
  فاتورة في شريط أسود، خطوط منقّطة، وإجمالي كبير داخل صندوق بإطار
  سميك. المرتجع وتقرير Z بنفس الأسلوب.
- **داخل التطبيق:** حوار «تم البيع بنجاح» وتفاصيل الفاتورة يعرضان
  بطاقة فاتورة مصممة قابلة للتمرير بدل النص الخام، والنسخ/المشاركة
  نص نظيف بخطوط ─ بدل ===.

## إصلاح شعار المحل (1.10.1)

- سبب «اخترت الشعار وما ظهر في أي حتة»: الصورة كانت تُقرأ من المعرض
  ثلاث مرات (بعض المعارض تسمح بفتح واحد فقط فتفشل بصمت)، واسم ملف
  الشعار كان ثابتاً فلا يتغير المسار المخزّن عند الاستبدال فتبقى
  المعاينة قديمة/فارغة. الآن: قراءة واحدة في الذاكرة، اسم ملف فريد
  لكل حفظ، تحقق من قراءة الملف بعد كتابته، ورسالة خطأ واضحة عند فشل
  صورة غير صالحة بدل الصمت.
- الشعار يظهر فوراً في الإعدادات (معاينة + تغيير/إزالة)، وأعلى
  التطبيق بجانب اسم المحل، وفي بطاقة الرئيسية، وفي حوار «تم البيع
  بنجاح»، وعلى الفواتير الحرارية وA4/طباعة النظام كما كان — دون قصّ
  (Fit) وبنفس صورته الأصلية.
- يبقى محفوظاً في التخزين الداخلي بعد إعادة التشغيل والتحديث،
  ويسافر داخل النسخة الاحتياطية (base64) ويعود عند الاستعادة.
  الصور الكبيرة تُصغّر إلى 1024px كحد أقصى.

## مراجعة دقيقة ثانية (1.9.3)

- المزامنة: السحب لم يعد يمسح حقول الوزن/البرومو/الأنواع؛ دفع كامل قبل السحب،
  قراءة من الخادم، تخطي العناصر ذات تغييرات معلّقة، عزل العناصر الفاشلة
  تكراراً، ومزامنة جداول الأنواع والإضافات والبرومو والموردين والمشتريات.
- المال: الربح يخصم الخصم والبرومو فعلياً؛ المرتجع يردّ تناسبياً بسقف
  تراكمي ويعيد مخزون النوع؛ إلغاء الفاتورة يعيد المخزون واستخدام البرومو؛
  منع البيع بمخزون غير كافٍ وبسداد نقدي ناقص؛ خصم الموظف بحد أقصى 10%.
- النسخة الاحتياطية v2 تشمل كل الجداول، وملف تالف لا يمسح شيئاً.
  «مسح كل البيانات» يُزامن الحذف فلا تعود البيانات من السحابة.
- الماسح يفصل الكاميرا عند الإغلاق؛ فاتورة حرارية طويلة لا تُقصّ؛
  فواتير A4/المشاركة بلغة التطبيق وبكل التفاصيل؛ ترجمات إنجليزية كاملة؛
  صياغة عربية فصيحة موحّدة.

## الاستيراد والميزان والمتغيرات والعروض والموردون (1.9.0)

- **استيراد المنتجات (للمدير):** من شاشة المنتجات — زر **استيراد منتجات**
  يفتح ملف **CSV أو Excel (.xlsx)**، وتظهر **معاينة** (عدد المنتجات وأول
  صفوف وأي تنبيهات من الملف) قبل التأكيد، ثم **تقرير** بعد الاستيراد:
  كم أُضيف وكم حُدّث وكم تُخطّي مع الأسباب. المنتج الموجود بنفس الباركود
  أو الاسم يتحدّث ولا يتكرر. زر **قالب الاستيراد** يشارك ملف CSV جاهزاً
  للتعبئة في Excel ثم الاستيراد.
- **باركود الميزان:** من **الإعدادات ← باركود الميزان**: تفعيل، بادئات
  الميزان (الافتراضي 20,21,22)، طول كود الصنف، القيمة المطبوعة (الوزن أو
  السعر)، والخانات العشرية. كل صنف موزون يُعلَّم من تعديل المنتج بخيار
  **«يباع بالوزن»** مع **كود الميزان** الخاص به، وسعر البيع يكون سعر
  الكيلو؛ مسح باركود الميزان في الكاشير يضيف الصنف بوزنه/سعره تلقائياً.
- **المتغيرات والإضافات:** داخل تعديل المنتج قسمان قابلان للطيّ:
  **المتغيرات** (مقاسات/نكهات — اسم وسعر وتكلفة ومخزون وباركود خاص لكل
  متغير) و**الإضافات** (إضافات اختيارية بسعر إضافي عند البيع، مع
  تفعيل/إيقاف كل إضافة). تُضاف لمنتج محفوظ أصلاً.
- **أكواد العروض (للمدير):** من **الإعدادات ← أكواد العروض**: إنشاء
  وتعديل وحذف أكواد خصم **بنسبة مئوية أو مبلغ ثابت**، مع حد أدنى
  لإجمالي الفاتورة، وتاريخ انتهاء اختياري، وحد استخدام اختياري،
  وتفعيل/إيقاف. القائمة تعرض حالة كل كود (مفعّل/موقوف/منتهي/استُنفد)
  وعدد مرات استخدامه، والكاشير يطبّق الكود عند الدفع.
- **الموردون والمشتريات (للمدير):** شاشة **الموردون والمشتريات** (من سجل
  المبيعات): قائمة موردين مع **المستحق لكل مورد** وإجمالي المستحق،
  إضافة/تعديل/حذف مورد، **استلام مشتريات** (اختيار المورد وأصناف
  بكميات وتكلفة وحدة والمبلغ المدفوع الآن والباقي آجلاً — البضاعة تدخل
  المخزون فوراً)، **تسجيل دفعة للمورد** (نقداً/تحويل، مع زر سداد كامل
  المستحق)، و**سجل مشتريات** بكل عملية استلام وإجماليها ومدفوعها
  ومتبقيها.

## الطابعات الحرارية (1.8.0)

دعم مباشر للطابعات الحرارية ESC/POS بثلاث طرق اتصال، من
**الإعدادات ← الطابعات**:

- **بلوتوث:** اختيار طابعة مقترنة بالهاتف (الاقتران من إعدادات بلوتوث
  الهاتف أولاً)، مع طلب إذن البلوتوث على أندرويد 12+.
- **WiFi / شبكة:** إدخال عنوان IP الطابعة والمنفذ (غالباً 9100).
- **USB:** توصيل الطابعة بكيبل OTG واختيارها، مع طلب إذن USB.
- **عرض الورق:** 58mm أو 80mm.
- **طباعة تلقائية بعد كل بيع** (اختيارية): لو الطابعة ما ردت، البيع
  بيكمل عادي وتظهر رسالة تنبيه واضحة بالعربي.
- **اختبار طباعة** من الإعدادات قبل الاعتماد عليها.

الفاتورة العربية تُرسم كصورة (شعار المحل، الأصناف، الإجمالي، طريقة
الدفع، الدين المتبقي) وتُرسل كصورة نقطية ESC/POS، فتطلع الحروف
العربية سليمة حتى في الطابعات التي لا تدعم العربية أصلاً. نفس الطريق
لطباعة إيصال المرتجع وتقرير الوردية Z، وإعادة طباعة أي فاتورة.
طباعة نظام أندرويد (A4 / PDF) ما زالت متاحة كخيار بديل.

## الواجهة المتكيفة مع حجم الشاشة (1.7.0)

الواجهة تتكيف تلقائياً مع **عرض النافذة** (Material 3 Window Size
Classes)، وتتفاعل أيضاً مع تدوير الجهاز وطيّ/فتح الأجهزة القابلة للطي
وتقسيم الشاشة (Split Screen). المنطق والبيانات والصلاحيات لا تتغير —
التغيير في التخطيط فقط:

- **Compact — هاتف (العرض أقل من 600dp):** التخطيط الأصلي كما هو:
  عمود واحد وشريط تنقل سفلي (الرئيسية / الكاشير / المنتجات / العملاء /
  التقارير للمدير).
- **Medium — قابل للطي أو تابلت صغير (600–840dp)، أو هاتف بالعرض:**
  يختفي الشريط السفلي ويظهر **شريط تنقل جانبي (Navigation Rail)** في
  جهة البداية (اليمين بالعربية، اليسار بالإنجليزية) بنفس الوجهات
  والصلاحيات، وتستفيد الشاشات من العرض الإضافي (شبكات وأعمدة أوسع).
- **Expanded — تابلت أو نافذة عريضة (840dp فأكثر):** شريط جانبي أيضاً،
  مع تخطيطات متعددة الأعمدة و**حد أقصى لعرض المحتوى** (نحو 1100dp)
  متمركز في الشاشة حتى لا يتمدد المحتوى بلا حد على الشاشات الكبيرة.
- **شاشات الحساب** (الدخول / إنشاء الحساب / تأكيد الإيميل / إعداد
  المدير) على الشاشات المتوسطة والكبيرة تظهر متمركزة عمودياً داخل
  بطاقة بعرض أقصى نحو 480dp، وتبقى قابلة للتمرير في الوضع الأفقي أو
  النوافذ القصيرة حتى لا يُقصّ أي محتوى.

## أول تشغيل — الحسابات والصلاحيات (1.4.0)

- **أول تشغيل على الجهاز:** أول شخص يسجّل بالإيميل وكلمة السر ويؤكّد
  إيميله برابط التأكيد الذي يرسله Firebase يصبح **المدير** (يُطلب اسمه
  بعد التأكيد). نسيان كلمة السر يُستعاد برابط يصل الإيميل.
- **المدير ينشئ حسابات الموظفين من داخل التطبيق** (الإعدادات ←
  الموظفون ← إنشاء حساب موظف): اسم الموظف + إيميله + كلمة سر مؤقتة
  يحددها المدير. يصل الموظف رابط تأكيد على إيميله؛ يدوسه أولاً ثم
  يسجّل الدخول بكلمة السر المؤقتة، ويقدر يغيّرها في أي وقت من «نسيت
  كلمة السر». إنشاء الحساب يحتاج إنترنت، ولا يقطع جلسة المدير.
- الأدوار محفوظة محلياً على الجهاز مربوطة بمعرّف حساب Firebase (UID):
  حساب غير مربوط بهذا المحل لا يقدر يدخل، والموظف الموقوف تظهر له
  رسالة «تم إيقاف حسابك، راجع المدير».
- جلسة كل مستخدم تبقى محفوظة: التطبيق يفتح بعد تسجيل الدخول **دون
  إنترنت**، والتحقق من الدور محلي بالكامل.
- **المدير** يقدر يعمل كل شيء، وينشئ حسابات الموظفين ويوقفهم/يفعّلهم
  ويزيل ربطهم بالمحل من الإعدادات ← الموظفون (الإزالة تفصل الحساب عن
  المحل ولا تحذف حساب الإيميل نفسه). لا يقدر يوقف أو يزيل نفسه.
- **الموظف** يرى الكاشير والمنتجات والعملاء فقط: يقدر يبيع، ويضيف
  عميلاً، ويسجّل دفعات دين. لا يقدر يفتح التقارير والمصروفات
  والإعدادات، ولا يعدّل الأسعار والتكلفة، ولا يستخدم البيانات
  التجريبية أو مسح البيانات. الحماية مفروضة في التنقل وفي منطق
  التطبيق (ViewModel) معاً.
- تسجيل الخروج من أيقونة الخروج في الشريط العلوي أو من الإعدادات ←
  حسابي؛ للدخول مجدداً يحتاج الإيميل وكلمة السر وإنترنت.
- **الترقية من 1.3.0:** حسابات الـ PIN القديمة لا تُرحَّل (لا ترتبط
  بحساب إيميل)؛ أول حساب مؤكد يدخل بعد الترقية يصبح المدير من جديد،
  وبيانات المحل (منتجات/عملاء/مبيعات) تبقى كما هي.

## إعداد Firebase Auth (حسابات المدير والموظفين)

- ملف الإعدادات `app/google-services.json` موجود في المشروع (مشروع
  Firebase باسم **cashier-mz**، حزمة `com.moaz.cashier`).
- **شرط أساسي:** يجب تفعيل موفّر **Email/Password** في Firebase Console:
  ‏Authentication ← Sign-in method ← Email/Password ← Enable. بدون
  التفعيل سيفشل التسجيل والدخول برسالة «غير مفعّل».
- إيميل التأكيد وإيميل استعادة كلمة السر يرسلهما Firebase نفسه من
  عنوانه الافتراضي؛ يمكن تخصيص نصهما وشكلهما من
  ‏Authentication ← Templates في الكونسول.
- عمليات الحساب (تسجيل، دخول، تأكيد، استعادة، إنشاء موظف) تحتاج
  إنترنت؛ أما فتح التطبيق والبيع بعد تسجيل الدخول فيعملان دون إنترنت
  بالكامل.

## نظام الأموال والعملات

- كل المبالغ تُخزّن **بوحدات صغيرة صحيحة** (قروش/سنتات) من نوع `Long`
  (`priceMinor`، `totalMinor`، ...) — لا توجد أي أموال عشرية (Double) في
  التطبيق، فلا أخطاء تقريب صامتة.
- جدول **عملات** فيه: الجنيه السوداني (الأساسية، `ج.س`)، الدولار، الجنيه
  المصري، الريال السعودي، الدرهم الإماراتي — لكل عملة اسم عربي ورمز وعدد
  خانات عشرية وسعر صرف مقابل العملة الأساسية.
- المدير يعدّل أسعار الصرف ويختار العملة الأساسية من الإعدادات. أسعار
  الصرف الافتراضية تقريبية (الدولار = 11,000 ج.س) ويجب تعديلها حسب السوق.
- شاشة الكاشير تعرض الإجمالي بالعملة الأساسية وبعملة أخرى مختارة،
  والتقارير تُعرض بالعملة الأساسية مع إمكانية التبديل.
- تنبيه: تغيير العملة الأساسية يعدّل أسعار الصرف تلقائياً لكنه **لا يحوّل
  المبالغ المحفوظة سابقاً** — الأفضل اختيار العملة الأساسية قبل إدخال البيانات.
- قواعد التقريب: إدخال المبالغ والتحويل بين العملات يقرّبان نصف-لأعلى
  (half-up) لأقرب وحدة صغيرة، وحسابات البيع والخصم والباقي أعداد صحيحة دقيقة.

## قاعدة البيانات والترحيل (Migration)

- إصدار قاعدة البيانات الحالي: **6** (منه جداول الجرد
  `stocktakes`/`stocktake_items` من 1.10.15).
- الترقية من الإصدار 1 إلى 2 تتم بترحيل حقيقي (`MIGRATION_1_2`) يحوّل
  المبالغ العشرية القديمة إلى وحدات صغيرة (`ROUND(amount * 100)`) وينشئ
  الجداول الجديدة ويزرع العملات — **بيانات المحل لا تُمسح أبداً عند
  الترقية** (لا يوجد destructive fallback).
- الترقية من 2 إلى 3 (`MIGRATION_2_3`) تحوّل جدول المستخدمين إلى ربط
  حسابات Firebase (UID/الاسم/الإيميل/الدور/التفعيل) وتسقط صفوف الـ PIN
  القديمة فقط؛ باقي الجداول لا تُلمس.
- ملاحظة: الترحيل يفترض أن مبالغ الإصدار 1 كانت بالجنيه السوداني بخانتين
  عشريتين، وهو الافتراض الصحيح لبيانات التطبيق الحالية.

## المزامنة السحابية والعمل دون إنترنت

- التطبيق يعمل **دون إنترنت بالكامل**: كل العمليات محلية، والبيع لا ينتظر
  الشبكة أبداً.
- كل تغيير محلي يُسجّل في **قائمة انتظار (outbox)** داخل نفس معاملة قاعدة
  البيانات، ومؤشر حالة المزامنة يظهر في الشريط العلوي
  (متزامن ✓ / بانتظار المزامنة / دون اتصال).
- المزامنة اختيارية عبر **Cloud Firestore** (نفس مشروع Firebase الخاص
  بالحسابات `cashier-mz`): تُحفظ بيانات المحل تحت
  `shops/{uid المدير}/{المجموعة}/{المعرف}` لمجموعات `products`،
  `customers`، `sales`، `sale_items`، `expenses`، `payments`،
  `currencies`، `settings` (إعدادات المحل المشتركة فقط: الاسم
  والهاتف والعملة الأساسية ونوع النشاط ونقاط الولاء والميزان)،
  `stocktakes`، `stocktake_items` وغيرها (المبالغ أرقام صحيحة
  بوحدات صغيرة). تتم المزامنة تلقائياً عند تسجيل الدخول وبعد
  العمليات، ويدوياً من الإعدادات ← المزامنة السحابية ← "مزامنة
  الآن". لا توجد مفاتيح تُدخل يدوياً.
- **الموظفون يزامنون نفس بيانات المحل** من هواتفهم تحت
  `shops/{uid المدير}` عبر عضويتهم السحابية (انظر 1.10.15 بالأسفل)؛
  إعدادات الجهاز المحلية (اللغة، المظهر، الطابعة، مسار الشعار) لا
  تُزامَن أبداً.
- **إذا لم تُفعّل Firestore بعد يعمل التطبيق بالكامل دون إنترنت** كما
  هو؛ تظهر رسالة «المزامنة السحابية غير مفعّلة بعد» وتبقى التغييرات في
  قائمة الانتظار حتى التفعيل، والبيع لا يتوقف أبداً بسبب المزامنة.

### تفعيل المزامنة (مرة واحدة من صاحب المشروع)

1. افتح [Firebase Console](https://console.firebase.google.com) واختر
   مشروع `cashier-mz`.
2. من القائمة: **Build ← Firestore Database ← Create database**.
3. اختر **Start in production mode** ثم اختر موقع قاعدة البيانات
   (Location) الأقرب، واضغط **Enable**.
4. افتح تبويب **Rules**، امسح القواعد الافتراضية والصق القواعد التالية
   بالضبط، ثم اضغط **Publish**:

   ```
   rules_version = '2';
   service cloud.firestore {
     match /databases/{database}/documents {

       function signedIn() {
         return request.auth != null;
       }
       function myEmail() {
         return request.auth.token.email.lower();
       }
       function emailVerified() {
         return signedIn()
           && request.auth.token.email_verified == true;
       }
       function isManagerOf(ownerUid) {
         return emailVerified() && request.auth.uid == ownerUid;
       }
       function isActiveEmployee(ownerUid) {
         return emailVerified()
           && exists(/databases/$(database)/documents/memberships/$(request.auth.uid))
           && get(/databases/$(database)/documents/memberships/$(request.auth.uid)).data.ownerUid == ownerUid
           && get(/databases/$(database)/documents/memberships/$(request.auth.uid)).data.role == 'EMPLOYEE'
           && get(/databases/$(database)/documents/memberships/$(request.auth.uid)).data.active == true;
       }
       function validMembership(data, uid) {
         return data.keys().hasOnly(
             ['ownerUid', 'role', 'name', 'email', 'active'])
           && data.ownerUid is string
           && data.ownerUid.size() > 0 && data.ownerUid.size() <= 128
           && data.name is string
           && data.name.size() > 0 && data.name.size() <= 100
           && data.email is string && data.email.size() <= 254
           && data.email == data.email.lower()
           && data.active is bool
           && ((data.ownerUid == uid && data.role == 'MANAGER')
             || (data.ownerUid != uid && data.role == 'EMPLOYEE'));
       }
       function validInvite(data, email) {
         return data.keys().hasOnly(
             ['ownerUid', 'role', 'name', 'email', 'active'])
           && data.ownerUid is string
           && data.ownerUid.size() > 0 && data.ownerUid.size() <= 128
           && data.role == 'EMPLOYEE'
           && data.name is string
           && data.name.size() > 0 && data.name.size() <= 100
           && data.email == email && email == email.lower()
           && data.active is bool;
       }
       function isInviteClaim(uid) {
         let invite = get(
           /databases/$(database)/documents/invites/$(myEmail()));
         return emailVerified()
           && uid == request.auth.uid
           && invite != null
           && invite.data.active == true
           && request.resource.data.ownerUid == invite.data.ownerUid
           && request.resource.data.role == invite.data.role
           && request.resource.data.name == invite.data.name
           && request.resource.data.email == invite.data.email
           && request.resource.data.active == invite.data.active
           // Claim is valid only in a batch that deletes the invite,
           // so it can never be re-claimed after deactivation.
           && getAfter(
             /databases/$(database)/documents/invites/$(myEmail())) == null;
       }
       function hasManagerMembership() {
         return emailVerified()
           && exists(/databases/$(database)/documents/memberships/$(request.auth.uid))
           && get(/databases/$(database)/documents/memberships/$(request.auth.uid)).data.ownerUid == request.auth.uid
           && get(/databases/$(database)/documents/memberships/$(request.auth.uid)).data.role == 'MANAGER'
           && get(/databases/$(database)/documents/memberships/$(request.auth.uid)).data.active == true;
       }

       match /memberships/{uid} {
         allow get: if signedIn()
           && (request.auth.uid == uid
             || resource.data.ownerUid == request.auth.uid);
         allow list: if signedIn()
           && resource.data.ownerUid == request.auth.uid;
         allow create: if emailVerified()
           && validMembership(request.resource.data, uid)
           && (request.resource.data.ownerUid == request.auth.uid
             || isInviteClaim(uid));
         allow update: if emailVerified()
           && validMembership(request.resource.data, uid)
           && ((resource.data.ownerUid == request.auth.uid
               && request.resource.data.ownerUid
                 == resource.data.ownerUid
               && request.resource.data.role == resource.data.role)
             || isInviteClaim(uid));
         allow delete: if false;
       }

       match /invites/{email} {
         allow get: if signedIn()
           && (resource.data.ownerUid == request.auth.uid
             || (emailVerified() && email == myEmail()));
         allow list: if signedIn()
           && resource.data.ownerUid == request.auth.uid;
         // Only a verified manager with a real shop may invite.
         allow create: if hasManagerMembership()
           && validInvite(request.resource.data, email)
           && request.resource.data.ownerUid == request.auth.uid;
         allow update: if hasManagerMembership()
           && validInvite(request.resource.data, email)
           && resource.data.ownerUid == request.auth.uid
           && request.resource.data.ownerUid
             == resource.data.ownerUid;
         allow delete: if signedIn()
           && (resource.data.ownerUid == request.auth.uid
             || (emailVerified() && email == myEmail()));
       }

       // Shop data, least privilege (v1.10.21):
       // - Manager: full access to own shop.
       // - Active employee: read what selling needs; create/update
       //   sales, customers, stock; NEVER delete anything; never
       //   write settings/currencies/promos/suppliers/purchases/
       //   expenses. Email must be verified for any shop access.
       match /shops/{ownerUid}/{collection}/{docId} {
         allow read: if isManagerOf(ownerUid)
           || (isActiveEmployee(ownerUid)
             && collection in [
               'settings', 'currencies', 'products',
               'product_variants', 'product_addons', 'customers',
               'promo_codes', 'sales', 'sale_items', 'payments',
               'sale_returns', 'sale_return_items',
               'stocktakes', 'stocktake_items'
             ]);
         allow create, update: if isManagerOf(ownerUid)
           || (isActiveEmployee(ownerUid)
             && collection in [
               'products', 'product_variants', 'customers',
               'sales', 'sale_items', 'payments',
               'sale_returns', 'sale_return_items',
               'stocktakes', 'stocktake_items'
             ]);
         // Employee may only increment a promo usage counter by one.
      allow update: if isActiveEmployee(ownerUid)
        && collection == 'promo_codes'
        && request.resource.data.diff(resource.data)
          .affectedKeys().hasOnly(['usedCount'])
        && request.resource.data.usedCount
          == resource.data.usedCount + 1;
      allow delete: if isManagerOf(ownerUid);
       }
     }
   }
   ```

   هذه القواعد تعني: بيانات كل محل (`shops/{uid المدير}`) يقرأها
   ويكتبها المدير صاحبها أو موظف **مفعّل** مرتبط بنفس المحل فقط؛
   عضويات المحل (`memberships/{uid}`) ودعوات الربط
   (`invites/{الإيميل}`) لا يكتبها إلا مدير المحل، والموظف لا يقدر
   إلا أن يطالب بدعوة موجهة لإيميله المؤكد كما كتبها المدير بالضبط
   (نفس المحل والدور والاسم) فيُكتب عضويته وتُحذف الدعوة في عملية
   واحدة. عضوية محل آخر لا يمكن سرقتها أو تحويلها، والإيقاف يكون
   بتعطيل العضوية (`active=false`) لا حذفها.

   > **مهم (1.10.15):** إن كانت عندك القواعد القديمة (المدير فقط)
   > منشورة، استبدلها بهذه القواعد كاملة واضغط **Publish**؛ بدونها
   > لن يجد الموظف المحل من هاتفه ولن تتم مزامنة الموظفين (يظهر
   > رفض وصول من Firestore)، لكن العمل المحلي دون إنترنت يستمر.
5. في التطبيق: سجّل دخول المدير مرة واحدة (تُكتب عضويته السحابية
   وتُرحَّل عضويات الموظفين المحليين القدامى تلقائياً)، ثم اضغط
   "مزامنة الآن" من الإعدادات ← المزامنة السحابية.
6. أنشئ حسابات الموظفين أو اربط حساباتهم الموجودة بالإيميل من
   الإعدادات ← الموظفون؛ يدخل الموظف بحسابه المؤكد من أي هاتف
   فيجد المحل تلقائياً.

حدود النسخة الحالية (موثقة بصراحة): معرفات الصفوف أرقام محلية متسلسلة،
فقد تتصادم بين هاتفين؛ لذلك الاستخدام الآمن حالياً هو **النسخ
الاحتياطي والاستعادة على جهاز واحد** (أو جهاز بديل بعد فقدان الهاتف).
المزامنة بين أجهزة متعددة بشكل كامل تحتاج UUIDs وطوابع تحديث وحل
تعارضات. الحذف من جهاز آخر لا ينتشر عند التنزيل (last-write-wins
بالمعرف).

## اختبارات البناء (BUILD-TESTS)

- **GitHub Actions** يبني التطبيق عند كل دفع إلى `main` في مستودع
  `simawi/cashier-native` عبر ملف `.github/workflows/android.yml`:
  JDK 17 + Gradle 8.7 + `gradle assembleRelease`، ويرفع ملف
  `app-release.apk` كـ Artifact باسم `Cashier-APK`. نجاح البناء يعني أن
  الكود يترجم ويرتبط كاملاً (Kotlin + Compose + Room) دون أخطاء.
- **اختبارات الوحدة** في `app/src/test` (JUnit فقط، دون اعتماد على
  Android) تغطي: تحليل وتنسيق المبالغ بالوحدات الصغيرة، التحويل بين
  العملات وأسعار الصرف، حسابات البيع (المجموع، الخصم، الباقي، الدين،
  الربح)، قرار دخول الحسابات وربط الأدوار، وكاتب/قارئ JSON الخاص بالمزامنة.
- تشغيل الاختبارات محلياً:

  ```
  ./gradlew testDebugUnitTest
  ```

  أو من Android Studio: زر يمين على مجلد `app/src/test` ← Run Tests.
- ملاحظة: ملف الـ Workflow الحالي يبني الـ APK فقط؛ يُنصح لاحقاً بإضافة
  خطوة `gradle testDebugUnitTest` قبل البناء حتى تعمل الاختبارات في CI أيضاً.

## فتح المشروع في Android Studio

1. افتح **Android Studio** (إصدار Hedgehog أو أحدث، مع JDK 17).
2. اختر **Open** ثم اختر مجلد `CashierApp` (المجلد الذي يحتوي ملف
   `settings.gradle.kts`).
3. انتظر اكتمال **Gradle Sync** (يحتاج إنترنت أول مرة لتنزيل المكتبات).
4. وصّل هاتفاً بنظام Android (أو شغّل محاكياً) ثم اضغط **Run**.

## بناء ملف APK

من داخل Android Studio:

```
Build > Build App Bundle(s) / APK(s) > Build APK(s)
```

سيظهر ملف APK في:

```
app/build/outputs/apk/debug/app-debug.apk
```

لنسخة الإصدار (Release) فعّل التوقيع أولاً من
`Build > Generate Signed App Bundle / APK`.
أو ادفع الكود إلى GitHub وسيبني GitHub Actions ملف `app-release.apk`
تلقائياً (انظر قسم اختبارات البناء).

## معلومات تقنية

- اللغة: **Kotlin** + واجهة **Jetpack Compose** (Material 3)
- الهوية: ألوان شعار CASHIER by MZ (أزرق غامق `#0B3C8C` + أزرق الشعار `#0E7FE0` + سماوي `#22C3EE`)، عربي RTL كامل،
  وضع ليلي يتبع النظام مع خيار يدوي، أهداف لمس لا تقل عن 48dp
- قاعدة البيانات: **Room** (SQLite) إصدار 6 — أموال بوحدات صغيرة
  صحيحة، ترحيل آمن متسلسل من الإصدار 1 دون فقدان بيانات المحل
- اسم الحزمة: `com.moaz.cashier`
- الحد الأدنى: Android 7.0 (API 24) — المستهدف: API 34
- اسم التطبيق الظاهر: **CASHIER** (من 1.10.3؛ «by MZ» في «عن التطبيق» فقط)
- الإصدار الحالي: **1.8.0** (versionCode 9) — طابعات حرارية
  (بلوتوث/WiFi/USB) فوق واجهة 1.7.0 المتكيفة، وقبلها **1.7.0**
  (versionCode 8) — واجهة متكيفة مع حجم
  الشاشة (هاتف / قابل للطي / تابلت، شريط تنقل جانبي على الشاشات
  الأوسع) فوق مزايا 1.6.0: كل أفكار المستوى الأول من
  بحث المنافسين: مرتجعات/استبدال من فاتورة سابقة مع إيصال مطبوع،
  وردية وموازنة صندوق بتقرير Z مطبوع، تعليق فواتير واسترجاعها،
  دفع مقسّم (نقداً + تحويل + دين)، تقارير موظفين وتصدير
  Excel/CSV، نسخ احتياطي واستعادة (للمدير)، مسح باركود بالكاميرا
  (CameraX + ML Kit) في الكاشير ومحرر المنتج، سجل تدقيق للعمليات
  الحساسة (للمدير)، وتذكير ديون عبر واتساب. فوق أساس 1.5.0: طباعة
  فواتير، شعار محل خاص، عربي/English، مزامنة Firestore مرتبطة
  بحساب المدير (دون رابط أو مفتاح)
- يعمل دون إنترنت تماماً بعد تسجيل الدخول — المزامنة السحابية اختيارية
  عبر Cloud Firestore.

## v1.9.1 — تدقيق واجهة شامل
- إصلاح قصّ عنوان/توجيه نافذة مسح الباركود، ورسائل البحث الفارغة
  («لا توجد نتائج للبحث» مقابل «لا يوجد … بعد») مع بحث عربي ذكي
  (همزات/ة/ى/أرقام عربية) في العملاء والمنتجات والكاشير والموردين.
- زر الإضافة العائم لا يغطي المحتوى أبداً؛ تباين الوضع الداكن،
  أهداف لمس ≥48dp، لوحة مفاتيح وIME في كل النماذج، تأكيد تسجيل
  الخروج، ومنع إتمام البيع مرتين أو بمبلغ مدفوع غير صالح.

## ماسح باركود بملء الشاشة (1.9.2)

- الكاميرا تفتح بملء الشاشة كما هي دون حواف أو إطار أبيض؛ فوقها فقط زر إغلاق وكشاف ونص توجيه وإطار مسح خفيف.

## هوية التصميم (1.10.0)

اعتماد **Kotlin + Jetpack Compose + Material 3 Expressive** مع
**Clean Architecture** و**Custom Design System** بهوية بصرية مستقلة:
Material 3 أساس تقني فقط، والألوان والبطاقات والأيقونات والتنقل
والتفاعلات بهوية CASHIER by MZ الخاصة (أزرق غامق #0B3C8C، أزرق
الشعار #0E7FE0، سماوي #22C3EE، أسود) — دون التضحية بأي وظيفة.

- **رموز التصميم** في `ui/theme/Theme.kt`: `MzColors`، `MzSpacing`،
  `MzRadius` (زوايا تعبيرية كبيرة)، `MzElevation`، `MzMotion`
  (توقيتات ونوابض)، `MzGradients`، وخطوط عربية بمقياس موحّد وأرقام
  مال جدولية (tnum). لا ألوان مكتوبة يدوياً في الشاشات.
- **المكونات** في `ui/components/Common.kt`: بطاقات وأزرار بانكماش
  نابضي عند الضغط، حقول غائرة نغمية، شارات أيقونات، حالات فارغة،
  هيكل تحميل بلمعة، ورسم بياني Compose مخصص (أعمدة متدرجة تنمو
  بحركة، قيم فوق الأعمدة، إبراز الأعلى).
- **الحركة:** انتقالات تبويبات fade+slide+scale واعية باتجاه اللغة
  (RTL/LTR) مع حفظ حالة كل تبويب، أيقونة تنقل سفلي تكبر عند
  الاختيار، وعدّاد متحرك لمبيعات اليوم في بطاقة الرئيسية المتدرجة.
- **الأيقونات:** Material Symbols عبر material-icons-extended داخل
  حاويات موحدة.
- **المعمارية:** طبقات واضحة — `data` (Room/Repository)، `money`
  (حسابات مالية دقيقة)، `auth`، `sync`، `printer`، `ui`
  (شاشات + مكونات + ثيم) مع **ViewModel + StateFlow** لإدارة الحالة.
- **مؤجل عمداً:** Navigation 3 (ما زالت تجريبية/ألفا وقت الكتابة —
  خطر كسر البناء؛ التنقل الحالي NavHost مستقر ويحفظ الحالة)، وخط
  عربي مضمّن (يحتاج ملف خط مرخّص؛ خط النظام العربي مستخدم حالياً).

## 1.10.9 — محرر العميل ولوحة المفاتيح

- محرر سفلي موحّد `EditorSheet` آمن مع لوحة المفاتيح (Dialog بـ
  decorFitsSystemWindows=false + imePadding + تمرير + زر حفظ مثبّت
  فوق لوحة المفاتيح في محرر العميل) بدل ModalBottomSheet الذي لم
  يكن يوصل حشوة لوحة المفاتيح، فكانت تغطي رقم الهاتف وزر الحفظ.
  طُبّق على: العميل، تسجيل الدفعة، المنتج، المصروف، تفاصيل
  الفاتورة/المرتجع، استلام المشتريات، الدفع/الفواتير المعلّقة
  والأنواع/الإضافات في الكاشير. حوارات المورد/دفعة المورد/كود
  العرض/الموظف أصبحت decorFitsSystemWindows=false + imePadding.
  و`adjustResize` في الـ Manifest.
- تعديل العميل بعد الحفظ: الضغط على بطاقة العميل أو أيقونة التعديل
  (للمدير فقط) يفتح نفس المحرر مملوءاً بالاسم/الهاتف/الملاحظة،
  والحفظ يحدّث القائمة والدين واسم العميل في الفواتير، مع قيد في
  سجل التدقيق (CUSTOMER_EDIT).

## 1.10.10 — نقل استيراد المنتجات

- أُزيل زرا «استيراد منتجات» و«قالب الاستيراد» الكبيران والنص
  الشارح الطويل من قائمة المنتجات، وانتقلا إلى قائمة «أدوات
  المنتجات» (⋮) في ترويسة الشاشة، للمدير فقط، بنفس الوظيفة.
  النص الشارح أصبح داخل حوار معاينة الاستيراد. قائمة المنتجات
  تبدأ مباشرة بعد البحث والفلاتر.

## 1.10.11 — حفظ التصدير في الهاتف

- كل تصدير ملف أصبح يعرض اختياراً عند الضغط: **حفظ في الهاتف**
  (منتقي ملفات النظام SAF — المستخدم يختار المجلد والاسم، دون أي
  إذن تخزين) أو **مشاركة** (واتساب وغيره كما كان). قبلها كان
  التصدير يفتح المشاركة فقط ولا يمكن حفظ الملف على الهاتف.
- يشمل: مبيعات Excel/CSV وتقرير الموظفين (التقارير)، النسخة
  الاحتياطية والمبيعات والمنتجات والعملاء والديون (الإعدادات)،
  وقالب استيراد المنتجات (أدوات المنتجات). فاتورة PDF لها حفظها
  أصلاً منذ 1.10.5.
- إلغاء منتقي الحفظ صامت، والنجاح/الفشل برسالة عربية واضحة
  («تم حفظ الملف في الهاتف»).

## 1.10.12 — إصلاح فشل البناء

- بناءا 1.10.9 و1.10.10 فشلا في GitHub (Build release APK and
  AAB) رغم نجاح 1.10.8: مكوّن `EditorSheet` الجديد في
  `Common.kt` كان يستخدم `verticalScroll` و`rememberScrollState`
  دون استيرادهما، فتوقفت الترجمة عند مرجعين غير محلولين،
  وورثت 1.10.10 و1.10.11 نفس الخطأ.
- أُضيف الاستيرادان، ورُوجع كود 1.10.9–1.10.11 كاملاً
  (EditorSheet ومواقعه، تعديل العميل، حوارات
  decorFitsSystemWindows، قائمة أدوات المنتجات، وExportChoice)
  مقابل Kotlin 1.9.24 وCompose compiler 1.5.14 وMaterial3 من
  BOM 2024.06.00: لا أخطاء ترجمة أخرى ظاهرة.

## 1.10.13 — أنيميشن اللوجو عند الفتح

- شاشة بداية بهوية التطبيق (`ui/screens/SplashScreen.kt`): اللوجو
  الرسمي كما أرسله المالك تماماً (دون أي إعادة تصميم) يدخل بحركة
  نابضة (scale + fade) فوق تدرّج أسود/أزرق داكن، مع توهّج سماوي
  خلفه ولمعة تعبر اللوحة مرة واحدة، وحروف CASHIER تظهر بالتتابع،
  وشعار «إدارة محلك باحتراف» وخط تقدّم رفيع بألوان الهوية.
- المدة نحو 1.5 ثانية، والضغط في أي مكان يتخطاها. المحتوى الحقيقي
  (الدخول/الرئيسية) يُبنى تحتها أثناء العرض فلا تؤخّر التحميل
  الفعلي؛ وإن طال حلّ حالة الحساب تبقى حتى يجهز، ثم تتلاشى.
- تعمل في الوضعين الفاتح والداكن (خلفية سوداء كاللوجو، وأيقونات
  شريط النظام فاتحة أثناءها ثم تعود لإعداد الثيم)، وخلفية نافذة
  سوداء في الثيم حتى لا يومض الأبيض قبل أول إطار. إن كان مقياس
  أنيميشن النظام متوقفاً (تقليل الحركة) تظهر العناصر فوراً وتغادر
  بسرعة. لا تبعيات جديدة — Compose Animation فقط.

## 1.10.15 — إصلاحات تدقيق + حاسبة + نوع النشاط (الجزء A)

- **خصم الكود (promo)**: أُزيل التقريب المزدوج (+5000 قبل HALF_UP) من
  `SaleCalculator.promoDiscount`، وأصبح الـViewModel يستخدم نفس الدالة
  بدل حسابه الخاص. اختبار وحدة: 10% من 150 = 15 بالضبط.
- **عرض الخصم في الفاتورة**: سطر الخصم اليدوي يعرض الآن
  `discountMinor - promoDiscountMinor` (بحد أدنى صفر) في النص والبطاقة
  وPDF والطابعة الحرارية، فلا يظهر خصم الكود مرتين.
- **تقسيم رد المرتجع**: عند الرد خصماً من الدين، يُحسب الدين الحالي
  الفعلي للعميل داخل معاملة قاعدة البيانات؛ جزء الدين لا يتجاوزه
  والباقي يُرد نقداً (سطرا مرتجع عند التقسيم، مجموعهما = الإجمالي،
  دون تغيير في قاعدة البيانات). شاشة المرتجع تعرض المبلغ التناسبي
  (بعد الخصم والكود) كما سيُسجَّل تماماً.
- **النسخة الاحتياطية ذرّية**: `backupData()` يقرأ كل الجداول داخل
  معاملة واحدة، فلا لقطة ممزقة أثناء بيع متزامن.
- **أسماء مستخدمين فريدة**: يُمنع تكرار الاسم (بعد قصّ المسافات وتجاهل
  حالة الأحرف) عند إنشاء موظف وعند إعداد المدير، في الواجهة وفي
  المستودع معاً.
- **لوحة المفاتيح في الحوارات**: `decorFitsSystemWindows = false`
  مع `imePadding`/تمرير في منتقي العميل ومحرر الإضافة، وسطر الخصائص
  في حوارات الباركود اليدوي وتعليق الفاتورة والوزن ومحرر المتغير.
- **رسالة عدم الاتصال بالمزامنة** أصبحت getter تُترجم لحظة العرض،
  فتتبع تبديل اللغة فوراً.
- **حماية من نفاد الذاكرة**: طباعة حرارية تلتقط `Throwable` برسالة
  عربية واضحة، وارتفاع PDF يُحدّ بـ50 صفحة قبل القياس والتخطيط.
- **حدود الاستيراد**: عمود XLSX يُحدّ بـ16383 (XFD)، وتُرفض الأرقام
  الطويلة جداً أو ذات الأسّ الضخم قبل أي `BigDecimal`.
- **الاستعادة**: تحليل النسخة على `Dispatchers.IO` مع التقاط
  `Throwable` (StackOverflow/OOM) برسالة واضحة، وفشل استعادة الشعار
  يُبلَّغ منفصلاً عن نجاح استعادة البيانات.
- **Firebase**: حساب محذوف/معطّل خادمياً (`FirebaseAuthInvalidUserException`)
  عند إعادة التحميل يُسجّل الخروج ويعيد حلّ البوابة؛ باقي الأخطاء
  (دون إنترنت) تبقي الدخول دون اتصال كما هو.
- **حرّاس ذرّية**: تسجيل دفعة الدين يعيد فحص سقف الدين داخل المعاملة؛
  إلغاء فاتورة ائتمانية مرفوض إن وُجدت دفعات لاحقة؛ فتح الوردية
  فحص+إدراج في معاملة واحدة؛ إغلاق الوردية يعيد قراءتها ويرفض
  إغلاق المغلقة.
- **ترجمة التنبيهات والأخطاء**: تحذيرات الاستيراد وأخطاء المستودع
  ذات القيم (باركود مكرر، مخزون غير كافٍ…) أصبحت مفاتيح عربية
  بصيغة `%s` تُترجم عند العرض عبر `trRepo`.
- **الحاسبة**: حوار حاسبة من رأس نقطة البيع ومن إجراءات لوحة التحكم
  السريعة؛ جمع/طرح/ضرب/قسمة، نسبة مئوية بعرف المحلات
  (200 + 10% = 220)، مسح، حذف آخر رقم، نسخ النتيجة، وزر
  «استخدام في المبلغ المدفوع» عند فتحها من حقل المستلم في الدفع.
- **نوع النشاط**: اختيار صيدلية/بقالة/كافيه/ملابس/محل عام عند إعداد
  المدير وقابل للتغيير من الإعدادات؛ يزرع تصنيفات مقترحة (شرائح في
  محرر المنتج) وخيارات افتراضية (صلاحية للصيدلية/البقالة، متغيرات
  للملابس، بيع بالوزن افتراضياً للبقالة) في الإعدادات فقط، دون حذف
  أي بيانات موجودة. ملاحظة: لا يوجد عمود تاريخ صلاحية لكل منتج بعد؛
  خيار الصلاحية علم إعداد وتنبيه في محرر المنتج.
- **شاشة البداية**: حروف CASHIER البيضاء كانت تظهر REIHSAC في
  الواجهة العربية لأن صف الحروف يُرتَّب يميناً-يساراً؛ فُرض اتجاه
  LTR حول صف الحروف. باقي نصوص CASHIER نص واحد لا يتأثر.
- ترجمات إنجليزية لكل النصوص الجديدة؛ فحص مفاتيح الترجمة: لا نقص.

## 1.10.15 — عضوية الموظفين + الجرد والصلاحية + نقاط الولاء (الجزء B)

### عضوية المحل عبر Firestore (الموظف يدخل من أي هاتف)

- التخطيط السحابي: `memberships/{uid}` =
  `{ownerUid, role, name, email, active}` و`invites/{الإيميل}` =
  `{ownerUid, role, name, email, active}` (الإيميل مُطبَّع: قصّ
  وخفض أحرف). للمدير نفسه صف عضوية بـ`ownerUid` = معرّفه.
- **إنشاء موظف** من الإعدادات يكتب عضويته فوراً (المعرّف معروف من
  تطبيق Firebase الثانوي). **ربط حساب موجود** (الإعدادات ←
  الموظفون ← «ربط حساب موجود بالإيميل») يكتب دعوة؛ عند دخول
  الموظف بحسابه المؤكد من أي هاتف يطالب بالدعوة (تُكتب عضويته
  وتُحذف الدعوة في عملية ذرّية واحدة) ويدخل بصلاحية موظف.
  الدعوات المعلّقة تظهر للمدير مع زر إلغاء، وزر «تحديث قائمة
  الموظفين من السحابة» يجلب من طالبوا بدعواتهم.
- عند العثور على العضوية يُنشأ الربط المحلي بالدور و`ownerUid` =
  معرّف المدير، فتتم مزامنة الموظف تحت `shops/{uid المدير}`.
- **دون إنترنت:** الربط المحلي الموجود يعمل كما قبل تماماً. حساب
  غير مربوط محلياً يتحقق سحابياً أولاً (عضوية ثم دعوة)؛ إن تعذّر
  التحقق تظهر رسالة عربية واضحة مع «إعادة التحقق»، وإنشاء محل
  جديد عندها يتطلب اختياراً صريحاً («إنشاء محل جديد — أنا صاحب
  المحل») حتى لا يصبح موظف انقطع عنه الإنترنت مديرَ محل فارغ
  بالخطأ. إعداد المدير الأول دون تحقق سحابي مؤكد لا يحدث صامتاً.
- **الإيقاف/الإزالة** يحدّثان العضوية سحابياً (`active=false`)
  والإزالة تلغي أي دعوة معلّقة بنفس الإيميل؛ يظهر الأثر على هاتف
  الموظف عند تحققه التالي عبر الإنترنت. إعادة ربط موظف أُزيل
  بدعوة جديدة تفعّله من جديد.
- دخول المدير يكتب عضويته ويرحّل الموظفين المحليين القدامى إلى
  عضويات سحابية تلقائياً. **شرط أساسي:** نشر قواعد Firestore
  الجديدة أعلاه مرة واحدة من Firebase Console.

### الجرد وتواريخ الصلاحية

- **تاريخ الصلاحية** لكل منتج (اختياري، إدخال `yyyy-MM-dd`
  مُتحقق منه مع قبول الأرقام العربية؛ يوم الانتهاء نفسه قابل
  للبيع والمنتهي بعده). تنبيهات: بطاقة في لوحة التحكم (منتهية أو
  تنتهي خلال 30 يوماً، نقرها يفتح فلتر المنتجات)، فلترا «قرب
  الانتهاء» و«منتهية الصلاحية» في المنتجات، وشارة على بطاقة
  المنتج. يدخل التاريخ في النسخة الاحتياطية والمزامنة.
- **الجرد** (من المنتجات أو إجراءات لوحة التحكم): عدّ الكمية
  الفعلية لكل منتج مع بحث، تقرير فروقات (عجز/زيادة/صافي، وقيمة
  الفرق بسعر التكلفة للمدير)، حفظ كمسودة (الموظف يقدر يعدّ
  ويحفظ)، واعتماد للمدير فقط يضيف فرق كل منتج إلى مخزونه
  **الحالي** (لا يستبدله) فلا تضيع مبيعات سُجلت بعد العدّ، مع
  سجل تدقيق ومزامنة. الجلسات السابقة (مسودة/معتمدة) تُفتح من
  نفس الشاشة. ترحيل قاعدة البيانات 5←6 إضافي بالكامل
  (`ALTER TABLE` + جدولا جرد) دون مساس بالبيانات.

### نقاط الولاء

- الإعدادات ← نقاط الولاء: تفعيل، مبلغ كسب، نقاط مقابل المبلغ،
  وقيمة النقطة عند الاستبدال (بالعملة الأساسية). مثال: 100/1/1
  = نقطة لكل 100 من إجمالي الفاتورة النهائي، وكل نقطة بخصم 1.
- **الكسب** تناسبي مع التقريب لأسفل على الإجمالي النهائي بعد كل
  الخصومات، للفواتير المرتبطة بعميل فقط. اختيار العميل ظاهر في
  الدفع عند تفعيل النقاط لأي طريقة دفع.
- **الاستبدال** عند الدفع خصمٌ لا يتجاوز رصيد العميل ولا المبلغ
  المستحق بعد الخصم اليدوي وكود الخصم، مع زر «الأقصى» ومعاينة
  النقاط المكتسبة. **المرتجعات** تخصم النقاط المكتسبة وتعيد
  المستبدلة تناسبياً (المرتجع الكامل يسوّي الأصل بالضبط)،
  وإلغاء الفاتورة يعكس الحركتين. الرصيد لا ينزل تحت صفر، وحذف
  عميل لديه نقاط مرفوض.
- الرصيد ظاهر على بطاقة العميل وفي الفاتورة (بطاقة التطبيق،
  النص، A4/PDF، والحرارية) مع سطرا الخصم والنقاط المكتسبة.
  إدخال في سجل التدقيق لكل كسب/استبدال/تسوية/تغيير إعدادات.
  حقول النقاط في النسخة الاحتياطية (صيغة v3، والنسخ v1/v2
  القديمة تُستعاد) والمزامنة.

### شاشة كاملة دون شريط رمادي + شرائط الفاتورة

- **Edge-to-edge:** شريطا الحالة والتنقل شفافان ويغطي خلفية
  التطبيق/الشريط العلوي تحتهما في كل الشاشات (لا شريط رمادي)،
  مع تباين أيقونات صحيح للفاتح/الداكن وشاشة البداية السوداء،
  وحشوات insets في الشريط العلوي وشريط التنقل وشاشات الحساب
  والحوارات ومحرر الأوراق (لوحة المفاتيح تعمل كما قبل).
- **الفاتورة:** «القواعد والتعليمات» انتقلت لأسفل الفاتورة بخط
  صغير فوق شريط التذييل مباشرة (A4/PDF وبطاقة التطبيق
  والحرارية)، وشريطا الرأس والتذييل يغطيان عرض الفاتورة كاملاً
  من الحافة للحافة دون هوامش بيضاء، وكتلة الإجماليات بعرض
  الجدول كاملاً فشريط «المجموع» وخطوط الصفوف تحته (المدفوع/
  الباقي/الدين) متحاذية مع عرض الجدول (`@page margin: 0` وهوامش
  طباعة صفرية؛ المحتوى يحتفظ بحشوته الداخلية). ملاحظة: بعض
  الطابعات الفيزيائية تفرض هامشاً أبيض صغيراً من عندها لا يمكن
  تجاوزه برمجياً.

### حدود صريحة

- دون نشر قواعد Firestore الجديدة: لا عضوية سحابية ولا مزامنة
  موظفين (رسالة رفض وصول واضحة) والعمل المحلي يستمر.
- إيقاف موظف من هاتف المدير يصل هاتف الموظف عند تحققه التالي
  عبر الإنترنت؛ دون إنترنت يستمر الربط المحلي القديم.
- معرفات الصفوف محلية متسلسلة: مزامنة أجهزة متعددة بنفس
  المعرفات قد تتصادم (آخر كاتب يفوز) وحذف جهاز آخر لا ينتشر
  عند التنزيل — كما كان موثقاً.
- رصيد النقاط حقل في صف العميل: بيعان متزامنان دون إنترنت على
  جهازين لنفس العميل قد يتعارضان عند المزامنة.
- الفاتورة المعلّقة لا تحفظ نقاط الاستبدال؛ تُدخل من جديد بعد
  استرجاعها. تاريخ الصلاحية للمنتج كله لا لكل دفعة/متغير.
- رصيد النقاط في فاتورة قديمة معاد طباعتها هو رصيد العميل
  الحالي، لا رصيده لحظة تلك الفاتورة.

## 1.10.16 — اسم ملف الفاتورة + إصلاح PDF الفارغ

- حفظ/مشاركة الفاتورة PDF باسم صاحبها:
  `فاتورة-<اسم العميل>-<رقم>.pdf` (البيع دون عميل:
  `فاتورة-زبون-<رقم>.pdf`)، وإيصال المرتجع
  `مرتجع-<اسم العميل>-<رقم>.pdf`، مع تنظيف الرموز الممنوعة
  في أسماء الملفات.
- إصلاح ملفات PDF بحجم 0 بايت: كان منتقي الحفظ (SAF) ينشئ
  الملف فارغاً مقدماً، وأي فشل أثناء الرسم/الكتابة المباشرة
  فيه يتركه فارغاً. الآن يُرسم PDF كاملاً في الذاكرة أولاً
  ويُتحقق أن بايتاته PDF حقيقية، ثم تُكتب دفعة واحدة مع
  flush، ويُتحقق من حجم الملف الوجهة قبل رسالة النجاح؛
  الفشل يظهر رسالة عربية بدل نجاح وهمي. كثافة رسم WebView
  محددة بـ 2x كحد أقصى ومهلة الأمان 30 ثانية.

## 1.10.17 — إصلاح فشل البناء + تخفيف زحمة الكاشير + إضافات

- **سبب فشل بناء 1.10.15/1.10.16:** وسيط مسمّى مكرر `onOpenCalculator`
  في استدعاء `ProductsPane` (وضع الشاشة الواسعة) — خطأ ترجمة واحد.
  أُزيل التكرار، وأُضيفت الحاسبة أيضاً لاستدعاء الوضع المضغوط
  (كانت زراً بلا وظيفة هناك). مرجع اللوجو
  `file_000000007d488211985af202f3499654` موجود في المستودع
  (رفعه المالك) فبقي كما هو.
- **تخفيف زحمة نقطة البيع:** «الفواتير والمرتجعات» و«الوردية»
  شريحتان صغيرتان بدل زرين كبيرين، إدخال الباركود اليدوي رابط
  صغير، مسافات شرائح الفئات والشبكة أهدأ، بطاقة المنتج أطول
  (172dp) فلا يُقص الاسم/السعر/المخزون، وشريط السلة أضغط.
  كل الوظائف كما هي.
- **محاذاة تلقائية:** تدقيق القوائم — مفاتيح ثابتة لكل العناصر،
  مسافات موحدة، أزرار لا تتداخل؛ الحاسبة تعمل في كل الأوضاع.
- **إضافات جديدة:** «تراجع عن هذا البيع» من حوار نجاح البيع
  (بتأكيد، للمدير فقط عبر إلغاء الفاتورة القائم)، و«قائمة إعادة
  الطلب» من أدوات المنتجات (مشاركة المنتجات عند حد التنبيه أو
  أقل كنص). مؤجلة بصراحة: صورة منتج، سعر جملة/تجزئة، ملصقات
  باركود، إشعار إغلاق يومي — تحتاج ترحيل قاعدة/اختبار جهاز.

## 1.10.18 — إصلاح خطأ بناء 1.10.17

- خطأ السجل الوحيد: `AuthScreens.kt:883` مرجع غير محلول
  `readableSemanticColor` — كان مستدعى كدالة امتداد على اللون
  (`color.readableSemanticColor()`) بينما تعريفه في `Common.kt`
  دالة عادية `readableSemanticColor(color)`. صُحّح الاستدعاء
  إلى الصيغة العادية (الاستيراد كان موجوداً أصلاً). تدقيق
  آلي لبقية الملفات (وسائط مكررة، استدعاءات المنشئات،
  المعرفات) لم يجد خطأ ترجمة آخر مرجحاً.
- تنظيفات إضافية من التدقيق: حذف استيراد غير مستخدم، وحماية طباعة USB على أندرويد 7 (API 24-25) من دالة تحتاج API 26.

## 1.10.19 — ملاحظات المالك (بالترتيب) + مراجعة الواجهات

- مثال اسم المنتج حسب نوع النشاط (ملابس: «قميص رجالي»،
  صيدلية/بقالة/كافيه/عام لكلٍّ مثاله).
- المزامنة: التمييز بين قواعد Firestore غير المنشورة
  (permission-denied) وانقطاع الإنترنت الحقيقي والمهلة؛
  المدير المسجل محلياً يدخل دائماً والمزامنة معلّقة بسببها
  المعلن. القواعد الدقيقة وخطوات النشر في `FIRESTORE-RULES.md`.
- تاريخ الصلاحية بصيغة يوم-شهر-سنة (31-12-2026) في المثال
  والتلميح والإدخال والعرض، مع منتقي تاريخ؛ التخزين كما هو
  ويُقبل ISO القديم. كود العرض بنفس الصيغة.
- الجرد: تقرير الفروقات يلتف ولا تُقص الأرقام الضخمة.
- الحاسبة: تصميم داكن فاخر، لوحة LTR صحيحة، «مسح» أفقياً.
- مراجعة الواجهات واجهة واجهة: زحمة/قص/محاذاة/ملء شاشة/
  خط كبير/داكن وفاتح — إصلاحات في كل الشاشات والحوارات.


## 1.10.20 — حماية أقسام الموردين والمشتريات من القفل

- تدفقات الموردين والمشتريات في شاشة العمليات أصبحت محمية بـ catch: أي خطأ قراءة يعرض رسالة عربية بدل قفل التطبيق (كانت التدفقات المباشرة من المستودع بلا حماية، بخلاف تدفقات ViewModel).
- حساب أرصدة الموردين داخل LaunchedEffect محمي بـ try/catch.
- حدود آمنة: كمية الاستلام حتى مليون، منع تجاوز مخزون Int، وحساب إجمالي المشتريات بـ multiplyExact/addExact مع رسالة عربية عند القيم الضخمة.

## 1.10.21 — تدقيق أمني وإصلاحات (versionCode 35)

- **قواعد Firestore بأقل صلاحية:** الموظف المفعّل (بإيميل مؤكد فقط)
  يقرأ ما يحتاجه البيع ويكتب المبيعات/العملاء/المخزون، ولا يحذف
  شيئاً أبداً، ولا يكتب الإعدادات/العملات/الموردين/المشتريات/
  المصروفات؛ أكواد الخصم: زيادة عدّاد الاستخدام بواحد فقط.
  الدعوات لا ينشئها إلا مدير حقيقي بإيميل مؤكد، والمطالبة بالدعوة
  صالحة فقط مع حذفها في نفس العملية (لا إعادة مطالبة بعد الإيقاف).
  **يجب إعادة نشر القواعد من FIRESTORE-RULES.md لتفعيل هذا.**
- **إيقاف الموظف لا يُلغى بالخطأ:** مزامنة عضويات المدير تنشئ
  المفقود فقط ولا تستبدل حالة `active` السحابية من نسخة محلية قديمة،
  ولا تعيد تعيين موظفي محل آخر على جهاز مشترك.
- **النسخة الاحتياطية:** الاستعادة تقبل مفاتيح إعدادات المحل
  المشتركة فقط (لا طابعة/شعار/لغة/مزامنة من ملف)، وسجل التدقيق
  المحلي لا يُستبدل من ملف أبداً، وحدود لعدد الصفوف والقيم والباركود
  المكرر وأكواد الخصم.
- **الجهاز:** `allowBackup=false` — قاعدة المحل وجلسة Firebase لا
  تُنسخ بنسخ أندرويد الاحتياطي أو نقل الجهاز.
- **ملفات:** أسماء فريدة لكل مشاركة مع حذف الصادرات القديمة،
  حماية CSV من حقن الصيغ بصورة أوسع، حدود استيراد XLSX لكل
  المدخلات (بما فيها المتخطاة) ورفض DOCTYPE، تقوية WebView
  الفاتورة (لا ملفات/شبكة)، تنقيح سجل الأعطال من الإيميلات
  والمسارات، وحارس مسار شعار المحل.
- **بيع:** التحقق من رقم تحقق باركود الميزان EAN-13 وتسجيل سطر
  السعر المضمّن في سجل التدقيق؛ نقاط الولاء للعميل الجديد صفر
  دائماً؛ رسالة دخول موحدة لا تكشف وجود الحساب؛ مزامنة ترفض
  مستنداً لا يطابق معرّفه محتواه.
- حدود متبقية موثقة: قاعدة محلية واحدة لكل المحلات على الجهاز
  (تبديل المحل على نفس الهاتف يحتاج مسحاً صريحاً قبل المزامنة)،
  الدعوة تُطالب تلقائياً عند الدخول (يُنصح بفحص اسم المحل)،
  الموظف يثق به في الائتمان/المرتجعات ضمن حدود التطبيق، النسخة
  الاحتياطية نصية غير مشفرة (احفظها في مكان آمن)، والتوقيع
  المؤقت حتى ربط مفتاح التوقيع الثابت أخيراً كما طلب المالك.

## 1.10.22 — إصلاح فشل بناء 1.10.21 (versionCode 36)

- سبب الفشل: أخطاء صياغة سلاسل نصية في ملفات الأمان/الاستيراد:
  هروب `\p` غير القانوني في Kotlin داخل Regex تنقيح اسم ملف
  الفاتورة (`InvoicePrinter.kt`) صُحّح إلى `\\p`، وثلاث سلاسل
  خام في `ProductImporter.kt` كانت تنتهي بعلامة اقتباس حرفية
  قبل إغلاقها (`""""`) فاستُبدلت بسلاسل عادية مهربّة.
- تدقيق تجميع عميق لملفات 1.10.19–1.10.21 (مزامنة، حاسبة،
  صلاحية، جرد، موردون، أمان، موارد/مانيفست): لا وسائط مكررة،
  لا هروبات غير قانونية أخرى، الموارد والمانيفست سليمة.
