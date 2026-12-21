# HandSight — Android Mobil Uygulama

**HandSight**, tırnak fotoğraflarını cihaz içinde (**çevrimdışı / TensorFlow Lite**) analiz ederek görsel bulguları raporlayan, tıbbi tanı koymayan bilgilendirici bir Android (Kotlin) uygulamasıdır.

## Özellikler
- **Cihaz İçi Yapay Zeka (`vision/`):** `assets/nail_disease.tflite` (MobileNetV2 `float16`, 4.64 MB, 13 sınıf) ile internetsiz anlık analiz.
- **Yapılandırılabilir Bulgu Kuralları:** Tüm sınıf açıklamaları, önem seviyeleri (`DUSUK`, `ORTA`, `YUKSEK`) ve önerilen tıbbi bölümler `app/src/main/assets/findings.json` üzerinden yönetilir.
- **Canlı Kamera & Galeri:** **CameraX** (`CameraCaptureActivity`) ile kılavuz çerçeveli tırnak çekimi ve galeriden görsel seçimi.
- **Yerel Veritabanı (`data/`):** **Room** (`Table_Users`, `Table_Scans`) ile kullanıcı giriş/kayıt (`LoginActivity`, `RegisterActivity`), tarama kaydetme, geçmiş listeleme ve silme.
- **Güvenlik & Dil Kuralları:** Veriler cihazdan dışarı çıkmaz; tüm sonuç ekranlarında tanı koymama ve acil durum uyarıları bulunur.

## Teknolojiler
- **Dil & Arayüz:** Kotlin, Material 3 XML (`findViewById`)
- **Yapay Zeka:** TensorFlow Lite (`2.16.1`)
- **Kamera:** CameraX (`1.4.2`)
- **Veritabanı:** Room (`2.8.4`) + KSP (`2.3.4`) + Coroutines
