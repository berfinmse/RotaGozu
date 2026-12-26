# RotaGözü

Yürürken ya da araçtayken bozuk zeminleri telefonun sensörleriyle algılayan, kullanıcıların
fotoğraflı bildirimleriyle doğrulayan ve erişilebilirlik profiline göre rota öneren Android uygulaması.

## Özellikler

- **Kayıt:** Yürüyüş/araç modu otomatik seçilir; sarsıntılar arka planda algılanır, canlı grafikte gösterilir.
- **Harita:** Engeller türüne göre renkli pinlerle, ısı haritasıyla ya da ekran okuyucuya uygun listeyle görülür.
- **Bildirim:** CameraX ile fotoğraf, tür ve not eklenir. Başkaları "Hâlâ var / Artık yok" diye doğrular.
- **Rota:** Alternatif yollar seçili profile göre puanlanır, en uygunu önerilir.
- **Profil:** Puan, seviye, rozetler, bildirimlerin yönetimi ve haftalık rapor.
- **Çevrimdışı çalışma:** Veriler önce Room'a yazılır, internet gelince Firebase ile eşitlenir.

## Kurulum

1. Projeyi Android Studio ile aç ve Gradle eşitlemesini bekle (JDK 17, Android SDK 37).
2. Bir telefon (Android 8.0+) bağla ve **Run**'a bas.

**Hiçbir anahtar gerekmez.** Firebase yapılandırılmamışsa uygulama demo modunda açılır: hesaplar ve
veriler yalnızca telefonda tutulur. Harita, adres arama ve rota için anahtarsız OpenStreetMap
servisleri kullanılır; rota servisine ulaşılamazsa örnek yollar gösterilir ve bu ekranda belirtilir.

Demo modunda sunum için:

- **Profil → Ayarlar → Örnek engeller ekle** çevrene kurgusal kullanıcıların kayıtlarını ekler.
- **Rota** sonuçlarındaki **Örnek engel ekle** seçili yola engel koyar; önerinin değiştiği görülür.

### Firebase'i bağlamak (isteğe bağlı)

