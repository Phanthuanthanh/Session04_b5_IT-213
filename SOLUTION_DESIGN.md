# BÁO CÁO THIẾT KẾ GIẢI PHÁP VÀ HIỆN THỰC HÓA WORKFLOW SỰ CỐ KHẨN CẤP
**Dự án:** AI Logistics Incident Reporter  
**Bài tập:** Bài 5 - Thiết kế và hiện thực hóa Workflow sự cố khẩn cấp (Console Alert & Fault Tolerance)  
**Họ và tên:** Phan Thuận Thành  
**Mã học viên / ID:** 176

---

## 1. TỔNG QUAN & BỐI CẢNH HỆ THỐNG

Hệ thống **AI Logistics Incident Reporter** thực hiện quy trình tự động hóa khép kín (End-to-End Workflow) nhằm tiếp nhận, bóc tách và phản ứng tức thì với các sự cố vận tải:

1. **Tiếp nhận & Bóc tách (ETL):** Nhận tin nhắn báo cáo từ tài xế, trích xuất: Mã đơn hàng, biển số xe, mức độ khẩn cấp, mô tả sự cố, thời gian xảy ra.
2. **Lưu trữ bảo toàn dữ liệu (Phase 1):** Lưu ngay thông tin sự cố vào Database với trạng thái `PENDING` (đối với sự cố khẩn) hoặc `NOT_REQUIRED` (đối với sự cố thông thường).
3. **Phát Cảnh báo đỏ khẩn cấp (ConsoleAlertService):** Nếu mức độ là `HIGH` hoặc `CRITICAL`, kích hoạt tiến trình phát Cảnh báo đỏ ra Console Log (dùng SLF4J Logger) định dạng khung thông báo nổi bật.
4. **Kiến trúc chịu lỗi & Cô lập lỗi (Fault Tolerance):** Quá trình phát cảnh báo được cô lập trong khối `try-catch`. Nếu xảy ra sự cố (thiết bị bận, mất kết nối, lỗi ngoại lệ mô phỏng), hệ thống **không làm gián đoạn luồng chính, không làm mất/rollback dữ liệu DB**, ghi log `ERROR` chi tiết và cập nhật trạng thái `notificationStatus = FAILED` trong DB (Phase 2).

---

## 2. SƠ ĐỒ LUỒNG XỬ LÝ DỮ LIỆU (ASCII FLOW DIAGRAM)

