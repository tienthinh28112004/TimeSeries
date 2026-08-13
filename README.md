# Bai 1

Du an Maven cho bai 1: nen du lieu time-series lay tu mot mock webservice, ap dung quy tac chi ghi log khi co bien dong lon hon 2% so voi mau da ghi gan nhat, va van dam bao du lieu duoc flush dinh ky neu khong co bien dong lon.

## Tong quan

Ung dung duoc chia thanh 2 thanh phan chinh:

- **Time-series compressor**: lap lich lay du lieu moi 2 giay mot lan, so sanh voi mau gan nhat da ghi log, va quyet dinh ghi `INFO` hoac `DEBUG`
- **Mock statistics webservice**: mo phong mot API JSON noi bo tra ve field `user` ngau nhien trong khoang 4000-4500, co them loi tam thoi va tre response de test xu ly timeout/content error

## Tinh nang

- Lay du lieu dinh ky bang `ScheduledExecutorService`
- Kiem tra bien dong so voi mau da ghi gan nhat
- Neu `user` tang/giam hon 2% thi ghi log `INFO`
- Neu chua vuot nguong thi tam giu du lieu va ghi `DEBUG` khi flush sau 12 giay
- Neu da qua 12 giay ma chua co bien dong lon, van bat buoc ghi log
- Xu ly loi API voi muc `ERROR` khi timeout hoac content error
- Mo webservice mock noi bo bang `HttpServer`
- Ghi log ra console va file, co rolling theo thoi gian va dung luong

## Cong nghe su dung

| Thanh phan | Thu vien / Cong nghe |
|---|---|
| Ngon ngu | Java 21 |
| Build | Maven |
| JSON | Jackson Databind 2.18.2 |
| Logging | SLF4J + Logback 1.5.16 |
| HTTP client | `java.net.http.HttpClient` |
| HTTP server mock | `com.sun.net.httpserver.HttpServer` |
| Dong goi | `maven-assembly-plugin` (`jar-with-dependencies`) |

## Cau truc thu muc

```text
src/main/java/bai1/
    Bai1.java                   Diem vao chuong trinh, dieu phoi luong chinh
    DaemonThreadFactory.java    Tao thread daemon cho scheduler
    JsonApiClient.java          Goi API JSON va parse payload
    MockStatisticsWebService.java Mock API noi bo tra ve du lieu time-series
    Reading.java                Model cho mot lan do/ghi nhan du lieu
    StatisticsPayload.java      DTO JSON tra ve tu mock API
src/main/resources/
    logback.xml                 Cau hinh log rolling ra file va console
```

## Cau hinh log

File `src/main/resources/logback.xml` da cau hinh:

- Console appender
- Rolling file appender
- Moi file log toi da `1MB`
- Tong dung luong toi da cua thu muc log `20MB`
- Luu log toi da `1 ngay`

## Build va chay

### Yeu cau

- Java 21
- Maven 3

### Build project

```bash
mvn clean package
```

Sau khi build xong, file jar co the chay se nam trong `target/` voi ten:

```text
bai1-1.0.0-jar-with-dependencies.jar
```

### Chay chuong trinh

```bash
java -jar target/bai1-1.0.0-jar-with-dependencies.jar
```

Chuong trinh se:

- Mo mock webservice noi bo
- Goi API moi 2 giay
- Quan ly log theo nguong 2%
- Tu dong dong lai sau 1 phut theo cau hinh mac dinh trong `main`

## Luat nen du lieu

Chuong trinh su dung quy tac:

- Lay mau moi
- So sanh `user` hien tai voi mau da ghi gan nhat
- Neu bien dong lon hon `2%` thi ghi ngay log `INFO`
- Neu chua vuot nguong thi tam giu mau va chi ghi `DEBUG` neu qua `12 giay` ma van khong co bien dong lon
- Neu qua gioi han thoi gian thi van phai flush du lieu ra log

## Mock API

Mock webservice duoc mo tren localhost va tra ve JSON co dang:

```json
{
  "user": 4231,
  "source": "mock-webservice",
  "seq": 1,
  "updatedAt": "2026-08-13T09:00:00"
}
```

### Dac diem mo phong

- `user` duoc sinh ngau nhien trong khoang `4000` den `4500`
- Cuu moi lan goi, `seq` tang dan
- Moi so request co the gap:
  - loi tam thoi `503`
  - tre response de kiem tra timeout

## Cac lop chinh

### `Bai1`

Lop main dieu phoi toan bo chuong trinh:

- Tao mock service
- Tao HTTP client
- Lap lich polling moi 2 giay
- Ap dung logic nen du lieu
- Thuc hien flush khi dung chuong trinh

### `JsonApiClient`

- Goi API noi bo
- Parse JSON bang Jackson
- Chuyen du lieu tra ve thanh `Reading`

### `MockStatisticsWebService`

- Mo HTTP server noi bo
- Tra ve JSON mock
- Co co che sinh loi de test

### `Reading`

- Lu trau mot lan do du lieu
- Co ham tinh phan tram bien dong so voi mau truoc do

## Vi du log

Gia tri `user` tang hon 2% se duoc ghi o muc `INFO`, con neu chua vuot nguong thi se giu lai va ghi `DEBUG` khi flush.

Vi du:

```text
2026-08-13T09:00:00 | level=INFO | reason=first | user=4123 | source=mock-webservice | seq=1
2026-08-13T09:00:02 | level=DEBUG | reason=flush | user=4130 | source=mock-webservice | seq=2
2026-08-13T09:00:16 | level=DEBUG | reason=flush | user=4128 | source=mock-webservice | seq=9
```

## Ghi chu

- Du an da duoc build thanh Maven project doc lap trong `F:\Bai_1`
- Cac file log se duoc ghi vao thu muc `logs/`
- `MockStatisticsWebService` chi la webservice gia lap de phuc vu bai toan nen du lieu
- Neu ban muon doi thoi gian chay, nguong % hoac tan suat poll, cac gia tri nay nam truc tiep trong `Bai1.java`