1. [Firebase konsolunda](https://console.firebase.google.com) proje aç, `com.rotagozu.app` paket adıyla
   Android uygulaması ekle. Google ile giriş için bilgisayarının SHA-1 parmak izini de gir.
2. Authentication'da **E-posta/Şifre** ve **Google**'ı etkinleştir; Firestore ve Storage'ı oluştur.
3. [`firestore.rules`](firestore.rules) ve [`storage.rules`](storage.rules) içeriğini konsoldaki
   **Rules** sekmelerine yapıştırıp yayımla.
4. `google-services.json` dosyasını `app/` klasörüne koy ve yeniden derle.

Storage açılmazsa bildirimler yine paylaşılır, fotoğraflar yalnızca çeken telefonda kalır.
`google-services.json` ve `local.properties` `.gitignore` içindedir, depoya eklenmez.

## Mimari

MVVM + Repository. Bağımlılıklar [`AppContainer`](app/src/main/java/com/rotagozu/app/di/AppContainer.kt)
içinde elle kurulur; ek bir DI kütüphanesi yoktur.

```
Compose ekranı ──► ViewModel ──► Repository ──► Room (tek doğru kaynak)
                                                  ▲
SensorRecordingService ── AnomalyDetector ────────┤
                                                  ▼
                        WorkManager ► SyncEngine ► RemoteDataSource (Firebase / bellek içi)
```

| Klasör | Görevi |
| --- | --- |
| `config/` | Ayarlanabilir bütün sabitler: algılama, güven skoru, puanlar, rota ağırlıkları |
| `domain/` | Android'e bağımlı olmayan kurallar ve hesaplar; birim testleri buradadır |
| `data/` | Room, oturum, senkronizasyon, konum, rota ve arama servisleri |
| `service/` | Kayıt yapan foreground service ve "Burada ne vardı?" bildirimi |
| `ui/` | Ekranlar ve ViewModel'ler |

Dış servisler arayüzlerin arkasındadır, bu yüzden yerel karşılıklarıyla değiştirilebilir:

| Arayüz | Asıl | Yerel karşılık |
| --- | --- | --- |
| `AuthRepository` | Firebase Auth | `LocalAuthRepository` |
| `RemoteDataSource` | Firestore + Storage | `InMemoryRemoteDataSource` |
| `RouteProvider` | OSRM | `MockRouteProvider` |

### Senkronizasyon

Değişen kayıt Room'da "bekliyor" olarak işaretlenir ve WorkManager'a iş verilir. İş internet varken
önce yereldeki değişiklikleri gönderir, sonra yalnızca son eşitlemeden beri değişenleri alır.
Başarısız olursa artan aralıklarla yeniden denenir; kayıtlar cihazda durduğu için kaybolmaz.

## Algoritmalar

### Zemin bozukluğu algılama

[`AnomalyDetector`](app/src/main/java/com/rotagozu/app/domain/detection/AnomalyDetector.kt) her
ivmeölçer örneğinde şunları yapar:

1. Alçak geçiren filtreyle yerçekimini bulup ivmeden çıkarır.
2. Kalan ivmenin düşey bileşenini alır; telefonun cepteki açısı sonucu etkilemez.
3. Kayan pencerede `eşik = max(taban, |ortalama| + k × standart sapma)` hesaplar. Adım ya da motor
   titreşimi gibi sürekli hareketler eşiği yükselttiği için engel sayılmaz.
4. Eşik aşılınca 250 ms içindeki tepeyi bulur ve şiddeti 0-1 arasına taşır.
5. Jiroskop hızlı dönüş gösteriyorsa (telefon cepten çıkarılıyor) olayı yok sayar.

Yürüyüş ve araç için ayrı eşikler vardır; mod GPS hızı ve adımlardan belirlenir. Eşikler gerçek yolda
kalibre edilmemiş başlangıç değerleridir ve `DetectionConfig` içinden ayarlanır.

### Güven skoru

15 m içindeki kayıtlar tek noktada birleşir. Skor `1 − ∏(1 − ağırlık)` ile hesaplanır: fotoğraf 0,45,
elle bildirim 0,30, sensör 0,20, başkasının doğrulaması 0,30. Her "Artık yok" yanıtı skoru 0,60 ile
çarpar. %60'a ulaşan nokta doğrulanmış sayılır; bunun için tek kişi yetmez.

### Profile göre rota

Rotaya 15 m'den yakın her engel, `profil ağırlığı × güven skoru` kadar **ek saniye** ceza getirir.
Süre + ceza toplamı en düşük rota önerilir. Örneğin merdiven, tekerlekli sandalye için 30 dakika,
yaya için 45 saniye, sürücü için 0'dır. Ağırlıkların tamamı
[`RouteConfig`](app/src/main/java/com/rotagozu/app/config/RouteConfig.kt) dosyasındadır.
Öneri yalnızca uygulamadaki kayıtlara dayanır; "bilinen engel yok" yolun engelsiz olduğunu garanti etmez.

### Puan, rozet ve sürüş skoru

Fotoğraflı bildirim 10, fotoğrafsız 5, doğrulama 3, yürünen her km 5 puandır. Puanlar güncel
katkılardan yeniden hesaplanır; ekleyip silerek puan kazanılamaz. Kazanılan rozet geri alınmaz.
Sürüş skoru 100'den başlar, 10 km başına düşen sert fren ve viraj sayısına göre azalır.

## Gizlilik notu

| Veri | Neden | Nerede |
| --- | --- | --- |
| Ad, e-posta | Oturum ve bildirim sahibini göstermek | Firebase Auth; ad ayrıca Firestore |
| Bildirimin konumu, türü, notu, fotoğrafı | Engeli haritada göstermek | Herkese açık |
| Sensörün algıladığı nokta | Engeli haritada göstermek | Herkese açık; arayüzde adsız, buluta saatsiz gider |
| Kayıt özetleri (süre, mesafe, fren) | Haftalık rapor | Yalnızca telefonda |
| Erişilebilirlik profili, puan, rozet | Rota önerisi ve profil | Kullanıcının kendine özel belgesi |

- **İzlenen yol ve ham sensör verisi saklanmaz, paylaşılmaz.** Misafir kayıtları telefondan çıkmaz.
- Paylaşılan kayıtlarda sahipliği denetlemek için kullanıcı kimliği (uid) bulunur. Uygulama göstermez,
  ama veritabanını doğrudan okuyan biri aynı kişinin noktalarını eşleştirebilir. Gerçek bir yayında
  sahiplik bilgisi ayrı ve kapalı bir koleksiyona taşınmalıdır.
- Kullanıcı kendi kayıtlarını **Profil → Bildirimlerim**'den siler. İçerik ve fotoğraf buluttan da
  kaldırılır; diğer telefonların öğrenmesi için yalnızca "silindi" işareti kalır.
- Fotoğraflarda **insan yüzü ve araç plakası bulunmamalıdır**; uygulama çekim ekranında uyarır.
- Aranan yer ile rota uçları OpenStreetMap servislerine (Nominatim, OSRM) gönderilir.

## Testler

```
./gradlew testDebugUnitTest            # algoritma, puan, rota ve rapor kuralları
./gradlew connectedDebugAndroidTest    # Room ve iki telefonlu senkronizasyon (cihaz ister)
```

## Kaynaklar

Harita verisi © [OpenStreetMap katkıcıları](https://www.openstreetmap.org/copyright). Rota:
[OSRM / FOSSGIS](https://routing.openstreetmap.de), arama: [Nominatim](https://nominatim.org).
