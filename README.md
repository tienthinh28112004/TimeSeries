# Bài 1 - Time Series

Dự án Time Series nén dữ liệu time-series lấy từ một mock webservice, áp dụng quy tắc chỉ ghi log khi có biến động lớn hơn `2%` so với mẫu đã ghi gần nhất, và vẫn đảm bảo dữ liệu được flush định kỳ nếu không có biến động lớn.

## Tổng quan

Ứng dụng được chia thành 2 thành phần chính:

- **Time-series compressor**: lập lịch lấy dữ liệu mới mỗi 2 giây một lần, so sánh với mẫu gần nhất đã ghi log, và quyết định ghi `INFO` hoặc `DEBUG`
- **Mock statistics webservice**: mô phỏng một API JSON nội bộ trả về trường `user` ngẫu nhiên trong khoảng `4000-4500`, có thêm lỗi tạm thời và độ trễ phản hồi để kiểm tra việc xử lý timeout và content error

## Tính năng

- Lấy dữ liệu định kỳ bằng `ScheduledExecutorService`
- Kiểm tra biến động so với mẫu đã ghi gần nhất
- Nếu `user` tăng hoặc giảm hơn `2%` thì ghi log `INFO`
- Nếu chưa vượt ngưỡng thì tạm giữ dữ liệu và ghi `DEBUG` khi flush sau `12 giây`
- Nếu đã quá `12 giây` mà chưa có biến động lớn thì vẫn bắt buộc ghi log
- Xử lý lỗi API với mức `ERROR` khi timeout hoặc content error
- Mở webservice mock nội bộ bằng `HttpServer`
- Ghi log ra console và file
- Rolling log theo thời gian và dung lượng

## Công nghệ sử dụng

| Thành phần | Thư viện / Công nghệ |
|---|---|
| Ngôn ngữ | Java 21 |
| Build | Maven |
| JSON | Jackson Databind 2.18.2 |
| Logging | SLF4J + Logback 1.5.16 |
| HTTP client | `java.net.http.HttpClient` |
| HTTP server mock | `com.sun.net.httpserver.HttpServer` |
| Đóng gói | `maven-assembly-plugin` (`jar-with-dependencies`) |

## Cấu trúc thư mục

    src/main/java/bai1/
        Bai1.java                         Điểm vào chương trình, điều phối luồng chính
        DaemonThreadFactory.java          Tạo thread daemon cho scheduler
        JsonApiClient.java                Gọi API JSON và parse payload
        MockStatisticsWebService.java     Mock API nội bộ trả về dữ liệu time-series
        Reading.java                      Model cho một lần đo/ghi nhận dữ liệu
        StatisticsPayload.java            DTO JSON trả về từ mock API
    src/main/resources/
        logback.xml                       Cấu hình log rolling ra file và console

## Cấu hình log

File `src/main/resources/logback.xml` đã cấu hình:

- Console appender
- Rolling file appender
- Mỗi file log tối đa `1MB`
- Tổng dung lượng tối đa của thư mục log `20MB`
- Lưu log tối đa `1 ngày`

## Build và chạy

### Yêu cầu

- Java 21
- Maven 3

### Build project

    mvn clean package

Sau khi build xong, file JAR có thể chạy sẽ nằm trong `target/` với tên:

    bai1-1.0.0-jar-with-dependencies.jar

### Chạy chương trình

    java -jar target/bai1-1.0.0-jar-with-dependencies.jar

Chương trình sẽ:

- Mở mock webservice nội bộ
- Gọi API mỗi 2 giây
- Quản lý log theo ngưỡng `2%`
- Tự động đóng lại sau 1 phút theo cấu hình mặc định trong `main`

## Luật nén dữ liệu

Chương trình sử dụng quy tắc:

1. Lấy mẫu mới.
2. So sánh `user` hiện tại với mẫu đã ghi gần nhất.
3. Nếu biến động lớn hơn `2%` thì ghi ngay log `INFO`.
4. Nếu chưa vượt ngưỡng thì tạm giữ mẫu.
5. Nếu quá `12 giây` mà vẫn không có biến động lớn thì ghi mẫu gần nhất ở mức `DEBUG`.
6. Sau khi flush, mẫu vừa ghi trở thành mẫu dùng để so sánh cho các lần tiếp theo.
7. Nếu quá giới hạn thời gian thì vẫn phải flush dữ liệu ra log.

## Mock API

Mock webservice được mở trên localhost và trả về JSON có dạng:

    {
      "user": 4231,
      "source": "mock-webservice",
      "seq": 1,
      "updatedAt": "2026-08-13T09:00:00"
    }

### Đặc điểm mô phỏng

- `user` được sinh ngẫu nhiên trong khoảng `4000` đến `4500`
- Sau mỗi lần gọi, `seq` tăng dần
- Một số request có thể gặp:
  - Lỗi tạm thời `503`
  - Độ trễ phản hồi để kiểm tra timeout
  - Nội dung phản hồi không hợp lệ để kiểm tra content error

