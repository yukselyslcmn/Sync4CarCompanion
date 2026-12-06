# 🚗 Araç Companion — Sync4 & Fiat Egea Uconnect Canlı Video ve Ekran Yansıtma

**Fiat Egea 2020 (1.4 Fire — Uconnect™ 7" HD Live)** ve **Ford Focus (SYNC 4 — 13.2" Geniş Ekran)** multimedya sistemleri için geliştirilmiş; telefondan açılan **YouTube / HTML5 videolarını ve web sayfalarını doğrudan araç ekranında (Android Auto `Surface`) canlı olarak oynatan** yardımcı uygulama, ekran yansıtma (`MediaProjection` + `PixelCopy`) motoru ve tam ekran HTML5 Web Tarayıcısı.

---

## 📸 Ekran Görüntüleri ve Çalışma Akışı

### 1. Canlı YouTube Video Oynatma (Araç Ekranı & Telefon Eşzamanlı)

| Araç Ekranında Canlı YouTube Videosu (DHU / Uconnect / SYNC 4) | Telefon Ekranında Tarayıcı & Video Sekmesi |
| :---: | :---: |
| ![Araç Ekranı Canlı YouTube Video](docs/screenshots/04_arac_ekrani_canli_youtube_video.png) | <img src="docs/screenshots/05_telefon_ekrani_canli_youtube_video.png" width="280" alt="Telefon Ekranı Canlı YouTube Video" /> |

---

### 2. Araç Ekranı (Android Auto) Adım Adım Kullanım

| 1. Uygulama Listesinde `Araç Companion` | 2. Araç Kontrol Paneli (`PaneTemplate`) | 3. Hızlı Web & Video Kısayolları (`ListTemplate`) |
| :---: | :---: | :---: |
| ![Araç Ekranı Uygulama Listesi](docs/screenshots/01_arac_ekrani_uygulama_listesi.png) | ![Araç Ekranı Kontrol Paneli](docs/screenshots/02_arac_ekrani_kontrol_paneli.png) | ![Araç Ekranı Web Kısayolları](docs/screenshots/03_arac_ekrani_web_kisayollari.png) |

---

### 3. Telefon Kontrol Paneli & Yolculuk Karartma Modu

| Modern Kokpit Kontrol Paneli (Obsidian Carbon) | Yolculuk Karartma Modu (`🌙` Uzun Yol Modu) |
| :---: | :---: |
| <img src="docs/screenshots/06_telefon_ekrani_kontrol_paneli.png" width="280" alt="Telefon Kontrol Paneli" /> | <img src="docs/screenshots/07_telefon_ekrani_yolculuk_karartma.png" width="280" alt="Yolculuk Karartma Modu" /> |

---

## ✨ Temel Özellikler

