# THIẾT KẾ GIẢI PHÁP & SƠ ĐỒ LUỒNG XỬ LÝ SỰ CỐ KHẨN CẤP

## 1. Giải Pháp Hệ Thống

Hệ thống **AI Logistics Incident Reporter** xử lý sự cố khẩn cấp theo quy trình tự động hóa khép kín với kiến trúc chịu lỗi (Fault Tolerance) và phân tách 2 pha:

- **Bóc tách ETL:** Tiếp nhận tin nhắn thô từ tài xế và trích xuất các thông tin cốt lõi (Mã đơn hàng, biển số xe, mức độ khẩn cấp, mô tả sự cố, thời gian).
- **Phase 1 (Lưu DB ban đầu):** Lưu bản ghi sự cố vào Database với trạng thái `PENDING` (nếu mức độ `HIGH`/`CRITICAL`) hoặc `NOT_REQUIRED` (nếu `LOW`/`MEDIUM`). Đảm bảo dữ liệu nghiệp vụ luôn được bảo toàn, không bị mất mát.
- **Check Urgency & Phát cảnh báo:** Nếu mức độ là `HIGH` hoặc `CRITICAL`, kích hoạt `ConsoleAlertService` (dùng SLF4J Logger) phát khung cảnh báo đỏ nổi bật.
- **Cô lập lỗi (Fault Isolation):** Quá trình phát cảnh báo được bao bọc bởi khối `try-catch`. Nếu tiến trình này gặp sự cố hoặc ngoại lệ, hệ thống không rollback dữ liệu DB, ghi log lỗi chi tiết và đánh dấu trạng thái `FAILED`.
- **Phase 2 (Cập nhật trạng thái):** Cập nhật `notificationStatus` (`SUCCESS` hoặc `FAILED`) vào Database để nhân viên kỹ thuật có thể tra cứu và xử lý thủ công.

---

## 2. Sơ Đồ Luồng Xử Lý Dữ Liệu (ASCII Flow Diagram)

```
===================================================================================================
                                      INCIDENT WORKFLOW DIAGRAM
===================================================================================================

  +-----------------------+
  |    Tin nhắn thô       |  (Báo cáo sự cố từ tài xế)
  +-----------+-----------+
              |
              v
  +-----------------------+
  |      ETL Service      |  (Bóc tách: Đơn hàng, Biển số, Mức độ, Mô tả, Thời gian)
  +-----------+-----------+
              |
              v
  +-----------------------+
  |    Save DB Phase 1    |  (Lưu sự cố vào DB: status = PENDING hoặc NOT_REQUIRED)
  +-----------+-----------+
              |
              v
       /-------------\
      / Check Urgency \
     <  HIGH/CRITICAL? >
      \               /
       \-------------/
              |
       +------+------+
       | YES         | NO (LOW / MEDIUM)
       v             v
  +-----------+  +----------------------------------+
  |  Trigger  |  | notificationStatus = NOT_REQUIRED|
  |   Alert   |  | Kết thúc workflow                |
  +-----+-----+  +----------------------------------+
        |
        v
  +-------------------------------------------------+
  |      [Khối Try - Catch Cô Lập Ngoại Lệ]         |
  |                                                 |
  |  +-------------------------------------------+  |
  |  |            ConsoleAlertService            |  |
  |  |     (Phát cảnh báo đỏ qua SLF4J Logger)   |  |
  |  +---------------------+---------------------+  |
  |                        |                        |
  |           +------------+------------+           |
  |           | (Thành công)            | (Lỗi)     |
  |           v                         v           |
  |  +------------------+     +------------------+  |
  |  | status = SUCCESS |     | - Catch Exception|  |
  |  |                  |     | - Log ERROR      |  |
  |  |                  |     | - status = FAILED|  |
  |  +--------+---------+     +--------+---------+  |
  +-----------|------------------------|------------+
              |                        |
              +------------+-----------+
                           |
                           v
              +-------------------------+
              | Update Status Phase 2   | (Cập nhật SUCCESS/FAILED vào DB)
              +-------------------------+
```
