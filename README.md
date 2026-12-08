# Ev Asistanı — Ortak Yaşam Web Yönetimi ve Test Otomasyonu

Ev arkadaşlarının üyelik, ortak görev, alışveriş ve gider/ödeme süreçlerini yöneten web uygulamasıdır. Git deposuna gönderilen değişikliklerle birim, entegrasyon, uçtan uca ve yapay zekâ test ajanı aşamalarını otomatik çalıştıran bir CI/CD sistemi kurulacaktır. Tüm testler başarılı olduğunda uygulama otomatik yayımlanacak; başarısızlık durumunda dağıtım durdurulup sonuçlar raporlanacaktır.

## Mevcut durum

Proje hazırlık aşamasındadır. Henüz çalışan web uygulaması, veri kaynağı entegrasyonu, otomatik testler, AI test ajanı, CI/CD iş akışı veya yayımlanmış sürüm yoktur. Bu depo Yazılım Doğrulama ve Geçerleme dersi için bağımsız web projesi olarak planlanmaktadır.

## Önerilen kapsam

- Hesap, ev üyeliği, davet ve yetki kontrolleri.
- Ortak görevler ve dönüşümlü görev sırası.
- Miktar bilgisiyle ortak alışveriş takibi.
- Gider paylaşımı, kısmi ödeme bildirimi ve alacaklı onayı.

Kapsam henüz kesinleşmemiştir. Kuruş toplamının korunması, davetin tek kullanımlı ve süreli olması, ev dışı erişimin engellenmesi, görev sırasının tutarlılığı ve onay öncesi bakiyenin değişmemesi test edilecek kurallar arasındadır.

## Planlanan test ve yayın akışı

Git push → Build → Unit Test → Integration Test → E2E Test → AI Agent Test → Deploy → Yayın doğrulaması.

Her aşama öncekinin başarısına bağlı olacaktır. Başarısızlık sonraki aşamaları ve dağıtımı engelleyecek; sonuçlar raporlanacaktır. AI test ajanının gereksinimleri ve test sonuçlarını analiz ederek eksik senaryoları belirlemesi planlanmaktadır. AI ile kod yazılması bu test aşamasının yerine geçmez.

## Teknoloji durumu

Java, JUnit ve Selenium ders duyurusuyla uyumlu önerilerdir; teknoloji seçimi henüz kesinleşmemiştir. Web çatısı, veri tabanı, CI/CD platformu, yayın ortamı ve AI sağlayıcısı/modeli seçilecektir. Alternatif araçların ders kapsamında kabul durumu ayrıca netleştirilecektir.

## Sonraki adımlar

1. Web kapsamını ve teknoloji tercihlerini kesinleştirmek.
2. Gerçek veri kaynağıyla çalışan ilk kullanıcı akışını geliştirmek.
3. Birim, entegrasyon, tarayıcı E2E ve gerçek AI ajanı testlerini bağlamak.
4. Hatalı aşamada dağıtımın durduğunu ve başarılı koşuda otomatik yayını doğrulamak.
