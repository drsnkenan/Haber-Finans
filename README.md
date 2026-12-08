# Haber Finans

Kişisel Android uygulaması (Expo / React Native): haber özetleri ve okuma modu, kripto ve BIST verileri, notlar ve yapılacaklar, Türk radyoları, şehir hava durumu bildirimleri, dünya dalga haritası. Çevrimdışı öncelikli ve veri tasarruflu.

## APK

`main` dalına her gönderimde GitHub Actions bir APK derler ve **Releases** altında yayınlar.
Telefonda indirip açın; ilk kurulumda "bilinmeyen uygulamaları yükle" iznini verin. Sonraki APK'lar eskisinin üzerine kurulur, veriler kalır.

APK yalnız 64 bit ARM (arm64-v8a) telefonlar içindir; 2017 sonrası hemen tüm Android telefonlar bu türdedir.

## Geliştirme

```bash
npm install
npx expo start          # Expo Go ile önizleme
npx tsc --noEmit        # tip denetimi
```

## Veri kaynakları

| Özellik | Kaynak | Not |
| --- | --- | --- |
| Haberler | TRT Haber, BBC Türkçe, DW Türkçe RSS | Yalnız başlık, özet ve bağlantı |
| Kripto (TL) | BtcTurk public ticker | |
| Kripto (USD) | CoinGecko anahtarsız API | Atıf gösterilir |
| BIST ve döviz | Herkese açık gecikmeli grafik verisi | Yalnız kişisel kullanım |
| Hava | Open-Meteo Forecast | CC BY 4.0, ticari olmayan kullanım |
| Dalga | Open-Meteo Marine | |
| Radyo | Radio Browser API | Dinleme tıklaması bildirilir |
| Harita | Natural Earth 110m (world-atlas) | Kamu malı |

## Yol haritası

- Sunucu tarafı AI özetleri (şu an RSS açıklamasının ilk iki cümlesi)
- EAS Update ile kablosuz güncelleme (Expo hesabı gerekir)