```
===================================================================================================
                       AI LOGISTICS INCIDENT REPORTER - WORKFLOW ARCHITECTURE
===================================================================================================

  +-----------------------+
  |  Raw Incident Message |  (Tin nhắn thô từ tài xế/hệ thống viễn thông)
  +-----------+-----------+
              |
              v
  +-----------------------------------------------------------------------------------------------+
  | [ETL Service] - Extraction & Transformation                                                   |
  |  - Extract: Order Code, License Plate, Urgency Level, Description, Incident Time              |
  |  - Validate & Parse Data Structure                                                            |
  +-----------------------------------------------+-----------------------------------------------+
                                                  |
                                                  v
  +-----------------------------------------------------------------------------------------------+
  | [PHASE 1: Data Persistence]                                                                   |
  |  - Khởi tạo IncidentReport Entity                                                             |
  |  - Thiết lập trạng thái ban đầu:                                                              |
  |      + Urgency in {HIGH, CRITICAL}   ==> notificationStatus = PENDING                         |
  |      + Urgency in {LOW, MEDIUM}      ==> notificationStatus = NOT_REQUIRED                    |
  |  - Save xuống Database (Đảm bảo an toàn dữ liệu nghiệp vụ)                                     |
  +-----------------------------------------------+-----------------------------------------------+
                                                  |
                                                  v
                                      /-----------------------\
                                     /    Check Urgency Level  \
                                    <     in {HIGH, CRITICAL}?  >
                                     \                         /
                                      \-----------------------/
                                                  |
                                 +----------------+----------------+
                                 | YES                             | NO (LOW / MEDIUM)
                                 v                                 v
  +-----------------------------------------------+  +--------------------------------------------+
  | [Trigger Console Alert]                       |  | [Bỏ qua cảnh báo]                          |
  |  - Chuẩn bị payload thông báo khẩn            |  |  - notificationStatus = NOT_REQUIRED       |
  |  - Gọi ConsoleAlertService                    |  |  - Kết thúc luồng xử lý ETL                |
  +-----------------------+-----------------------+  +--------------------------------------------+
                          |
                          v
  +-----------------------------------------------------------------------------------------------+
  | [Fault-Isolated Execution Block (Try - Catch Boundary)]                                       |
  |                                                                                               |
  |   +---------------------------------------------------------------------------------------+   |
  |   | [ConsoleAlertService] Phát cảnh báo đỏ SLF4J (Red Alert Box)                          |   |
  |   +-------------------------------------------+-------------------------------------------+   |
  |                                               |                                               |
  |                      +------------------------+------------------------+                      |
  |                      | (Thành công)                                    | (Gặp sự cố ngoại lệ) |
  |                      v                                                 v                      |
  |   +---------------------------------------+  +--------------------------------------------+   |
  |   | notificationStatus = SUCCESS          |  | - Bắt ngoại lệ (Catch Exception)           |   |
  |   | Ghi nhận log: Cảnh báo thành công     |  | - Ghi log ERROR chi tiết kèm StackTrace    |   |
  |   |                                       |  | - notificationStatus = FAILED              |   |
  |   +-------------------+-------------------+  +---------------------+----------------------+   |
  +-----------------------|--------------------------------------------|--------------------------+
                          |                                            |
                          +---------------------+----------------------+
                                                |
                                                v
  +-----------------------------------------------------------------------------------------------+
  | [PHASE 2: Update Notification Status]                                                         |
  |  - Cập nhật trường notificationStatus (SUCCESS hoặc FAILED) vào Database                      |
  |  - Bản ghi hoàn tất vòng đời xử lý, sẵn sàng cho việc tra cứu / xử lý thủ công nếu FAILED      |
  +-----------------------------------------------------------------------------------------------+
```

---

## 3. THUYẾT MINH THIẾT KẾ GIẢI PHÁP CHỊU LỖI (FAULT TOLERANCE)

### 3.1. Phân tách 2 pha (2-Phase Isolation Pattern)
- **Phase 1 (Data Persistence Guarantee):** Dữ liệu sự cố sau khi bóc tách được lưu vào Database ngay lập tức với trạng thái `PENDING` (hoặc `NOT_REQUIRED`). Điều này đảm bảo dữ liệu quan trọng của tài xế không bao giờ bị mất mát dù các dịch vụ thứ cấp xảy ra sự cố.
- **Phase 2 (Status Update & Audit):** Sau khi tiến trình cảnh báo thực hiện (thành công hoặc có lỗi ngoại lệ), hệ thống cập nhật trạng thái `notificationStatus` tương ứng (`SUCCESS` / `FAILED`) vào bản ghi sự cố đã tạo ở Phase 1.

### 3.2. Cô lập lỗi (Fault Isolation via Exception Handling)
- Tiến trình gọi `ConsoleAlertService` được bao bọc bởi khối `try-catch` riêng biệt.
- Khi ngoại lệ xảy ra (ví dụ thiết bị bận, mô phỏng lỗi phần cứng):
  - Khối `catch` bắt toàn bộ `Exception`.
  - Ghi log `ERROR` kèm chi tiết nguyên nhân và stack trace.
  - Cập nhật trạng thái `notificationStatus = FAILED` kèm lý do lỗi vào Database.
  - Luồng chính không bị sập (`Crash-proof`), đảm bảo hệ thống tiếp tục tiếp nhận các tin nhắn tiếp theo.

### 3.3. Bảng trạng thái thông báo (`NotificationStatus`)
| Trạng thái | Ý nghĩa | Điều kiện |
| :--- | :--- | :--- |
| `NOT_REQUIRED` | Không cần gửi cảnh báo | Mức độ `LOW` hoặc `MEDIUM` |
| `PENDING` | Chờ phát cảnh báo | Mức độ `HIGH` hoặc `CRITICAL`, vừa lưu Phase 1 |
| `SUCCESS` | Phát cảnh báo thành công | `ConsoleAlertService` chạy không lỗi |
| `FAILED` | Phát cảnh báo thất bại | `ConsoleAlertService` gặp ngoại lệ / lỗi |

