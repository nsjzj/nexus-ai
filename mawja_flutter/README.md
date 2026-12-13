# موجة — مشغل الموسيقى

تطبيق موسيقى عربي أصلي مبني باستخدام Flutter لأجهزة Android. الواجهة RTL بالكامل وبمظهر OLED داكن.

## الميزات

- تشغيل ملفات MP3 من مساحة التطبيق مع تشغيل بالخلفية وإشعار تحكم عبر just_audio وaudio_service.
- اختيار الأغنية من منتقي الملفات، واختيار غلاف من المعرض وقصّه إلزامياً بنسبة 1:1.
- حفظ نسخة دائمة من ملف الصوت وصورة الغلاف داخل مجلد التطبيق الخاص.
- مكتبة محلية باستخدام SQLite (sqflite) وقوائم تشغيل محفوظة بين مرات التشغيل.
- قائمة «أعجبتني» ثابتة الغلاف، وقوائم مخصصة تستخدم غلاف أول أغنية فيها.
- إعادة ترتيب الأغاني بالسحب والإفلات مع حفظ الترتيب.
- Mini Player ومشغل كامل مع خلفية مستخرجة من ألوان الغلاف.
- خيارات الأغنية: الإضافة إلى قائمة، التشغيل تالياً، تعديل البيانات، الإزالة من القائمة أو الحذف من التطبيق.

## المتطلبات

- Flutter 3.50.0 أو أحدث ضمن القناة المستقرة.
- Android SDK / Android Studio لبناء نسخة محلية.

## تشغيل المشروع

~~~bash
cd mawja_flutter
flutter pub get
flutter create --no-pub --platforms=android --org com.mawja --project-name mawja .
cp platform/AndroidManifest.xml android/app/src/main/AndroidManifest.xml
flutter run
~~~

## بناء APK محلياً

~~~bash
flutter build apk --release
~~~

ملف الناتج:

build/app/outputs/flutter-apk/app-release.apk

## التحميل التلقائي من GitHub

ملف البناء موجود في .github/workflows/build_apk.yml ويعمل عند Push إلى main إذا تغيرت ملفات mawja_flutter/ أو ملف workflow، ويمكن تشغيله يدوياً من تبويب Actions.

1. افتح مستودع GitHub.
2. افتح تبويب Actions ثم Build Mawja Flutter Release APK.
3. افتح أحدث تشغيل ناجح، ثم قسم Artifacts ونزّل Mawja-Release-APK.
4. فك ضغط ZIP، ثم ثبّت app-release.apk على الهاتف.

أو افتح تبويب Releases في المستودع، ثم أحدث إصدار يبدأ اسمه بـ موجة Flutter، واضغط app-release.apk للتنزيل المباشر.

## ملاحظات التوقيع

الـ workflow يتحقق من توقيع APK. إذا لم يكن قالب Flutter قد وقّع ملف Release، يوقّعه بمفتاح CI مؤقت حتى يصبح قابلاً للتثبيت. ولضمان إمكانية تثبيت التحديثات فوق النسخ السابقة دون إزالة التطبيق، ينبغي إعداد مفتاح توقيع دائم في GitHub Actions Secrets وتوصيله بإعدادات Gradle قبل توزيع إصدارات متتابعة.

## هيكلة الكود

- lib/models/: نماذج الأغاني والقوائم.
- lib/services/: قاعدة البيانات والتخزين وخدمة الصوت.
- lib/providers/: حالة المكتبة والتشغيل.
- lib/screens/: الرئيسية والمكتبة والإضافة وقائمة التشغيل والمشغل الكامل.
- lib/widgets/: الغلاف، شريط التشغيل، صف الأغنية وقائمة الخيارات.
- platform/AndroidManifest.xml: أذونات وخدمات Android الأصلية.
