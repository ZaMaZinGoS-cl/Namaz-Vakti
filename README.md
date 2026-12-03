# Namaz Vakti (kişisel Android uygulaması)

- Vakitler Diyanet yöntemiyle telefonda hesaplanır (İmsak 18°, Yatsı 17°, Diyanet temkinleri). İnternet gerekmez.
- Konum GPS/ağdan alınır, uygulama her açıldığında güncellenir.
- Her vakit için ayrı aç/kapat (Güneş varsayılan kapalı).
- İsteğe bağlı "vakitten X dakika önce" hatırlatması (5–45 dk).
- Telefon yeniden başlasa da alarmlar kendiliğinden yeniden kurulur.

## APK'yı GitHub'da derleme

1. github.com'da ücretsiz bir hesap açın, sonra **New repository** ile yeni bir repo oluşturun (örneğin `namaz-vakti`, Private seçebilirsiniz).
2. Repo sayfasında **Add file → Upload files**'a tıklayın. ZIP'ten çıkan `NamazVakti` klasörünün **içindekileri** (`.github` klasörü dahil) sürükleyip bırakın, ardından **Commit changes**'e tıklayın.
   - Bilgisayarda gizli dosyalar görünmüyorsa `.github` klasörünü göremeyebilirsiniz. Bu durumda gizli dosyaları gösterin ya da GitHub'da **Add file → Create new file** ile `.github/workflows/build.yml` adlı bir dosya oluşturup içine buradaki `build.yml` dosyasının içeriğini yapıştırın.
3. **Actions** sekmesine geçin. "APK derle" işi kendiliğinden başlar ve yaklaşık 3–5 dakika sürer.
4. İş yeşil tik aldığında üstüne tıklayın. Sayfanın altındaki **Artifacts** bölümünden **NamazVakti-apk**'yı indirin. Bu bir ZIP dosyasıdır, içinden `NamazVakti.apk` çıkar.

## Telefona kurma

1. APK'yı telefona atın ve açın. "Bilinmeyen kaynaklardan yüklemeye izin ver" sorusuna izin verin.
2. Uygulamayı açtığınızda **bildirim** ve **konum** izinlerini verin.
3. **"Arka planda çalışmaya izin ver"** düğmesine basıp pil kısıtlamasını kaldırın. Xiaomi, Samsung, Huawei gibi telefonlarda bu adım önemlidir; yapılmazsa bildirimler gecikebilir ya da hiç gelmeyebilir.
   - Xiaomi'de ek olarak: Ayarlar → Uygulamalar → Namaz Vakti → **Otomatik başlatma: açık**.
