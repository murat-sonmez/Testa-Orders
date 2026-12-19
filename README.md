# testa-demo-orders

Testa ile test edilecek küçük, frontend'siz **sipariş yönetimi REST API'si**.
Bu proje Testa'nın kendisi değildir; Testa'nın gereksinimlere bağlayıp test runner üzerinden
çalıştıracağı JUnit testlerinin **hedef uygulamasıdır**.

- Java 21, Spring Boot 4.2, Spring Web MVC, Spring Data JPA, H2 (bellek içi)
- JUnit 6 (Jupiter API, JUnit 5 ile aynı `@Test`/`@Tag` modeli), AssertJ, Mockito, MockMvc
- Gerçek ödeme, e-posta, OAuth veya dış servis yok. Testler tarayıcı ya da ağ gerektirmez.

## Hızlı başlangıç

Gereken tek şey JDK 21 veya üstü (Java 25 ile de çalışır). Maven kurmaya gerek yok; proje içindeki
Maven Wrapper kullanılır:

- macOS / Linux: `./mvnw ...`
- Windows cmd: `mvnw.cmd ...`
- Windows PowerShell: `.\mvnw.cmd ...` ve `-D` parametreleri tırnak içinde, ör. `.\mvnw.cmd test "-Dgroups=DEMO-ORD-001"`.
  PowerShell'de `curl` yerine `curl.exe` yazın.

İlk çalıştırmada Maven ve bağımlılıklar indirilir, birkaç dakika sürebilir.

```bash
./mvnw spring-boot:run            # http://localhost:8080
# veya
./mvnw package -DskipTests && java -jar target/testa-demo-orders-0.1.0-SNAPSHOT.jar
```

Uygulama açıldığında üç sabit ürün yüklenir:

| id | ad              | fiyat   | stok |
|----|-----------------|---------|------|
| 1  | Mekanik Klavye  | 749.90  | 10   |
| 2  | Kablosuz Mouse  | 249.50  | 25   |
| 3  | 27" Monitör     | 4999.00 | 5    |

Veri bellektedir; uygulama yeniden başlatılınca başlangıç durumuna döner.

## API

| Metot | Yol | Açıklama | Başarılı | Hatalar |
|-------|-----|----------|----------|---------|
| GET  | `/api/v1/products` | Ürünler ve stok | 200 | |
| GET  | `/api/v1/products/{id}` | Tek ürün | 200 | 404 `PRODUCT_NOT_FOUND` |
| POST | `/api/v1/orders` | Sipariş oluştur, stoğu düş | 201 + `Location` | 400 `VALIDATION_FAILED`, `DUPLICATE_PRODUCT`, `MALFORMED_REQUEST` · 404 `PRODUCT_NOT_FOUND` · 409 `INSUFFICIENT_STOCK` |
| GET  | `/api/v1/orders/{id}` | Kalemler, toplam, durum | 200 | 404 `ORDER_NOT_FOUND` |
| POST | `/api/v1/orders/{id}/pay` | Ödemeyi simüle et: PENDING → PAID | 200 | 404 · 409 `INVALID_STATUS_TRANSITION` |
| POST | `/api/v1/orders/{id}/ship` | PAID → SHIPPED | 200 | 404 · 409 `INVALID_STATUS_TRANSITION` |
| POST | `/api/v1/orders/{id}/cancel` | PENDING/PAID → CANCELLED, stok geri yüklenir | 200 | 404 · 409 `INVALID_STATUS_TRANSITION` |

### Durum geçişleri

```
PENDING ──pay──► PAID ──ship──► SHIPPED
   │               │
   └────cancel─────┴──► CANCELLED     (stok iade edilir)
```

SHIPPED ve CANCELLED son durumlardır. Geçersiz geçiş `409 Conflict` döner ve sipariş değişmez.

### Örnekler

```bash
curl -s localhost:8080/api/v1/products

curl -s -X POST localhost:8080/api/v1/orders -H 'Content-Type: application/json' \
  -d '{"items":[{"productId":1,"quantity":2},{"productId":2,"quantity":1}]}'
# {"id":1,"status":"PENDING","items":[...],"totalAmount":"1749.30",...}

curl -s -X POST localhost:8080/api/v1/orders/1/pay
curl -s -X POST localhost:8080/api/v1/orders/1/ship
```

