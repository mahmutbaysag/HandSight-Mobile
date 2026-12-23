# HandSight — Android Mobil Uygulama

**HandSight**, tırnak fotoğraflarını cihaz içinde (**çevrimdışı / TensorFlow Lite**) analiz ederek görsel bulguları raporlayan, tıbbi tanı koymayan bilgilendirici bir Android (Kotlin) uygulamasıdır.

> **Önemli Not:** Bu uygulama tıbbi tanı koymaz; yalnızca görsel benzerlik temelli bir ön tarama ve akademik çalışma prototipidir.

## Özellikler

- **Cihaz İçi Yapay Zeka (`vision/`):**
  - `assets/nail_disease.tflite` (`MobileNetV2`, `float16`, `224x224x3`, `4.64 MB`, 13 sınıf, `%84.68` TFLite test doğruluğu) ile internetsiz anlık analiz.
  - `%50` altı düşük güven koruması: `SAGLIKLI` dışındaki tahminlerde güven oranı `%50` altında kaldığında kesin bulgu göstermek yerine `BELIRSIZ` (Düşük Güven) uyarısı ve yeniden çekim önerisi verir.
  - Yapılandırılabilir bulgu kuralları: Sınıf açıklamaları, önem seviyeleri (`DUSUK`, `ORTA`, `YUKSEK`) ve önerilen tıbbi bölümler `app/src/main/assets/findings.json` üzerinden yönetilir.
- **Canlı Kamera & Galeri:**
  - **CameraX** (`CameraCaptureActivity`) ile kılavuz çerçeveli tırnak çekimi ve flaş kontrolü.
  - Galeriden görsel seçimi ve **ExifInterface** ile otomatik yönlendirme düzeltmesi.
- **Yerel Veritabanı (`data/` — Room):**
  - `Table_Users` ve `Table_Scans` tabloları (`HandSightDatabase`).
  - Kayıt (`RegisterActivity`), Giriş (`LoginActivity`), **Profil Bilgileri Güncelleme** (`ProfileActivity`, `@Update`) ve geçmiş taramaları listeleme/silme (`MainActivity`).
- **Görünüm ve Tema Sistemi:**
  - **Okyanus Mavisi (`Ocean Ice` — Açık)** ve **İndigo (`Charcoal Indigo` — Koyu)** temaları.
  - Ayarlar sekmesinde **3 seçenekli tema seçici (`Sistem` | `Açık` | `Koyu`)** (`ThemeHelper`, `SessionManager`).

## Proje Yapısı

```text
HandSightApp/
├── app/src/main/
│   ├── assets/
│   │   ├── nail_disease.tflite          # 224x224 MobileNetV2 float16 model (4.64 MB)
│   │   ├── nail_disease_labels.txt      # 13 sınıf etiket listesi
│   │   └── findings.json                # Bulgu açıklamaları ve önerilen bölümler
│   ├── java/com/mahmutbaysag/handsightapp/
│   │   ├── LoginActivity.kt             # Kullanıcı girişi
│   │   ├── RegisterActivity.kt          # Yeni hesap oluşturma
│   │   ├── MainActivity.kt              # Ana ekran, geçmiş taramalar ve ayarlar
│   │   ├── ProfileActivity.kt           # Profil bilgilerini güncelleme ekranı
│   │   ├── CameraCaptureActivity.kt     # CameraX canlı çekim ekranı
│   │   ├── ScanResultActivity.kt        # TFLite analiz sonucu ve geçmişe kaydetme
│   │   ├── data/
│   │   │   ├── HandSightDatabase.kt     # Room veritabanı
│   │   │   ├── User.kt / UserDao.kt     # Kullanıcı varlığı ve DAO (@Insert, @Query, @Update)
│   │   │   ├── ScanRecord.kt / ScanDao.kt
│   │   │   ├── SessionManager.kt        # Oturum ve tema tercihi yönetimi
│   │   │   └── ThemeHelper.kt           # Açık/Koyu tema uygulama yardımcısı
│   │   └── vision/
│   │       ├── NailClassifier.kt        # TFLite çıkarım sınıfı
│   │       └── FindingsRepository.kt    # findings.json okuyucu
│   └── res/
│       ├── layout/                      # Material 3 XML ekran tasarımları
│       └── values/                      # attrs.xml, colors_themes.xml, themes.xml
└── build.gradle.kts
```

## Kullanılan Teknolojiler

- **Dil & Arayüz:** Kotlin, Material 3 XML (`findViewById`, `MaterialButtonToggleGroup`)
- **Yapay Zeka:** TensorFlow Lite (`2.16.1`)
- **Kamera & Görüntü:** CameraX (`1.4.2`), ExifInterface (`1.4.0`)
- **Veritabanı:** Room (`2.8.4`) + KSP + Kotlin Coroutines

## Kurulum ve APK

- **Hazır Kurulum (Release v2.0):** [GitHub Releases (`v2.0`)](https://github.com/mahmutbaysag/HandSight-Mobile/releases/tag/v2.0) sayfasından imzalı `HandSight-v2.0-release.apk` dosyasını indirip Android cihazınıza kurabilirsiniz.
- **Kaynak Koddan Derleme:**
  ```powershell
  .\gradlew.bat assembleDebug
  ```
