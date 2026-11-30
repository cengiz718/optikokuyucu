# Optik Okuyucu Pro

Android tabanlı, kamera ile çalışan offline OMR sınav okuyucu.

## Özellikler

- Kamera veya galeriden optik form okuma
- Köşe işaretleriyle perspektif hizalama
- 2–5 seçenekli formlar
- 1–100 soru desteği
- A/B/C/D/E cevap anahtarı
- Doğru, yanlış, boş, net ve 100'lük puan
- Yanlış cevap katsayısı ayarı
- Düşük güvenli/çift işaretli soruları uyarı olarak gösterme
- Öğrenci ve sınav yönetimi
- Yerel sonuç saklama; internet yokken temel okuma devam eder
- Firebase ile çevrimiçi sonuç senkronizasyonu
- CSV raporu
- Yazdırılabilir, uygulamayla koordinatları eşleşen PDF optik formlar
- Google ile giriş
- İsteğe bağlı Gemini öğretmen asistanı
- GitHub Actions ile otomatik APK üretimi

## Önerilen kullanım

1. **Formlar** bölümünden bir şablon oluşturun ve yazdırın.
2. **Sınavlar** bölümünden soru sayısı, şık sayısı, cevap anahtarı ve yanlış katsayısını tanımlayın.
3. Öğrenciyi seçin.
4. **Tara** bölümünde formu köşe işaretleri tamamen görünecek şekilde çekin.
5. Sonucu kontrol edin. Düşük güvenli veya çift işaretli sorular varsa formu yeniden okutun.
6. Sonuçlar yerelde saklanır ve bağlantı varsa Firebase'e senkronize edilir.

## APK

GitHub Actions her push'ta debug ve release APK artifact'i üretir. \`v*\` etiketi oluşturulduğunda GitHub Release'e APK'lar eklenir.

> Not: Release APK'sının mağaza dağıtımı için kendi Android imzalama anahtarınızla imzalanması gerekir.
