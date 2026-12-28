# EvOrtak Web ürün gereksinimleri

Aşağıdaki kurallar hedef davranışı tanımlar. Test raporlarında her kuralın sabit kimliği kullanılır.

## Ev üyeliği ve yetki

- **EV-01** Bir davet yalnızca bir kez kullanılabilir. İlk başarılı kullanımdan sonraki denemeler reddedilir.
- **EV-02** Her davetin bir geçerlilik süresi vardır. Süresi dolan davetle eve katılınamaz.
- **EV-03** Kullanılmamış davet iptal edilebilir. İptal edilen davetle eve katılınamaz.
- **EV-04** Sunucu, işlem yetkisini ilgili evdeki yönetici veya üye rolüne göre kontrol eder. Üyenin yöneticiye özel bir işlemi doğrudan API üzerinden çağırması da engellenir.
- **EV-05** Kullanıcı, üyesi olmadığı evin kayıtlarını kimliklerini bilse bile okuyamaz, değiştiremez veya silemez.

## Görev yönetimi

- **GRV-01** Her görev için planlanan sorumlu ve görevi gerçekten yapan kişi ayrı kaydedilir.
- **GRV-02** Sıra A’dayken görevi B tamamlarsa tamamlanan kayıtta sorumlu A, yapan B olur. Sıra A’dan itibaren yalnızca bir adım ilerler.
- **GRV-03** Aynı görev için çift tıklama veya eşzamanlı tamamlama istekleri sonucunda sıra toplam bir adım ilerler.
- **GRV-04** Erteleme planlanan sorumluyu değiştirmez.
- **GRV-05** Tamamlama geri alındığında yapan bilgisi temizlenir.

## Alışveriş yönetimi

- **ALS-01** Listeye ürün adı ve miktarı birlikte eklenebilir.
- **ALS-02** Ürün alındı olarak işaretlenebilir. İşaret geri alındığında ürün yeniden alınacaklar arasında görünür.
- **ALS-03** Ürün listeye yeniden eklendiğinde önceki miktarı korunur.

## Gider ve ödeme yönetimi

- **GDR-01** Payların toplamı gider tutarına kuruşu kuruşuna eşit olmalıdır. Eşit bölüşümde paylar arasındaki fark en fazla bir kuruştur. Örneğin 100,00 TL üç kişiye 33,34 TL + 33,33 TL + 33,33 TL olarak dağıtılır.
- **GDR-02** “Ödedim” bildirimi beklerken borç değişmez. Alacaklı onayladığında borç onaylanan tutar kadar azalır.
- **GDR-03** Alacaklı bildirimi reddederse veya borçlu bildirimi geri çekerse borç değişmez.
- **GDR-04** Bir gidere bağlı bekleyen ödeme bildirimi varken o gider düzenlenemez.
- **GDR-05** Ödenmemiş borcu, kapanmamış alacağı veya onaylaması gereken bekleyen ödeme bildirimi bulunan üye evden ayrılamaz ve çıkarılamaz. Bildirimin reddedilmesi alacağı kapatmaz.