## Các lớp chính

### `Bai1`

Lớp `main` điều phối toàn bộ chương trình:

- Tạo mock service
- Tạo HTTP client
- Lập lịch polling mỗi 2 giây
- Áp dụng logic nén dữ liệu
- Thực hiện flush khi chương trình dừng

### `DaemonThreadFactory`

- Tạo các thread daemon cho scheduler
- Đảm bảo các thread nền không ngăn chương trình kết thúc

### `JsonApiClient`

- Gọi API nội bộ
- Xử lý HTTP response
- Kiểm tra timeout và lỗi HTTP
- Parse JSON bằng Jackson
- Chuyển dữ liệu trả về thành `Reading`

### `MockStatisticsWebService`

- Mở HTTP server nội bộ
- Trả về JSON mock
- Sinh giá trị `user` ngẫu nhiên
- Tăng `seq` sau mỗi request
- Mô phỏng lỗi `503`
- Mô phỏng độ trễ phản hồi

### `Reading`

- Lưu trữ một lần đo dữ liệu
- Lưu giá trị `user`
- Lưu `source`, `seq` và thời gian cập nhật
- Có logic tính phần trăm biến động so với mẫu trước đó

### `StatisticsPayload`

- DTO dùng để ánh xạ dữ liệu JSON từ mock API
- Chứa các trường:
  - `user`
  - `source`
  - `seq`
  - `updatedAt`

## Xử lý lỗi

Trong quá trình polling, nếu API gặp lỗi:

- Timeout sẽ được ghi log ở mức `ERROR`
- HTTP `503` hoặc các mã lỗi khác sẽ được ghi log ở mức `ERROR`
- JSON không đúng định dạng sẽ được xử lý như content error
- Lỗi của một lần polling không làm dừng scheduler
- Các lần polling tiếp theo vẫn tiếp tục được thực hiện

## Ví dụ log

Khi giá trị `user` tăng hoặc giảm hơn `2%`, dữ liệu sẽ được ghi ở mức `INFO`.

Nếu giá trị chưa vượt ngưỡng, dữ liệu sẽ được giữ lại và ghi ở mức `DEBUG` khi đến thời điểm flush.

    2026-08-13T09:00:00 | level=INFO  | reason=first | user=4123 | source=mock-webservice | seq=1
    2026-08-13T09:00:02 | level=DEBUG | reason=flush | user=4130 | source=mock-webservice | seq=2
    2026-08-13T09:00:16 | level=DEBUG | reason=flush | user=4128 | source=mock-webservice | seq=9

## Quy trình hoạt động

    Mock Statistics Service
              |
              | HTTP JSON
              v
        JsonApiClient
              |
              v
           Reading
              |
              v
      So sánh biến động user
              |
        +-----+-----+
        |           |
      > 2%         <= 2%
        |           |
        v           v
    Ghi INFO    Giữ dữ liệu
                    |
              Sau 12 giây
                    |
                    v
                Ghi DEBUG

## Chu kỳ xử lý

Mỗi `2 giây`, scheduler thực hiện:

    Lấy dữ liệu
        ↓
    Kiểm tra response
        ↓
    Parse JSON
        ↓
    Tạo Reading
        ↓
    So sánh với mẫu gần nhất đã ghi
        ↓
    Biến động > 2%?
        ↓
      Có ---------------- Không
      ↓                     ↓
    Ghi INFO            Giữ mẫu lại
                            ↓
                     Đã quá 12 giây?
                            ↓
                          Có
                            ↓
                       Ghi DEBUG

## Ghi chú

- Chu kỳ polling mặc định là `2 giây`
- Ngưỡng biến động là `2%`
- Thời gian flush tối đa là `12 giây`
- Mock service chạy nội bộ bằng `HttpServer`
- HTTP client sử dụng `java.net.http.HttpClient`
- JSON được xử lý bằng Jackson
- Logging sử dụng SLF4J và Logback
- Log được ghi đồng thời ra console và file
- File log được rolling theo dung lượng và thời gian
- Scheduler sử dụng daemon thread
- Chương trình có thể tự động dừng sau khoảng thời gian được cấu hình trong `main`

## Checklist nhanh

1. Mock webservice trả về dữ liệu time-series
2. Polling dữ liệu mỗi `2 giây`
3. So sánh biến động theo ngưỡng `2%`
4. Ghi `INFO` khi biến động lớn hơn `2%`
5. Ghi `DEBUG` khi flush dữ liệu không vượt ngưỡng
6. Flush bắt buộc sau `12 giây`
7. Xử lý timeout
8. Xử lý HTTP error
9. Xử lý content error
10. Ghi log ra console
11. Ghi log ra file
12. Rolling log theo dung lượng
13. Rolling log theo thời gian
14. Đóng gói JAR kèm đầy đủ thư viện
