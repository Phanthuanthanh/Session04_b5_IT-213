package com.example.ss04_hw05_phanthuanthanh_176.service;

import com.example.ss04_hw05_phanthuanthanh_176.model.IncidentReport;
import com.example.ss04_hw05_phanthuanthanh_176.model.NotificationStatus;
import com.example.ss04_hw05_phanthuanthanh_176.model.UrgencyLevel;
import com.example.ss04_hw05_phanthuanthanh_176.repository.IncidentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Service thực hiện toàn bộ quy trình ETL bóc tách dữ liệu sự cố và điều phối workflow cảnh báo
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IncidentETLService {

    private final IncidentRepository incidentRepository;
    private final ConsoleAlertService consoleAlertService;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // Regex patterns bóc tách thông tin từ tin nhắn thô
    private static final Pattern ORDER_PATTERN = Pattern.compile("(?i)(?:đơn|order|mã đơn|order_code)[:\\s]+([A-Z0-9\\-]+)");
    private static final Pattern PLATE_PATTERN = Pattern.compile("(?i)(?:xe|biển số|plate|license)[:\\s]+([0-9]{2}[A-Z]{1,2}[-\\s]?[0-9]{3,5}(?:\\.[0-9]{2})?)");
    private static final Pattern URGENCY_PATTERN = Pattern.compile("(?i)(?:mức độ|urgency|level|khẩn cấp)[:\\s]+(LOW|MEDIUM|HIGH|CRITICAL)");
    private static final Pattern TIME_PATTERN = Pattern.compile("(?i)(?:thời gian|time)[:\\s]+(\\d{4}-\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2})");
    private static final Pattern DESC_PATTERN = Pattern.compile("(?i)(?:mô tả|nội dung|desc|description)[:\\s]+([^|;\\n]+)");

    /**
     * Quy trình xử lý toàn diện (End-to-End Workflow)
     *
     * @param rawMessage           Tin nhắn thô nhận được từ tài xế
     * @param simulateAlertFailure Có giả lập lỗi cảnh báo để kiểm thử cô lập lỗi hay không
     * @return IncidentReport Bản ghi sự cố sau khi đã lưu DB và cập nhật trạng thái
     */
    public IncidentReport processIncident(String rawMessage, boolean simulateAlertFailure) {
        log.info("================================================================================");
        log.info(">>> [ETL Service] BẮT ĐẦU TIẾP NHẬN TIN NHẮN THÔ: \"{}\"", rawMessage);

        // 1. EXTRACT & TRANSFORM (ETL)
        IncidentReport incident = extractIncident(rawMessage);
        log.info(">>> [ETL Service] Đã bóc tách dữ liệu: Đơn={}, Xe={}, Mức độ={}, Thời gian={}",
                incident.getOrderCode(), incident.getLicensePlate(), incident.getUrgencyLevel(), incident.getIncidentTime());

        // 2. PHASE 1: DATA PERSISTENCE (LƯU DB BAN ĐẦU ĐẢM BẢO AN TOÀN DỮ LIỆU)
        boolean isUrgent = incident.getUrgencyLevel() == UrgencyLevel.HIGH || incident.getUrgencyLevel() == UrgencyLevel.CRITICAL;
        incident.setNotificationStatus(isUrgent ? NotificationStatus.PENDING : NotificationStatus.NOT_REQUIRED);

        IncidentReport savedReport = incidentRepository.save(incident);
        log.info(">>> [PHASE 1 - Save DB Thành công] Đã lưu sự cố vào DB với ID: {}, Trạng thái ban đầu: {}",
                savedReport.getId(), savedReport.getNotificationStatus());

        // 3. CHECK URGENCY & TRIGGER CONSOLE ALERT
        if (isUrgent) {
            log.info(">>> [Urgency Check] Phát hiện sự cố mức độ {}, kích hoạt Console Alert...", savedReport.getUrgencyLevel());

            // 4. FAULT-ISOLATED EXECUTION (CÔ LẬP LỖI BẰNG KHỐI TRY-CATCH)
            try {
                // Gọi dịch vụ phát cảnh báo đỏ SLF4J
                consoleAlertService.sendAlert(savedReport, simulateAlertFailure);

                // Nếu gửi thành công -> đánh dấu SUCCESS
                savedReport.setNotificationStatus(NotificationStatus.SUCCESS);
                savedReport.setFailureReason(null);
                log.info(">>> [Alert Workflow] Phát cảnh báo thành công cho Incident ID: {}", savedReport.getId());

            } catch (Exception ex) {
                // Khi phát sinh lỗi trong quá trình phát cảnh báo:
                // CÔ LẬP LỖI - Không làm crash ứng dụng, không rollback dữ liệu Phase 1 đã lưu
                log.error(">>> [FAULT TOLERANCE CATCH] Ngoại lệ khi phát cảnh báo cho Incident ID: {}! Chi tiết lỗi: {}",
                        savedReport.getId(), ex.getMessage(), ex);

                // Đánh dấu trạng thái FAILED và ghi nhận lý do lỗi
                savedReport.setNotificationStatus(NotificationStatus.FAILED);
                savedReport.setFailureReason("ALERT_DISPATCH_EXCEPTION: " + ex.getMessage());
                log.warn(">>> [Audit Status] Bản ghi ID {} đã được chuyển sang trạng thái FAILED để tra cứu thủ công.", savedReport.getId());
            }

            // 5. PHASE 2: CẬP NHẬT TRẠNG THÁI VÀO DATABASE
            savedReport = incidentRepository.save(savedReport);
            log.info(">>> [PHASE 2 - Update Status DB] Đã cập nhật trạng thái cuối cùng vào DB: ID={}, notificationStatus={}",
                    savedReport.getId(), savedReport.getNotificationStatus());

        } else {
            log.info(">>> [Urgency Check] Sự cố mức độ {} không yêu cầu phát cảnh báo đỏ khẩn cấp.", savedReport.getUrgencyLevel());
        }

        log.info(">>> [ETL Service] HOÀN TẤT QUY TRÌNH XỬ LÝ CHO SỰ CỐ ID: {}", savedReport.getId());
        log.info("================================================================================\n");

        return savedReport;
    }

    /**
     * Quá tải phương thức xử lý mặc định
     */
    public IncidentReport processIncident(String rawMessage) {
        return processIncident(rawMessage, false);
    }

    /**
     * Bóc tách các trường thông tin từ tin nhắn thô của tài xế
     */
    public IncidentReport extractIncident(String rawMessage) {
        if (rawMessage == null || rawMessage.trim().isEmpty()) {
            return IncidentReport.builder()
                    .orderCode("UNKNOWN")
                    .licensePlate("UNKNOWN")
                    .urgencyLevel(UrgencyLevel.MEDIUM)
                    .description("Empty message")
                    .incidentTime(LocalDateTime.now())
                    .build();
        }

        String orderCode = extractRegex(ORDER_PATTERN, rawMessage, "ORD-" + System.currentTimeMillis() % 100000);
        String licensePlate = extractRegex(PLATE_PATTERN, rawMessage, "29C-999.99");
        String urgencyStr = extractRegex(URGENCY_PATTERN, rawMessage, null);
        String timeStr = extractRegex(TIME_PATTERN, rawMessage, null);
        String description = extractRegex(DESC_PATTERN, rawMessage, null);

        // Fallback description nếu không theo format key-value
        if (description == null || description.trim().isEmpty()) {
            description = rawMessage.trim();
        }

        // Tự động suy luận mức độ khẩn cấp nếu tin nhắn chứa các từ khóa đặc biệt
        UrgencyLevel urgencyLevel;
        if (urgencyStr != null) {
            urgencyLevel = UrgencyLevel.fromString(urgencyStr);
        } else {
            String lower = rawMessage.toLowerCase();
            if (lower.contains("cháy") || lower.contains("tai nạn nghiêm trọng") || lower.contains("lật xe") || lower.contains("critical")) {
                urgencyLevel = UrgencyLevel.CRITICAL;
            } else if (lower.contains("hỏng phanh") || lower.contains("nổ lốp") || lower.contains("high") || lower.contains("khẩn")) {
                urgencyLevel = UrgencyLevel.HIGH;
            } else if (lower.contains("chậm giờ") || lower.contains("tắc đường") || lower.contains("medium")) {
                urgencyLevel = UrgencyLevel.MEDIUM;
            } else {
                urgencyLevel = UrgencyLevel.LOW;
            }
        }

        // Parse thời gian sự cố
        LocalDateTime incidentTime = LocalDateTime.now();
        if (timeStr != null) {
            try {
                incidentTime = LocalDateTime.parse(timeStr.trim(), FORMATTER);
            } catch (DateTimeParseException e) {
                log.warn("Không thể parse thời gian \"{}\", sử dụng thời gian hiện tại.", timeStr);
            }
        }

        return IncidentReport.builder()
                .orderCode(orderCode)
                .licensePlate(licensePlate)
                .urgencyLevel(urgencyLevel)
                .description(description)
                .incidentTime(incidentTime)
                .build();
    }

    private String extractRegex(Pattern pattern, String text, String defaultValue) {
        Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return defaultValue;
    }
}