Hata gövdesi her zaman aynı şekildedir:

```json
{"timestamp":"...","status":409,"code":"INVALID_STATUS_TRANSITION",
 "message":"Sipariş durumu PENDING iken SHIPPED durumuna geçilemez.",
 "path":"/api/v1/orders/1/ship","details":[]}
```

### Tasarım kuralları

- **Para:** `BigDecimal`, 2 ondalık, veritabanında `DECIMAL(12,2)`. JSON'da tutarlar **string** olarak döner
  (`"749.90"`), böylece istemcide de kayan nokta yuvarlaması olmaz.
- **Bütünlük:** Sipariş oluşturma önce tüm kalemleri doğrular, sonra stoğu düşer; tamamı tek transaction'dır.
  Başarısız istek hiçbir stok veya sipariş değişikliği bırakmaz. Stok satırları işlem sırasında kilitlenir.
- Aynı ürün bir siparişte iki kez yazılamaz (`DUPLICATE_PRODUCT`); miktar bir kalemde toplanmalı.
- Sipariş kalemleri ürün adı ve birim fiyatı sipariş anındaki haliyle saklar.
- Opsiyonel: `demo.reset-endpoint.enabled=true` ile `POST /api/v1/test-support/reset` açılır; çalışan
  bir sunucuya karşı dışarıdan test koşulacaksa veriyi sıfırlar. Varsayılan olarak kapalıdır.

## Testler

```bash
./mvnw test                       # tüm testler (unit + API + katalog kontrolü)
./mvnw test -Dgroups=unit         # yalnızca unit testler
./mvnw test -Dgroups=api          # yalnızca API/entegrasyon testleri
./mvnw test -Dgroups=FR-02        # bir gereksinime bağlı tüm senaryolar
```

| Tür | Sınıflar | Ne kontrol eder |
|-----|----------|-----------------|
| Unit (`@Tag("unit")`) | `OrderStatusTest`, `OrderTest`, `ProductTest`, `OrderServiceTest` | Durum geçiş matrisi, toplam hesabı, stok kuralları; Spring/DB yok |
| API (`@Tag("api")`) | `ProductCatalogApiTest`, `OrderCreationApiTest`, `OrderLifecycleApiTest`, `OrderApiEdgeCaseTest` | Uygulama test ortamında açılır, gerçek HTTP katmanı (MockMvc) + JPA + H2 |
| Katalog (`@Tag("catalog")`) | `TestCatalogConsistencyTest` | Katalog ile koddaki `@Tag`'lerin birebir uyumu |

**Bağımsızlık:** Her API testi `@BeforeEach` ile siparişleri siler ve kataloğu varsayılan ürünlere döndürür.
Hiçbir test başka bir testin verisine veya çalıştırılma sırasına bağlı değildir.

## automationKey kataloğu

Her Testa senaryosu tam olarak **bir** JUnit test metoduna bağlıdır. Metot `@Tag("<automationKey>")`,
sınıfı `@Tag("<requirementCode>")` taşır. Görünen ad (`@DisplayName`) değişebilir; anahtar değişmez.

| automationKey | Requirement | Senaryo | Test |
|---------------|-------------|---------|------|
| `DEMO-CAT-001` | FR-01 Ürün kataloğu | Ürün listesi beklenen ürün alanlarını içerir | `ProductCatalogApiTest#productListContainsExpectedFields` |
| `DEMO-CAT-002` | FR-01 Ürün kataloğu | Var olmayan ürün kimliği 404 döndürür | `ProductCatalogApiTest#unknownProductReturns404` |
| `DEMO-ORD-001` | FR-02 Sipariş oluşturma ve stok kontrolü | Geçerli ürün ve miktarla sipariş oluşturulur; toplam tutar doğru hesaplanır | `OrderCreationApiTest#createsOrderWithCorrectTotal` |
| `DEMO-ORD-002` | FR-02 | Miktar sıfır veya negatifse istek reddedilir | `OrderCreationApiTest#rejectsZeroOrNegativeQuantity` |
| `DEMO-ORD-003` | FR-02 | Stok yetersizse istek reddedilir ve sipariş oluşturulmaz | `OrderCreationApiTest#rejectsWhenStockIsInsufficient` |
| `DEMO-ORD-004` | FR-02 | Sipariş oluşturulduktan sonra ürün stoğu sipariş miktarı kadar azalır | `OrderCreationApiTest#decreasesStockByOrderedQuantity` |
| `DEMO-LIFE-001` | FR-03 Sipariş durum geçişleri ve iptal | Bekleyen sipariş başarıyla ödenir ve durumu PAID olur | `OrderLifecycleApiTest#pendingOrderCanBePaid` |
| `DEMO-LIFE-002` | FR-03 | Ödenmiş sipariş gönderilebilir ve durumu SHIPPED olur | `OrderLifecycleApiTest#paidOrderCanBeShipped` |
| `DEMO-LIFE-003` | FR-03 | Ödenmemiş sipariş gönderilmek istenirse işlem reddedilir ve durumu değişmez | `OrderLifecycleApiTest#unpaidOrderCannotBeShipped` |
| `DEMO-LIFE-004` | FR-03 | Bekleyen sipariş iptal edilir; durum CANCELLED olur ve stok geri yüklenir | `OrderLifecycleApiTest#pendingOrderCancelRestoresStock` |