- **🎬 Araç Ekranında Canlı YouTube & HTML5 Video Oynatma (`CarSurfaceRenderer` + `CompanionVideoMirrorScreen`):**
  - Android Auto `SurfaceCallback` ve `NavigationTemplate` üzerinden araç ekranının donanım `Surface` (`SurfaceContainer`) yüzeyini doğrudan devralır (`onDestroy`'da temiz yaşam döngüsü ayrımı ile).
  - Standart `WebView.draw(Canvas)` donanım hızlandırmalı HTML5 `<video>` katmanını siyah bıraktığı için, **`PixelCopy.request(window, ...)`** kullanarak telefonun GPU kompozitör tamponundan oynayan YouTube video karelerini yakalar, tek iş parçacığı (`renderHandler`) üzerinde Android 15 / Android Auto Coolwalk yüzey geçişlerine karşı güvenli `lockCanvas(null)` tampon kilit yoluyla araç ekranına canlı çizer.
  - **Sıfır Kırpma (`fitCenter`) Tam Ekran & Dikey Uyum:** `computeSourceAndDestRects(...)` ölçekleme mantığı sayesinde telefondaki YouTube hem dikey pencerede hem de tam ekrana (`SCREEN_ORIENTATION_SENSOR_LANDSCAPE`) geçildiğinde Ford Focus SYNC 4 (16:9), Fiat Egea Uconnect 7" ve DHU (`800×480` / `1280×720`) ekranlarına kırpılmadan tam sığar.
  - Android Auto API 7+ sürümlerinde ana panel başlığındaki **`Canlı Video`** kısayolu veya video ekranı üst barındaki **`Oynat / Duraklat`**, **`Web Kısayolları`** ve **`Kontrol Paneli`** butonlarıyla doğrudan kontrol sağlar.
- **🌙 Uzun Yol & Arka Plan Oynatma (`CarPlaybackForegroundService` + Yolculuk Karartma Modu):**
  - **Arka Plan Medya Servisi & Kilit Ekranı Desteği:** `FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK` ön plan servisi, `MediaSession` entegrasyonu, `PARTIAL_WAKE_LOCK` ve `setShowWhenLocked(true)` ile telefon tuş kilidine alındığında ses ve medya oynatımının kesilmemesini sağlar.
  - **WebView Görünürlük Koruması (`Page Visibility API`):** YouTube Web'in ekran kapandığında veya arka plana alındığında videoyu otomatik duraklatmasını engelleyen görünürlük koruması enjekte edilir.
  - **Yolculuk Karartma Modu (`🌙`):** Tarayıcı üst çubuğundaki `🌙` butonuna veya Kontrol Paneli'ndeki **Uzun Yol & Arka Plan Oynatma** kartına basıldığında telefon ekran parlaklığı en düşük seviyeye (`%1`) iner ve kazara dokunmaları önleyen bir dokunma kilit katmanı devreye girer; böylece telefon pili korunurken araç ekranındaki canlı video ve ses kesintisiz devam eder. *(Not: Android donanım ekranı tamamen kilitlendiğinde GPU kompozisyonu durabileceği için uzun yolculuklarda canlı video akışını sürdürmek adına Yolculuk Karartma Modu önerilir.)*
- **🎨 Modern Kokpit Arayüzü (`Theme.kt`):**
  - **Obsidian Carbon**, **Electric Copper (`#FF6B35`)**, **Cyber Emerald (`#10D9A3`)** ve **Electric Violet (`#A78BFA`)** renk paletiyle tasarlanmış Material 3 karanlık kokpit teması ve yüksek kontrastlı koyu uçtan uca (`edge-to-edge`) sistem çubukları sunar.
- **🚘 Çoklu Araç Multimedya Profili Desteği:**
  - **Fiat Egea 2020 (1.4 Fire):** Uconnect™ 7" HD Live ekranı için optimize edilmiş `800×480 (160 DPI)` ve `1024×600 (200 DPI)` 30 FPS profilleri.
  - **Ford Focus Titanium (SYNC 4):** 13.2" geniş ekran için `1280×720 (240 DPI)` ve `1920×1080 (320 DPI)` profilleri.
- **📡 Çift Katmanlı Yakalama Mimarisi (`PixelCopy` + `MediaProjection`):**
  - **Anında Akış (İzin Beklemeden):** `Tarayıcı & Video` sekmesinde açılan YouTube veya web videosu, `PixelCopy` ile anında araç ekranına aktarılır.
  - **Tam Sistem Ekranı Yansıtma (`ScreenMirrorService`):** Android 14/15/16+ (`FOREGROUND_SERVICE_MEDIA_PROJECTION`) uyumlu ön plan servisi ile `VirtualDisplay` + `ImageReader` üzerinden yakalanan kareler `CarSurfaceRenderer.onMediaProjectionImage(image)` ile doğrudan araç yüzeyine çizilir.
- **🌐 Dahili HTML5 Web & Video Tarayıcı:**
  - YouTube, TRT tabii ve canlı yayınlar için tam ekran (`Immersive Sticky`) video oynatma, otomatik video başlatma, masaüstü/mobil kullanıcı aracısı (`User-Agent`) geçişi ve SPA geri/ileri geçmiş yönetimi.

---

## 🏗️ Mimari Yapı

```text
app/src/main/java/com/sync4/carcompanion/
├── MainActivity.kt                  # Jetpack Compose Kokpit Paneli, HTML5 WebView Tarayıcı & Yolculuk Karartma Modu
├── car/
│   ├── CompanionCarAppService.kt    # Android Auto CarAppService giriş noktası (ALLOW_ALL_HOSTS_VALIDATOR)
│   ├── CompanionCarSession.kt       # Araç oturumu yaşam döngüsü ve SurfaceCallback yönetimi
│   ├── CompanionMainScreen.kt       # Araç kontrol paneli şablonu (PaneTemplate + API 7+ Canlı Video kısayolu)
│   ├── CompanionBookmarksScreen.kt  # Hızlı web/video kısayolları (ListTemplate -> VideoMirrorScreen)
│   ├── CompanionVehicleScreen.kt    # Araç modeli seçim ekranı (Fiat Egea 2020 / Ford SYNC 4)
│   └── CompanionVideoMirrorScreen.kt# Araç ekranında tam ekran canlı video oynatma şablonu (NavigationTemplate)
├── media/
│   └── CarPlaybackForegroundService.kt # MediaSession, PARTIAL_WAKE_LOCK ve arka plan ses/oynatma servisi
├── mirror/
│   ├── CarSurfaceRenderer.kt        # PixelCopy + MediaProjection karelerini fitCenter ölçekleme ile araç Surface yüzeyine çizen motor
│   └── ScreenMirrorService.kt       # Ön plan MediaProjection + VirtualDisplay + ImageReader servisi
├── state/
│   └── CompanionStateRepository.kt  # Telefon, medya servisi ve araç ekranı arasındaki reaktif StateFlow köprüsü
└── ui/theme/
    └── Theme.kt                     # Obsidian Carbon / Electric Copper / Cyber Emerald Material 3 kokpit teması
```

---

## 📲 Telefona APK Kurulumu ve Araç Bağlantısı

1. **APK Kurulumu:**
   - Projeyi derleyerek `app/build/outputs/apk/release/app-release.apk` dosyasını telefonunuza yükleyin (WhatsApp veya dosya yöneticisi üzerinden doğrudan kurulabilir).
2. **Android Auto Geliştirici Ayarları (Bilinmeyen Kaynaklar İzni):**
   - APK Play Store dışından (sideload) yüklendiği için telefonunuzda bir defaya mahsus şu adımı uygulayın:
     1. Telefonunuzda **Ayarlar > Bağlı Cihazlar > Bağlantı Tercihleri > Android Auto** ekranını açın.
     2. En alttaki **Sürüm (Version)** satırına art arda **10 kez** dokunarak **Geliştirici Modunu** etkinleştirin.
     3. Sağ üstteki **üç nokta (⋮) > Geliştirici ayarları (Developer settings)** menüsüne girin.
     4. En aşağı inip **Bilinmeyen kaynaklar (Unknown sources)** kutucuğunu işaretleyin ve **Uygulama modu**'nu **Geliştirici (Developer)** seçin.
3. **Araçta Video Oynatma:**
   - Telefonunuzu veri aktarım (data) kablosuyla **Fiat Egea 2020 (1.4 Fire)** vites önündeki USB portuna veya kablosuz/USB ile **Ford SYNC 4** sistemine bağlayın.
   - Araç ekranındaki uygulama listesinden **`Araç Companion`** simgesine dokunun.
   - **`Web Kısayolları` > `YouTube Video Test (Big Buck Bunny)`** (veya **`YouTube Web`**) seçeneğine dokunduğunuzda video hem telefonunuzda hem de araç ekranında canlı olarak oynatılır.

---

## 🖥️ DHU (Desktop Head Unit) ile Canlı Test

Emülatör (`Pixel_8` API 35+) üzerinde **Android Auto** Geliştirici Ayarları'ndan **Start head unit server** etkinleştirildikten sonra masaüstü simülasyon penceresini başlatabilirsiniz:

```powershell
# 1. ADB port yönlendirmesini açın
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" -s emulator-5554 forward tcp:5277 tcp:5277

# 2. Ford SYNC 4 (16:9 720p) veya standart (default.ini — 800x480) DHU penceresini başlatın
& "$env:LOCALAPPDATA\Android\Sdk\extras\google\auto\desktop-head-unit.exe" -c "$env:LOCALAPPDATA\Android\Sdk\extras\google\auto\config\default_720p.ini"
```

> **İpucu:** Araç ekranında çift uygulama simgesi görmemek için cihazda/emülatörde yalnızca tek bir paket varyantı (`com.sync4.carcompanion` Release) kurulu olmalıdır; varsa `.debug` paketini kaldırın (`adb uninstall com.sync4.carcompanion.debug`).

---

## 🧪 Derleme ve Testler

Projede **89 adet** kapsamlı birim, yüzey ölçekleme (`CarSurfaceRendererTest`), arka plan medya servisi (`CarPlaybackForegroundServiceTest`), Android Auto şablon ve Compose UI testi bulunmaktadır:

```powershell
# Tüm testler + lint kontrolü (önerilen)
.\build.ps1 check

# İmzalı Release APK derleme
.\build.ps1 release

# Alternatif olarak doğrudan Gradle ile çalıştırma
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

---

## 🛠️ Teknoloji Yığını

- **Dil & UI:** Kotlin, Jetpack Compose, Material 3 (Kokpit Dark Tema)
- **Derleme & SDK:** AGP 9.x, `compileSdk 37` / `targetSdk 37`, `minSdk 29`
- **Araç Entegrasyonu:** Jetpack Car App Library (`androidx.car.app:app` & `app-projected` `1.7.0`)
- **Video, Medya & Yansıtma:** `SurfaceCallback`, `NavigationTemplate`, `PixelCopy` (GPU pencere yakalama), `MediaProjection`, `VirtualDisplay`, `ImageReader`, `MediaSession`, `FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK`
- **Test Altyapısı:** JUnit 4, Robolectric, `androidx.car.app:app-testing`, Compose UI Test
