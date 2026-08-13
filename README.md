# Bài 1 - Time-Series Compression

Bài này đã được đóng gói lại thành Maven project độc lập trong `F:\Bai_1`.

## Build
```bash
mvn clean package
```

## Run
```bash
java -jar target/bai1-1.0.0-jar-with-dependencies.jar
```

## Ghi chú
- `MockStatisticsWebService` chạy nội bộ bằng `HttpServer`.
- Dữ liệu `user` thay đổi theo từng lần gọi để mô phỏng time-series.