---

## 4. DANH SÁCH MÃ NGUỒN JAVA ĐÃ TRIỂN KHAI

1. **Model & Enums:**
   - [UrgencyLevel.java](file:///c:/Users/pc/OneDrive/Documents/AI%20Integration%20in%20Action/Session04/SS04_HW05_PhanThuanThanh_176/src/main/java/com/example/ss04_hw05_phanthuanthanh_176/model/UrgencyLevel.java): `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`.
   - [NotificationStatus.java](file:///c:/Users/pc/OneDrive/Documents/AI%20Integration%20in%20Action/Session04/SS04_HW05_PhanThuanThanh_176/src/main/java/com/example/ss04_hw05_phanthuanthanh_176/model/NotificationStatus.java): `NOT_REQUIRED`, `PENDING`, `SUCCESS`, `FAILED`.
   - [IncidentReport.java](file:///c:/Users/pc/OneDrive/Documents/AI%20Integration%20in%20Action/Session04/SS04_HW05_PhanThuanThanh_176/src/main/java/com/example/ss04_hw05_phanthuanthanh_176/model/IncidentReport.java): Entity chứa thông tin sự cố, `notificationStatus`, `failureReason`, timestamp.
2. **Repository:**
   - [IncidentRepository.java](file:///c:/Users/pc/OneDrive/Documents/AI%20Integration%20in%20Action/Session04/SS04_HW05_PhanThuanThanh_176/src/main/java/com/example/ss04_hw05_phanthuanthanh_176/repository/IncidentRepository.java): Quản lý lưu trữ Database cho Phase 1 và Phase 2.
3. **Services:**
   - [ConsoleAlertService.java](file:///c:/Users/pc/OneDrive/Documents/AI%20Integration%20in%20Action/Session04/SS04_HW05_PhanThuanThanh_176/src/main/java/com/example/ss04_hw05_phanthuanthanh_176/service/ConsoleAlertService.java): Phát cảnh báo đỏ SLF4J (Red Alert Box) và hỗ trợ mô phỏng lỗi.
   - [IncidentETLService.java](file:///c:/Users/pc/OneDrive/Documents/AI%20Integration%20in%20Action/Session04/SS04_HW05_PhanThuanThanh_176/src/main/java/com/example/ss04_hw05_phanthuanthanh_176/service/IncidentETLService.java): Xử lý ETL, phân tách 2 pha và khối `try-catch` cô lập lỗi.
4. **Runner & Tests & Controller:**
   - [IncidentWorkflowRunner.java](file:///c:/Users/pc/OneDrive/Documents/AI%20Integration%20in%20Action/Session04/SS04_HW05_PhanThuanThanh_176/src/main/java/com/example/ss04_hw05_phanthuanthanh_176/runner/IncidentWorkflowRunner.java): Minh chứng chạy tự động các trường hợp trên Console.
   - [IncidentWorkflowTest.java](file:///c:/Users/pc/OneDrive/Documents/AI%20Integration%20in%20Action/Session04/SS04_HW05_PhanThuanThanh_176/src/test/java/com/example/ss04_hw05_phanthuanthanh_176/IncidentWorkflowTest.java): Bộ kiểm thử tự động JUnit 5.
   - [IncidentController.java](file:///c:/Users/pc/OneDrive/Documents/AI%20Integration%20in%20Action/Session04/SS04_HW05_PhanThuanThanh_176/src/main/java/com/example/ss04_hw05_phanthuanthanh_176/controller/IncidentController.java): REST API `/api/incidents`.

---

## 5. MINH CHỨNG CHẠY THỰC TẾ TRÊN CONSOLE LOG

### 5.1. Trường hợp 1: Phát cảnh báo thành công (`SUCCESS`)
- **Tin nhắn:** `"Mã đơn: ORD-58192 | Biển số: 29C-888.66 | Mức độ: HIGH | Thời gian: 2026-08-17 21:05:00 | Mô tả: Xe bị nổ lốp trên cao tốc Pháp Vân, nguy cơ trễ hàng 3 giờ"`
- **Log thực tế:**
```text
2026-08-17T21:22:08.114+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.runner.IncidentWorkflowRunner      : >>> [KỊCH BẢN 1] TIẾP NHẬN BÁO CÁO KHẨN CẤP (HIGH) -> PHÁT CẢNH BÁO THÀNH CÔNG
2026-08-17T21:22:08.114+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : ================================================================================
2026-08-17T21:22:08.114+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [ETL Service] BẮT ĐẦU TIẾP NHẬN TIN NHẮN THÔ: "Mã đơn: ORD-58192 | Biển số: 29C-888.66 | Mức độ: HIGH | Thời gian: 2026-08-17 21:05:00 | Mô tả: Xe bị nổ lốp trên cao tốc Pháp Vân, nguy cơ trễ hàng 3 giờ"
2026-08-17T21:22:08.117+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [ETL Service] Đã bóc tách dữ liệu: Đơn=ORD-58192, Xe=29C-888.66, Mức độ=HIGH, Thời gian=2026-08-17T21:05
2026-08-17T21:22:08.118+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [PHASE 1 - Save DB Thành công] Đã lưu sự cố vào DB với ID: 1001, Trạng thái ban đầu: PENDING
2026-08-17T21:22:08.118+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [Urgency Check] Phát hiện sự cố mức độ HIGH, kích hoạt Console Alert...
2026-08-17T21:22:08.118+07:00  WARN 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.ConsoleAlertService        : 
╔══════════════════════════════════════════════════════════════════════════════════════╗
║                         🚨🚨🚨 CẢNH BÁO ĐỎ KHẨN CẤP 🚨🚨🚨                           ║
║                        HỆ THỐNG ĐIỀU HÀNH TỔNG KHO LOGISTICS                         ║
╠══════════════════════════════════════════════════════════════════════════════════════╣
║  MÃ SỰ CỐ (ID)    : 1001                                                             ║
║  MÃ ĐƠN HÀNG      : ORD-58192                                                        ║
║  BIỂN SỐ XE       : 29C-888.66                                                       ║
║  MỨC ĐỘ KHẨN CẤP  : HIGH                                                             ║
║  THỜI GIAN SỰ CỐ  : 2026-08-17 21:05:00                                              ║
║  MÔ TẢ SỰ CỐ      : Xe bị nổ lốp trên cao tốc Pháp Vân, nguy cơ trễ hàng 3 giờ       ║
╠══════════════════════════════════════════════════════════════════════════════════════╣
║  HÀNH ĐỘNG YÊU CẦU: NHÂN VIÊN ĐIỀU PHỐI LIÊN HỆ ĐỘI CỨU HỘ VÀ TÀI XẾ NGAY LẬP TỨC!    ║
╚══════════════════════════════════════════════════════════════════════════════════════╝
2026-08-17T21:22:08.118+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.ConsoleAlertService        : >>> [ConsoleAlertService] Đã phát Cảnh báo đỏ thành công cho sự cố ID: 1001, Đơn hàng: ORD-58192
2026-08-17T21:22:08.119+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [Alert Workflow] Phát cảnh báo thành công cho Incident ID: 1001
2026-08-17T21:22:08.119+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [PHASE 2 - Update Status DB] Đã cập nhật trạng thái cuối cùng vào DB: ID=1001, notificationStatus=SUCCESS
2026-08-17T21:22:08.119+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [ETL Service] HOÀN TẤT QUY TRÌNH XỬ LÝ CHO SỰ CỐ ID: 1001
```

---

### 5.2. Trường hợp 2: Phát cảnh báo thất bại (Giả lập lỗi) nhưng dữ liệu vẫn lưu DB với trạng thái `FAILED`
- **Tin nhắn:** `"Mã đơn: ORD-99201 | Biển số: 51D-777.99 | Mức độ: CRITICAL | Thời gian: 2026-08-17 21:10:00 | Mô tả: Xe va chạm liên hoàn tại hầm Hải Vân, thùng xe bốc khói"`
- **Log thực tế:**
```text
2026-08-17T21:22:08.119+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.runner.IncidentWorkflowRunner      : >>> [KỊCH BẢN 2] TIẾP NHẬN BÁO CÁO ĐẶC BIỆT NGUY HIỂM (CRITICAL) -> MÔ PHỎNG LỖI CẢNH BÁO (FAULT ISOLATION)
2026-08-17T21:22:08.119+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : ================================================================================
2026-08-17T21:22:08.119+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [ETL Service] BẮT ĐẦU TIẾP NHẬN TIN NHẮN THÔ: "Mã đơn: ORD-99201 | Biển số: 51D-777.99 | Mức độ: CRITICAL | Thời gian: 2026-08-17 21:10:00 | Mô tả: Xe va chạm liên hoàn tại hầm Hải Vân, thùng xe bốc khói"
2026-08-17T21:22:08.119+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [ETL Service] Đã bóc tách dữ liệu: Đơn=ORD-99201, Xe=51D-777.99, Mức độ=CRITICAL, Thời gian=2026-08-17T21:10
2026-08-17T21:22:08.119+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [PHASE 1 - Save DB Thành công] Đã lưu sự cố vào DB với ID: 1002, Trạng thái ban đầu: PENDING
2026-08-17T21:22:08.120+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [Urgency Check] Phát hiện sự cố mức độ CRITICAL, kích hoạt Console Alert...
2026-08-17T21:22:08.120+07:00 ERROR 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.ConsoleAlertService        : >>> [ConsoleAlertService] GẶP SỰ CỐ: Kênh phát tín hiệu cảnh báo bị gián đoạn (Simulated Alert Device Failure / Timeout) cho Incident ID: 1002
2026-08-17T21:22:08.120+07:00 ERROR 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [FAULT TOLERANCE CATCH] Ngoại lệ khi phát cảnh báo cho Incident ID: 1002! Chi tiết lỗi: Simulated Alert Device Hardware/Network Busy Failure for Incident ID: 1002

java.lang.RuntimeException: Simulated Alert Device Hardware/Network Busy Failure for Incident ID: 1002
	at com.example.ss04_hw05_phanthuanthanh_176.service.ConsoleAlertService.sendAlert(ConsoleAlertService.java:39)
	at com.example.ss04_hw05_phanthuanthanh_176.service.IncidentETLService.processIncident(IncidentETLService.java:68)
    ...

2026-08-17T21:22:08.125+07:00  WARN 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [Audit Status] Bản ghi ID 1002 đã được chuyển sang trạng thái FAILED để tra cứu thủ công.
2026-08-17T21:22:08.125+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [PHASE 2 - Update Status DB] Đã cập nhật trạng thái cuối cùng vào DB: ID=1002, notificationStatus=FAILED
2026-08-17T21:22:08.125+07:00  INFO 24140 --- [SS04_HW05_PhanThuanThanh_176] [  restartedMain] c.e.s.service.IncidentETLService         : >>> [ETL Service] HOÀN TẤT QUY TRÌNH XỬ LÝ CHO SỰ CỐ ID: 1002
```

---

### 5.3. Bảng dữ liệu sự cố trong Database sau khi chạy toàn bộ Workflow
```text
==========================================================================================
📊 TỔNG HỢP DỮ LIỆU SỰ CỐ TRONG DATABASE SAU KHI XỬ LÝ TOÀN BỘ WORKFLOW:
==========================================================================================
-> ID: [1001] | Đơn: [ORD-58192] | Biển số: [29C-888.66] | Mức độ: [HIGH]     | Status: [SUCCESS]      | Lý do lỗi: [None]
-> ID: [1002] | Đơn: [ORD-99201] | Biển số: [51D-777.99] | Mức độ: [CRITICAL] | Status: [FAILED]       | Lý do lỗi: [ALERT_DISPATCH_EXCEPTION: Simulated Alert Device Hardware/Network Busy Failure for Incident ID: 1002]
-> ID: [1003] | Đơn: [ORD-10245] | Biển số: [43B-123.45] | Mức độ: [LOW]      | Status: [NOT_REQUIRED] | Lý do lỗi: [None]
==========================================================================================
```
