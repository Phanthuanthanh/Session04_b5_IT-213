package com.example.ss04_hw05_phanthuanthanh_176.model;

/**
 * Định nghĩa trạng thái phát cảnh báo / thông báo của sự cố
 */
public enum NotificationStatus {
    /**
     * Không yêu cầu gửi cảnh báo khẩn (dành cho sự cố LOW hoặc MEDIUM)
     */
    NOT_REQUIRED,

    /**
     * Đang chờ phát cảnh báo (đã lưu DB Phase 1, chuẩn bị kích hoạt ConsoleAlertService)
     */
    PENDING,

    /**
     * Đã phát cảnh báo thành công ra Console Log
     */
    SUCCESS,

    /**
     * Phát cảnh báo thất bại do lỗi ngoại lệ / thiết bị bận (được cô lập và ghi nhận)
     */
    FAILED
}
