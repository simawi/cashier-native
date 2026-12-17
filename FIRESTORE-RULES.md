# قواعد مزامنة Firestore — CASHIER by MZ

> إذا ظهرت في التطبيق رسالة **«قواعد المزامنة غير منشورة»** فهذا يعني أن
> الإنترنت يعمل، لكن قواعد الأمان في Firestore لم تُنشر بعد (أو نُشرت
> قواعد قديمة). التطبيق يستمر في العمل محلياً بالكامل، والمزامنة فقط
> تبقى معلّقة حتى تنشر القواعد بالخطوات التالية. لا تحتاج إلى حذف
> التطبيق أو مسح بياناته، ولا إلى إنشاء حساب جديد.

## خطوات النشر (مرة واحدة، من صاحب المشروع)

1. افتح [Firebase Console](https://console.firebase.google.com) وسجّل
   الدخول بحساب Google صاحب المشروع.
2. اختر مشروع **cashier-mz**.
3. من القائمة الجانبية: **Build ← Firestore Database**.
   - إن لم تكن قاعدة البيانات منشأة بعد: اضغط **Create database**،
     اختر **Start in production mode**، اختر أقرب موقع (Location)،
     ثم **Enable**.
4. افتح تبويب **Rules** في أعلى صفحة Firestore Database.
5. امسح كل النص الموجود في محرر القواعد.
6. انسخ القواعد التالية **كاملة كما هي** والصقها في المحرر.
7. اضغط **Publish** وانتظر رسالة تأكيد النشر.
8. ارجع إلى التطبيق واضغط **إعادة التحقق** (أو من الإعدادات: تحديث
   قائمة الموظفين / «مزامنة الآن»). سجّل دخول المدير مرة واحدة على
   الأقل حتى تُكتب عضويته السحابية وعضويات الموظفين تلقائياً.

## القواعد (انسخها بالضبط)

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
        && ((request.resource.data.ownerUid == request.auth.uid
            && uid == request.auth.uid)
          || (hasManagerMembership()
            && request.resource.data.ownerUid == request.auth.uid
            && uid != request.auth.uid)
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
    // - Accounting documents inside settings
    //   (accounting_manual_journal / accounting_modules_v1,
    //   incl. zakat) are manager-only: an employee can neither
    //   read nor write them, even though other shop-wide
    //   settings stay readable for selling.
    match /shops/{ownerUid}/{collection}/{docId} {
      allow read: if isManagerOf(ownerUid)
        || (isActiveEmployee(ownerUid)
          && collection in [
            'settings', 'currencies', 'products',
            'product_variants', 'product_addons', 'customers',
            'promo_codes', 'sales', 'sale_items', 'payments',
            'sale_returns', 'sale_return_items',
            'stocktakes', 'stocktake_items'
          ]
          && !(collection == 'settings' && docId in [
            'accounting_manual_journal',
            'accounting_modules_v1'
          ]));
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

## ماذا تعني هذه القواعد؟

- بيانات كل محل (`shops/{uid المدير}`) يقرأها ويكتبها المدير صاحبها
  أو موظف **مفعّل** مرتبط بنفس المحل فقط.
- عضويات المحل (`memberships/{uid}`) ودعوات الربط
  (`invites/{الإيميل}`) لا يكتبها إلا مدير المحل، والموظف لا يقدر
  إلا أن يطالب بدعوة موجهة لإيميله المؤكد كما كتبها المدير بالضبط
  (نفس المحل والدور والاسم)، فتُكتب عضويته وتُحذف الدعوة في عملية
  واحدة.
- عضوية محل آخر لا يمكن سرقتها أو تحويلها، والإيقاف يكون بتعطيل
  العضوية (`active=false`) لا حذفها.
- وثيقتا المحاسبة داخل `settings`
  (`accounting_manual_journal` و`accounting_modules_v1`، وتشملان
  القيود اليدوية والوحدات والزكاة) للمدير فقط: الموظف لا يقرأهما
  ولا يكتبهما، بينما تبقى بقية إعدادات المحل العامة قابلة لقراءته
  لاحتياج البيع. **يجب نشر هذه القواعد المحدّثة** حتى يسري هذا
  الحجب؛ قبل نشرها يستطيع حساب موظف مفعّل قراءة وثيقتي المحاسبة
  عبر Firestore مباشرة (التطبيق نفسه لا يطلبها ولا يعرضها للموظف)،
  ومزامنة المحاسبة بين أجهزة المدير تعمل حتى قبل النشر لأن المدير
  له كامل الصلاحية على محله.
- لا توجد أي قاعدة تفتح البيانات للعامة؛ كل الوصول يتطلب تسجيل دخول.

## إن استمرت الرسالة بعد النشر

- تأكد أنك نشرت في مشروع **cashier-mz** نفسه، لا مشروع آخر.
- تأكد أنك ضغطت **Publish** فعلاً (مجرد اللصق في المحرر لا يكفي).
- انتظر دقيقة ثم اضغط **إعادة التحقق** في التطبيق.
- إن ظهرت بدلاً منها رسالة «لا يوجد اتصال بالإنترنت» فالمشكلة عندها
  شبكة فعلاً؛ وإن ظهرت «انتهت مهلة التحقق» فالشبكة بطيئة أو لا تصل
  إلى Firebase — جرّب شبكة أخرى ثم أعد التحقق.
