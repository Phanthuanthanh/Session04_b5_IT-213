package com.example.ss04_hw05_phanthuanthanh_176.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Entity lưu trữ thông tin báo cáo sự cố vận tải
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentReport {

    private Long id;

    /**
     * Mã đơn hàng vận chuyển (VD: ORD-98214)
     */
    private String orderCode;

    /**
     * Biển số xe vận tải (VD: 29C-123.45)
     */
    private String licensePlate;

    /**
     * Mức độ khẩn cấp (LOW, MEDIUM, HIGH, CRITICAL)
     */
    private UrgencyLevel urgencyLevel;

    /**
     * Mô tả chi tiết sự cố
     */
    private String description;

    /**
     * Thời gian xảy ra sự cố
     */
    private LocalDateTime incidentTime;

    /**
     * Trạng thái phát cảnh báo (NOT_REQUIRED, PENDING, SUCCESS, FAILED)
     */
    private NotificationStatus notificationStatus;

    /**
     * Chi tiết lỗi nếu phát thông báo thất bại
     */
    private String failureReason;

    /**
     * Thời điểm tạo bản ghi (Phase 1)
     */
    private LocalDateTime createdAt;

    /**
     * Thời điểm cập nhật bản ghi (Phase 2)
     */
    private LocalDateTime updatedAt;
}
