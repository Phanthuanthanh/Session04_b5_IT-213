package com.example.ss04_hw05_phanthuanthanh_176.service;

import com.example.ss04_hw05_phanthuanthanh_176.model.IncidentReport;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;

/**
 * Service phát Cảnh báo đỏ khẩn cấp ra Console Log sử dụng SLF4J Logger
 */
@Slf4j
@Service
public class ConsoleAlertService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ANSI Color Codes cho Console Output nổi bật
    private static final String ANSI_RESET = "\u001B[0m";
    private static final String ANSI_RED_BOLD = "\u001B[1;31m";
    private static final String ANSI_YELLOW_BOLD = "\u001B[1;33m";
    private static final String ANSI_WHITE_BOLD = "\u001B[1;37m";

    /**
     * Phát cảnh báo đỏ ra Console
     *
     * @param report          Thông tin sự cố cần cảnh báo
     * @param simulateFailure Có giả lập lỗi để kiểm thử Fault Tolerance hay không
     * @throws RuntimeException khi gặp sự cố phần cứng/kết nối hoặc giả lập lỗi
     */
    public void sendAlert(IncidentReport report, boolean simulateFailure) {
        if (report == null) {
            throw new IllegalArgumentException("IncidentReport cannot be null for alert dispatch");
        }

        // Mô phỏng sự cố ngoại lệ (thiết bị phát tín hiệu bận / lỗi I/O)
        if (simulateFailure) {
            log.error(">>> [ConsoleAlertService] GẶP SỰ CỐ: Kênh phát tín hiệu cảnh báo bị gián đoạn (Simulated Alert Device Failure / Timeout) cho Incident ID: {}", report.getId());
            throw new RuntimeException("Simulated Alert Device Hardware/Network Busy Failure for Incident ID: " + report.getId());
        }

        // Tạo khung thông báo khẩn cấp nổi bật
        String formattedTime = report.getIncidentTime() != null ? report.getIncidentTime().format(TIME_FORMATTER) : "N/A";

        String alertBox = "\n" +
                ANSI_RED_BOLD + "╔══════════════════════════════════════════════════════════════════════════════════════╗\n" +
                "║                         🚨🚨🚨 CẢNH BÁO ĐỎ KHẨN CẤP 🚨🚨🚨                           ║\n" +
                "║                        HỆ THỐNG ĐIỀU HÀNH TỔNG KHO LOGISTICS                         ║\n" +
                "╠══════════════════════════════════════════════════════════════════════════════════════╣\n" +
                ANSI_WHITE_BOLD +
                String.format("║  MÃ SỰ CỐ (ID)    : %-64s ║\n", report.getId()) +
                String.format("║  MÃ ĐƠN HÀNG      : %-64s ║\n", report.getOrderCode() != null ? report.getOrderCode() : "N/A") +
                String.format("║  BIỂN SỐ XE       : %-64s ║\n", report.getLicensePlate() != null ? report.getLicensePlate() : "N/A") +
                ANSI_YELLOW_BOLD +
                String.format("║  MỨC ĐỘ KHẨN CẤP  : %-64s ║\n", report.getUrgencyLevel() != null ? report.getUrgencyLevel().name() : "N/A") +
                ANSI_WHITE_BOLD +
                String.format("║  THỜI GIAN SỰ CỐ  : %-64s ║\n", formattedTime) +
                String.format("║  MÔ TẢ SỰ CỐ      : %-64s ║\n", report.getDescription() != null ? report.getDescription() : "N/A") +
                ANSI_RED_BOLD +
                "╠══════════════════════════════════════════════════════════════════════════════════════╣\n" +
                "║  HÀNH ĐỘNG YÊU CẦU: NHÂN VIÊN ĐIỀU PHỐI LIÊN HỆ ĐỘI CỨU HỘ VÀ TÀI XẾ NGAY LẬP TỨC!    ║\n" +
                "╚══════════════════════════════════════════════════════════════════════════════════════╝" +
                ANSI_RESET;

        // Ghi log cảnh báo bằng SLF4J
        log.warn(alertBox);
        log.info(">>> [ConsoleAlertService] Đã phát Cảnh báo đỏ thành công cho sự cố ID: {}, Đơn hàng: {}", report.getId(), report.getOrderCode());
    }

    /**
     * Quá tải phương thức phát cảnh báo mặc định (không giả lập lỗi)
     */
    public void sendAlert(IncidentReport report) {
        sendAlert(report, false);
    }
}
