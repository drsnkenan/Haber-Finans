# Haber — düşük veri tüketen Türkçe haber uygulaması (Android)

Haberleri RSS/Atom akışlarından sunucusuz çeker ve uygulama içinde **tam metin** olarak gösterir. Hiçbir zaman tarayıcıya ya da dış siteye yönlendirmez. Reklam, analitik ve takip SDK'sı yoktur.

## Özellikler

- Kategoriler (üstte kaydırılabilir sekmeler): Dünya, Türkiye, İstanbul, Siyaset, Ekonomi, Merkez Bankası Kararları, Bankacılık, Spor, Otomotiv, Teknoloji. Sıra ve görünürlük Ayarlar › Kategoriler'den değişir.
- Tam metin: önce RSS'teki `content:encoded` kullanılır; yetmezse haber sayfası bir kez indirilir, Jsoup + Readability4J ile yalnız ana metin (başlık, spot, paragraflar, ara başlıklar, alıntılar, tarih, yazar, tablolar) çıkarılır ve Room'a kaydedilir. Linkler düz metne çevrilir, sonda yalnız "Kaynak: X" yazar. Çıkarılamazsa RSS içeriği "Tam metin alınamadı" notuyla gösterilir.
- Tekilleştirme: aynı haber birden çok kaynaktan gelirse başlık benzerliğiyle (Jaccard + kapsama, eşik 0,6) birleştirilir.
- Merkez Bankası Kararları: TCMB basın duyurusu ve PPK akışları + ekonomi akışlarında "faiz kararı, PPK, TCMB, politika faizi" süzgeci. Bankacılık: ekonomi akışlarında "banka, BDDK, kredi, mevduat" süzgeci.
- Veri tasarrufu: varsayılan Metin Modu (görsel yok); görseller yalnız Wi-Fi'da ve ayar açıksa küçük boyutta (Coil, disk önbelleği). ETag / If-Modified-Since ile koşullu istek, 304'te veri inmez. gzip + brotli. Otomatik yenileme mobil veride kapalı, Wi-Fi'da 30 dk (15 dk / 1 sa / manuel). Android Veri Tasarrufu açıksa otomatik yenileme ve ön yükleme durur. Yalnız görünen kategorilerin akışları indirilir. Ayarlarda bugün / bu ay MB sayacı (OkHttp interceptor, sıkıştırılmış bayt).
- Çevrimdışı: son 500 haber tam metniyle saklanır, 3 günden eskiler silinir (yer imliler kalır).
- Okuma ekranı: yazı boyutu, satır aralığı, okuma süresi; yer imi; linksiz metin paylaşımı; yalnız yerel önbellekte arama; aşağı çekerek yenileme; sistem temasını izleyen koyu/açık tema.
- İsteğe bağlı (varsayılan kapalı) faiz kararı bildirimi: otomatik yenilemeye bağlı, ek veri harcamaz; dokununca tam metin açılır.

## Derleme

Gereken: Android Studio (Narwhal veya yenisi) ya da JDK 17 + Android SDK 36.

```bash
./gradlew :core:test            # birim testleri (RSS ayrıştırıcı, metin çıkarıcı, tekilleştirme, repository)
./gradlew :app:assembleDebug    # hata ayıklama APK'sı
./gradlew :app:assembleRelease  # küçültülmüş (R8 + resource shrinking) imzalı APK
```

APK: `app/build/outputs/apk/release/app-release.apk`. Android Studio'da projeyi açıp `app` yapılandırmasını çalıştırmanız da yeterli.

Kaynakların çalışıp çalışmadığını denetlemek için: `./gradlew :core:verifySources` (her akışı indirir, ilk haberin tam metnini çıkarmayı dener, `VERIFY OK/FAIL` yazar). GitHub'da `Verify news sources` iş akışı bunu haftada bir çalıştırır.

## Modüller

- `core/` — saf Kotlin: `RssParser`, `ArticleExtractor`, `Dedup`/`KeywordFilter`, `NewsRepository`, `SourcesConfig`. Android'e bağlı değildir, testleri JVM'de çalışır.
- `app/` — Android: Compose + Material 3 arayüz, Hilt, Room, Retrofit/OkHttp, WorkManager, DataStore, Coil.

## Kaynaklar: `app/src/main/assets/sources.json`

```json
{ "id": "ekonomi", "name": "Ekonomi",
  "sources": [ { "name": "AA", "url": "https://www.aa.com.tr/tr/rss/default?cat=ekonomi" } ] }
```

Alanlar: `sources` (ad + URL, `enabled: false` ile kapalı, `note`), `filterFrom` (anahtar kelimeyle süzülecek diğer kategoriler), `keywords`, `excludeKeywords`, `alertKeywords` (bildirim). Kullanıcı Ayarlar › Kaynaklar'dan kaynak ekleyip çıkarabilir; değişiklikler cihazda ayrı dosyada tutulur, "Sıfırla" varsayılana döner. Ekrandaki durum (Çalışıyor / ÇALIŞMIYOR) her yenilemede güncellenir.

## CI

`.github/workflows/android.yml`: birim testleri, release APK, emülatörde (API 26/34/36) açılış + gezinme duman testi, ardından GitHub Release'e `HaberFinans-2.0.N.apk`.

İmza anahtarı (`app/release.keystore`) kişisel kullanım için depodadır; güncellemelerin üstüne kurulabilmesi için sabittir.
