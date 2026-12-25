# HandSight — Android Mobil Uygulama

**HandSight**, tırnak fotoğraflarını cihaz içinde (**çevrimdışı / TensorFlow Lite**) analiz ederek görsel bulguları raporlayan, tıbbi tanı koymayan bilgilendirici bir Android (Kotlin) uygulamasıdır.

> **Önemli Not:** Bu uygulama tıbbi tanı koymaz; yalnızca görsel benzerlik temelli bir ön tarama ve akademik çalışma prototipidir.

## Özellikler

- **Cihaz İçi Yapay Zeka (`vision/`):**
  - `assets/nail_disease.tflite` (`MobileNetV2`, `float16`, `224x224x3`, `4.64 MB`, 13 sınıf, `%84.68` TFLite test doğruluğu) ile internetsiz anlık analiz.
  - `%50` altı düşük güven koruması: `SAGLIKLI` dışındaki tahminlerde güven oranı `%50` altında kaldığında kesin bulgu göstermek yerine `BELIRSIZ` (Düşük Güven) uyarısı ve yeniden çekim önerisi verir.
  - Yapılandırılabilir bulgu kuralları ve detay rehberi: Açıklamalar, önem seviyeleri (`DUSUK`, `ORTA`, `YUKSEK`), önerilen bölümler, belirti görünümü, olası nedenler, doktora başvuru notları ve arama anahtar kelimeleri `app/src/main/assets/findings.json` üzerinden yönetilir.
- **Canlı Kamera & Galeri (`CameraCaptureActivity`):**
  - **CameraX** ile kılavuz çerçeveli tırnak çekimi, flaş kontrolü ve durum göstergesi.
  - `ImageAnalysis` ile gerçek zamanlı **ışık** (`Düşük / Uygun / Fazla`) ve **netlik** (`Bulanık / Orta / İyi`) ölçümü.
  - Dokunarak odaklama (tap-to-focus animasyonlu halka), parmakla yakınlaştırma (pinch-to-zoom), **deklanşörü sağa/sola kaydırarak tek elle zoom** ve **kılavuz çerçevesine (`guideFrame`) göre otomatik kırpma**.
  - Galeriden görsel seçimi ve **ExifInterface** ile otomatik yönlendirme düzeltmesi.
- **4 Sekmeli Fragment Yapısı:**
  - **Ana Sayfa (`HomeFragment`):** Yeni tarama kartı (kamera/galeri) ve son 3 tarama.
  - **Geçmiş (`HistoryFragment`):** Toplam/bulgu özeti, metin arama, önem filtresi (`Tümü / Bulgu Yok / Düşük / Orta / Yüksek`), tekil ve toplu silme, 2 kaydı yan yana karşılaştırma (`ScanCompareActivity`).
  - **Rehber (`GuideFragment` & `FindingDetailActivity`):** 12 tırnak bulgusunun önem sırasına göre listesi, Türkçe karakter duyarsız anahtar kelime/detay araması, önem filtresi ve kapsamlı detay ekranı.
  - **Ayarlar (`SettingsFragment`):** **Sistem | Açık (`Ocean Ice`) | Koyu (`Charcoal Indigo`)** tema seçici, profil düzenleme, gizlilik/veri güvenliği bilgisi, hakkında diyaloğu, tüm taramaları silme, çıkış yapma ve hesabı kalıcı silme.
- **Yerel Veritabanı ve Güvenlik (`data/` — Room):**
  - `Table_Users` ve `Table_Scans` tabloları (`HandSightDatabase`, sürüm `2` + `MIGRATION_1_2` ile kayıtlı İlk 3 Tahmin ve tarama notu desteği).
  - Tuzlanmış **PBKDF2-HMAC-SHA256** (`65536` iterasyon) parola özetleme (`PasswordHelper`), eski düz metin kayıtlar için girişte otomatik geçiş ve kayıt/şifre değişikliklerinde **çift şifre onayı + mevcut şifre doğrulaması**.
  - İnternet izni kullanılmaz; otomatik bulut yedeklemesi kapalıdır (`android:allowBackup="false"`).

