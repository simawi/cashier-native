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
    function validMembership(data, uid) {
      return data.keys().hasOnly(
          ['ownerUid', 'role', 'name', 'email', 'active'])
        && data.ownerUid is string && data.ownerUid.size() > 0
        && data.name is string && data.name.size() > 0
        && data.email is string
        && data.active is bool
        && ((data.ownerUid == uid && data.role == 'MANAGER')
          || (data.ownerUid != uid && data.role == 'EMPLOYEE'));
    }
    function validInvite(data, email) {
      return data.keys().hasOnly(
          ['ownerUid', 'role', 'name', 'email', 'active'])
        && data.ownerUid is string && data.ownerUid.size() > 0
        && data.role == 'EMPLOYEE'
        && data.name is string && data.name.size() > 0
        && data.email == email
        && data.active is bool;
    }
    // Employee claiming an invite: the membership written must match
    // the invite addressed to their verified email EXACTLY.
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
        && request.resource.data.active == invite.data.active;
    }

    // Cloud shop membership: memberships/{uid}
    match /memberships/{uid} {
      // Own row, or a row of my shop (manager).
      allow get: if signedIn()
        && (request.auth.uid == uid
          || resource.data.ownerUid == request.auth.uid);
      // Manager lists own shop members (query filters ownerUid).
      allow list: if signedIn()
        && resource.data.ownerUid == request.auth.uid;
      // Manager creates own row / an employee row for own shop;
      // or an employee claims their invite.
      allow create: if signedIn()
        && validMembership(request.resource.data, uid)
        && (request.resource.data.ownerUid == request.auth.uid
          || isInviteClaim(uid));
      // Owner updates own shop rows (owner/role never change);
      // or a deactivated employee re-claims a fresh invite.
      // An existing membership of another shop can never be
      // stolen: its ownerUid differs from the caller.
      allow update: if signedIn()
        && validMembership(request.resource.data, uid)
        && ((resource.data.ownerUid == request.auth.uid
            && request.resource.data.ownerUid
              == resource.data.ownerUid
            && request.resource.data.role == resource.data.role)
          || isInviteClaim(uid));
      // Deactivate instead of deleting.
      allow delete: if false;
    }

    // Link-existing-account invites: invites/{normalizedEmail}
    match /invites/{email} {
      allow get: if signedIn()
        && (resource.data.ownerUid == request.auth.uid
          || (emailVerified() && email == myEmail()));
      allow list: if signedIn()
        && resource.data.ownerUid == request.auth.uid;
      allow create: if signedIn()
        && validInvite(request.resource.data, email)
        && request.resource.data.ownerUid == request.auth.uid;
      allow update: if signedIn()
        && validInvite(request.resource.data, email)
        && resource.data.ownerUid == request.auth.uid
        && request.resource.data.ownerUid
          == resource.data.ownerUid;
      // Manager cancels, or the invited employee deletes it in
      // the same batch that claims it.
      allow delete: if signedIn()
        && (resource.data.ownerUid == request.auth.uid
          || (emailVerified() && email == myEmail()));
    }

    // Shop data: owner, or an ACTIVE employee member of the shop.
    match /shops/{ownerUid}/{document=**} {
      allow read, write: if signedIn()
        && (request.auth.uid == ownerUid
          || (exists(
                /databases/$(database)/documents/memberships/$(request.auth.uid))
              && get(
                /databases/$(database)/documents/memberships/$(request.auth.uid)
              ).data.ownerUid == ownerUid
              && get(
                /databases/$(database)/documents/memberships/$(request.auth.uid)
              ).data.role == 'EMPLOYEE'
              && get(
                /databases/$(database)/documents/memberships/$(request.auth.uid)
              ).data.active == true));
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
- لا توجد أي قاعدة تفتح البيانات للعامة؛ كل الوصول يتطلب تسجيل دخول.

## إن استمرت الرسالة بعد النشر

- تأكد أنك نشرت في مشروع **cashier-mz** نفسه، لا مشروع آخر.
- تأكد أنك ضغطت **Publish** فعلاً (مجرد اللصق في المحرر لا يكفي).
- انتظر دقيقة ثم اضغط **إعادة التحقق** في التطبيق.
- إن ظهرت بدلاً منها رسالة «لا يوجد اتصال بالإنترنت» فالمشكلة عندها
  شبكة فعلاً؛ وإن ظهرت «انتهت مهلة التحقق» فالشبكة بطيئة أو لا تصل
  إلى Firebase — جرّب شبكة أخرى ثم أعد التحقق.