Aynı bilgi makinece okunabilir olarak
[`src/test/resources/testa/test-catalog.json`](src/test/resources/testa/test-catalog.json) dosyasındadır
(`automationKey`, `requirementCode`, `title`, `type`, `testClass`, `testMethod`). Testa kataloğu bu
dosyadan senkronize edebilir; requirement eşlemesi `requirementCode` alanından yapılır, test adından tahmin edilmez.
`TestCatalogConsistencyTest` dosya ile kodun ayrışmasını yakalar: anahtar tekrarı, katalogda olmayan bir
`DEMO-` etiketi, etiketsiz katalog kaydı veya yanlış requirement etiketi testi kırar.

**Yeni senaryo eklerken:** test metodunu yazın, `@Tag("DEMO-...")` ekleyin, sınıfın requirement etiketini
kontrol edin, `test-catalog.json`'a kaydı ekleyin ve bu tabloyu güncelleyin.

## Tek bir automationKey'i çalıştırmak

```bash
# Maven ile doğrudan
./mvnw test -Dgroups=DEMO-ORD-001

# Birden fazla anahtar (JUnit tag ifadesi, "|" = veya)
./mvnw test -Dgroups='DEMO-LIFE-001|DEMO-LIFE-002'

# Runner için önerilen yol: anahtar doğrulaması + bilinmeyen anahtar raporu
scripts/run-tests.sh DEMO-ORD-001
scripts/run-tests.sh DEMO-LIFE-001 DEMO-LIFE-002
```

Katalog kontrolü ve unit testler `DEMO-` etiketi taşımadığı için bu filtrede çalışmaz; yalnızca istenen
senaryo koşar.

`scripts/run-tests.sh`:

1. Her anahtarı `^DEMO-[A-Z]+-[0-9]{3}$` ile doğrular. Uymayan girdi (ör. `DEMO-ORD-001|unit`) hiç
   çalıştırılmadan çıkış kodu **2** ile reddedilir; keyfi tag ifadesi ya da komut geçirilemez.
2. Önceki raporları siler, `./mvnw test -Dgroups=<anahtarlar> -Dtesta.keys=<anahtarlar>` çalıştırır.
3. Çıkış kodu: **0** hepsi geçti, **1** başarısız/hatalı test veya bilinmeyen anahtar var, **2** geçersiz kullanım.

## Sonuçları okumak

Her çalıştırmada iki rapor üretilir:

- **Standart JUnit XML:** `target/surefire-reports/TEST-*.xml`
- **Testa sonuç sözleşmesi:** `target/testa-results/results.json`

`results.json`, test kodunda kayıtlı bir JUnit Platform dinleyicisi
(`src/test/java/dev/testa/demo/testa/TestaResultListener.java`) tarafından yazılır. Yalnızca `DEMO-` etiketli
testler raporlanır:

```json
{
  "runStartedAt": "2026-12-19T15:40:24.287Z",
  "runFinishedAt": "2026-12-19T15:40:30.014Z",
  "requestedKeys": ["DEMO-LIFE-004", "DEMO-NOPE-999"],
  "summary": {"total": 2, "passed": 0, "failed": 1, "error": 1, "skipped": 0},
  "results": [
    {
      "automationKey": "DEMO-LIFE-004",
      "requirementCode": "FR-03",
      "status": "FAILED",
      "startedAt": "2026-12-19T15:40:29.183Z",
      "finishedAt": "2026-12-19T15:40:30.002Z",
      "durationMs": 819,
      "errorSummary": "AssertionFailedError: expected: 5 but was: 3",
      "displayName": "DEMO-LIFE-004: Bekleyen sipariş iptal edilir; ...",
      "testClass": "dev.testa.demo.order.OrderLifecycleApiTest",
      "testMethod": "pendingOrderCancelRestoresStock"
    },
    {
      "automationKey": "DEMO-NOPE-999",
      "requirementCode": null,
      "status": "ERROR",
      "startedAt": "2026-12-19T15:40:30.014Z",
      "finishedAt": "2026-12-19T15:40:30.014Z",
      "durationMs": 0,
      "errorSummary": "Bilinmeyen automationKey: DEMO-NOPE-999 (testa/test-catalog.json içinde yok). Yalnızca katalogdaki anahtarlar çalıştırılabilir.",
      "displayName": null, "testClass": null, "testMethod": null
    }
  ]
}
```

Durum eşlemesi:

| status | Ne zaman |
|--------|----------|
| `PASSED` | Test başarıyla bitti |
| `FAILED` | Bir doğrulama (`AssertionError`) tutmadı: iş kuralı bozuk |
| `ERROR` | Doğrulama dışı istisna (ör. uygulama bağlamı açılamadı), test başlatılamadı veya istenen anahtar bilinmiyor / hiçbir testle eşleşmedi |
| `SKIPPED` | Test devre dışı ya da varsayım (`assumeTrue`) sağlanmadı |

Zamanlar UTC ISO-8601'dir (milisaniye hassasiyetinde). `testa.resultsFile` sistem özelliğiyle çıktı yolu
değiştirilebilir: `./mvnw test -Dgroups=DEMO-ORD-001 -Dtesta.resultsFile=/tmp/run-42.json`.

## Runner ile anlaşılacak noktalar (öneri)

Runner'ı geliştiren arkadaşla şu sözleşme üzerinden ilerlemek önerilir:

| Konu | Öneri |
|------|-------|
| Testlerin bulunması | Maven Surefire varsayılanı: `src/test/java` altındaki `*Test` sınıfları. Anahtar → metot eşlemesi `test-catalog.json`'da. |
| Filtreleme | JUnit tag ifadesi: `-Dgroups=KEY1\|KEY2`. Runner kendi girdisini doğrudan Maven'a geçirmemeli; `scripts/run-tests.sh` veya aynı regex doğrulaması kullanılmalı. |
| İzinli anahtarlar | Yalnızca `test-catalog.json` içindeki anahtarlar. Bilinmeyen anahtar `ERROR` sonucu ve açıklama üretir. |
| Sonuç yakalama | `target/testa-results/results.json` (birincil), gerekirse `target/surefire-reports/*.xml`. |
| Paralellik | Her çalıştırma ayrı bir çalışma dizininde (veya farklı `testa.resultsFile`) olmalı; testler bellek içi DB kullandığı için aynı JVM'i paylaşan iki run karışmaz ama `target/` klasörü paylaşılırsa raporlar çakışır. |
| Run durumu | Maven çıkış kodu 0/1 test sonucunu, 2 geçersiz isteği belirtir. Maven/JVM hiç başlamazsa runner bunu run seviyesinde `error` olarak işaretlemeli. |

## Proje yapısı

```
src/main/java/dev/testa/demo/
  product/   Product, ProductController, ProductService, ProductCatalogSeeder
  order/     Order, OrderItem, OrderStatus, OrderController, OrderService, DTO'lar
  common/    Money, ApiError, GlobalExceptionHandler, ApiException
  support/   DemoDataReset, başlangıç tohumlama, opsiyonel reset endpoint'i
src/test/java/dev/testa/demo/
  product/, order/   unit ve API testleri
  catalog/           TestCatalogConsistencyTest
  testa/             TestaResultListener, TestCatalog
  support/           ApiTestBase (ortak kurulum, veri sıfırlama)
src/test/resources/testa/test-catalog.json
scripts/run-tests.sh
```