## Proje Yapısı

```text
HandSightApp/
├── app/src/main/
│   ├── assets/
│   │   ├── nail_disease.tflite          # 224x224 MobileNetV2 float16 model (4.64 MB)
│   │   ├── nail_disease_labels.txt      # 13 sınıf etiket listesi
│   │   └── findings.json                # Bulgu detayları, anahtar kelimeler ve bölümler
│   ├── java/com/mahmutbaysag/handsightapp/
│   │   ├── LoginActivity.kt             # Kullanıcı girişi (PBKDF2 doğrulama)
│   │   ├── RegisterActivity.kt          # Yeni hesap oluşturma (çift şifre onayı)
│   │   ├── MainActivity.kt              # Üst bar, yasal uyarı ve 4 sekmeli alt menü
│   │   ├── HomeFragment.kt              # Ana ekran ve son 3 tarama
│   │   ├── HistoryFragment.kt           # Arama, filtre, özet ve karşılaştırma seçimi
│   │   ├── GuideFragment.kt             # Tırnak rehberi ve anahtar kelimeli arama
│   │   ├── SettingsFragment.kt          # Tema, gizlilik, hakkında ve hesap işlemleri
│   │   ├── ProfileActivity.kt           # Profil ve güvenli şifre güncelleme
│   │   ├── CameraCaptureActivity.kt     # CameraX canlı kalite, odak, zoom ve kırpma
│   │   ├── ScanResultActivity.kt        # TFLite analiz sonucu, not ve İlk 3 Tahmin
│   │   ├── ScanCompareActivity.kt       # İki taramayı yan yana karşılaştırma
│   │   ├── FindingDetailActivity.kt     # Bulgu detay ve klinik yönlendirme ekranı
│   │   ├── data/
│   │   │   ├── HandSightDatabase.kt     # Room veritabanı (v2, MIGRATION_1_2)
│   │   │   ├── PasswordHelper.kt        # PBKDF2-HMAC-SHA256 parola özetleme yardımcısı
│   │   │   ├── User.kt / UserDao.kt     # Kullanıcı varlığı ve DAO
│   │   │   ├── ScanRecord.kt / ScanDao.kt
│   │   │   ├── SessionManager.kt        # Oturum, onay ve tema tercihi yönetimi
│   │   │   ├── ThemeHelper.kt           # Açık/Koyu tema uygulama yardımcısı
│   │   │   └── UiExtensions.kt          # Context.mesaj yardımcısı
│   │   └── vision/
│   │       ├── NailClassifier.kt        # TFLite çıkarım sınıfı
│   │       └── FindingsRepository.kt    # findings.json okuyucu ve sıralama
│   └── res/
│       ├── drawable/                    # Yüzen kapsül arka planları ve vektör ikonlar
│       ├── layout/                      # Activity, Fragment ve kart XML tasarımları
│       ├── menu/                        # 4 öğeli alt navigasyon menüsü
│       └── values/                      # attrs.xml, colors_themes.xml, themes.xml
└── build.gradle.kts
```

## Kullanılan Teknolojiler

- **Dil & Arayüz:** Kotlin, Material 3 XML (Fragment, yüzen kapsül tasarım)
- **Yapay Zeka:** TensorFlow Lite (`2.16.1`)
- **Kamera & Görüntü:** CameraX (`1.4.2`), ExifInterface (`1.4.0`)
- **Veritabanı & Güvenlik:** Room (`2.8.4`) + KSP + Coroutines, `PBKDF2WithHmacSHA256`

## Kurulum ve APK

- **Hazır Kurulum (GitHub Releases):** [HandSight-Mobile Releases](https://github.com/mahmutbaysag/HandSight-Mobile/releases) sayfasından imzalı APK dosyasını indirip Android cihazınıza kurabilirsiniz.
- **Kaynak Koddan Derleme:**
  ```powershell
  .\gradlew.bat assembleDebug
  ```
