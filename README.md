# EvOrtak Web

Ev arkadaşları görev sırasını, ortak alışveriş listesini, giderleri ve ödemeleri aynı ev üzerinden yönetir. Uygulama Java 17, Spring Boot, Thymeleaf ve Spring Security kullanır. H2, PostgreSQL uyumluluk modunda bellekte çalışır. Uygulama kapanınca kayıtlar silinir.

## Yerel çalıştırma

JDK 17 ve Maven 3.9 ile proje kökünde çalıştırın.

```sh
mvn spring-boot:run
```

[Ana sayfayı](http://localhost:8080) açın. [Sağlık kontrolü](http://localhost:8080/api/health) oturum açmadan HTTP 200 ve `{"status":"UP"}` döndürür.

## Testler ve rapor

Selenium testleri için Chrome, analiz için Python 3.9+ gerekir. Python betikleri yalnızca standart kütüphaneyi kullanır. İlk çalıştırmada Selenium Manager uyumlu sürücüyü indirebilir.

```sh
mvn test
mvn -Pe2e test
python3 scripts/ai_test_agent.py
```

İlk komut birim ve entegrasyon testlerini, ikinci komut yalnızca Headless Chrome testlerini çalıştırır. Temiz sonuçlar için ilk komutu `mvn clean test` ile değiştirebilirsiniz. İki test grubu arasında `clean` çalıştırmayın. Ajan her iki grubun `target/surefire-reports/*.xml` dosyalarını birlikte okur.

[AI test raporu](target/ai-agent-report.md) test sayılarını, hata mesajlarını, kısa hata izlerini ve [gereksinimlere](docs/requirements.md) göre sınır durum önerilerini içerir. Ajan, JUnit metotlarını XML ile karşılaştırır. `*IntegrationTest` entegrasyon, `*E2ETest` E2E sınıfıdır. Diğer testler birim testi sayılır. Yeni testlerin gereksinim bağlantılarını `scripts/ai_test_agent.py` içindeki `RULES` tablosuna ekleyin. Bu eşleşmeler tek başına gereksinimin tüm yollarının sınandığını kanıtlamaz.

Ajan, başarısız veya atlanan test, eksik aşama, bozuk XML ya da kaynak ve sonuç uyuşmazlığı olduğunda raporu yazıp `1` ile çıkar. API anahtarının olmaması ve sağlayıcı hataları tek başına başarısızlık yaratmaz. Ajanın çevrimdışı testlerini çalıştırmak için `python3 -m unittest discover -s scripts -v` kullanın.

## GitHub Actions

[CI/CD iş akışı](.github/workflows/ci-cd.yml) `main` dalına push, hedefi `main` olan pull request ve elle başlatma olaylarında çalışır.

1. **Build → Unit Test → Integration Test** önce çalıştırılabilir JAR üretir. CI içinde `EVORTAK_ORDERED_TESTS=true` Maven profilini etkinleştirir. İki Surefire çalıştırması sıralıdır. Birim aşaması hata verirse entegrasyon başlamaz.
2. **E2E Test** yalnızca ilk iş başarılıysa Chrome ve ChromeDriver kurup tarayıcı testlerini çalıştırır.
3. **AI Agent Test** iptal dışındaki başarısızlıklarda da mevcut test raporlarını inceler. Derleme XML üretmeden durduysa eksik kanıtı ve iş sonucunu bildirir. Tam derleme günlüğü ilgili Actions işindedir. Markdown raporu iş özetine ve `ai-agent-report` artifact'ına yazılır.
4. **Deploy (dry-run)** yalnızca üç iş de başarılıysa ilk işin JAR dosyasını indirir. Uygulamayı yalnızca `127.0.0.1` üzerinde geçici bir portta başlatır, sağlık yanıtını doğrular ve süreci kapatır. Dış ortama yayın yapılmaz.

CI akışını yerelde sırasıyla denemek için macOS veya Linux üzerinde aşağıdaki komutları çalıştırın.

```sh
mvn -B clean package -DskipTests &&
EVORTAK_ORDERED_TESTS=true mvn -B test &&
mvn -B -Pe2e test &&
python3 scripts/ai_test_agent.py &&
python3 scripts/deploy_dry_run.py
```

Yerel zincir ilk hatada durur. Test hatasını incelemek için ajanı ayrıca çalıştırın. GitHub Actions bu incelemeyi otomatik yapar.

## İsteğe bağlı Gemini veya Groq analizi

GitHub deposunda **Settings → Secrets and variables → Actions → New repository secret** yolunu açın. Ad olarak `GEMINI_API_KEY` veya `GROQ_API_KEY` girin, anahtarı **Secret** alanına yapıştırıp **Add secret** seçin. Anahtarı dosyaya veya commit'e eklemeyin. [GitHub Secrets kılavuzu](https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/use-secrets)

Anahtarlar yalnızca `main` dalında push veya elle başlatma sırasında analiz adımına verilir. Pull request'lerde yerel analiz kullanılır. Yerelde aynı isimli ortam değişkenleri okunur. İki anahtar da varsa önce Gemini, çağrı başarısız olursa Groq denenir. Model seçimi için `GEMINI_MODEL` veya `GROQ_MODEL` ortam değişkenini ayarlayabilirsiniz. Sağlayıcı kotası ve model erişimi hesabınıza bağlıdır.

Anahtar tanımlandığında gereksinim metinleri, test adları, durumlar ve kısaltılmış hata bilgileri sağlayıcıya gönderilir. Ham XML, sistem özellikleri ve uygulama kaynak kodu gönderilmez. Test mesajlarında hassas veri kullanmayın. Model yorumu yayın kararını değiştirmez. [Gemini API](https://ai.google.dev/api/generate-content) · [Groq API](https://console.groq.com/docs/quickstart)
