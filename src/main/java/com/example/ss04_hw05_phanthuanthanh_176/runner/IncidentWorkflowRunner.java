package com.example.ss04_hw05_phanthuanthanh_176.runner;

import com.example.ss04_hw05_phanthuanthanh_176.model.IncidentReport;
import com.example.ss04_hw05_phanthuanthanh_176.repository.IncidentRepository;
import com.example.ss04_hw05_phanthuanthanh_176.service.IncidentETLService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Runner tự động thực thi và minh chứng 2 trường hợp xử lý sự cố trong Console Log
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IncidentWorkflowRunner implements CommandLineRunner {

    private final IncidentETLService incidentETLService;
    private final IncidentRepository incidentRepository;

    @Override
    public void run(String... args) {
        log.info("\n==========================================================================================");
        log.info("🚀 BẮT ĐẦU CHƯƠNG TRÌNH MINH CHỨNG WORKFLOW SỰ CỐ KHẨN CẤP (AI LOGISTICS INCIDENT REPORTER)");
        log.info("==========================================================================================\n");

        // -------------------------------------------------------------------------------------------------
        // TRƯỜNG HỢP 1: PHÁT CẢNH BÁO THÀNH CÔNG (SUCCESS CASE)
        // -------------------------------------------------------------------------------------------------
        log.info(">>> [KỊCH BẢN 1] TIẾP NHẬN BÁO CÁO KHẨN CẤP (HIGH) -> PHÁT CẢNH BÁO THÀNH CÔNG");
        String messageCase1 = "Mã đơn: ORD-58192 | Biển số: 29C-888.66 | Mức độ: HIGH | Thời gian: 2026-08-17 21:05:00 | Mô tả: Xe bị nổ lốp trên cao tốc Pháp Vân, nguy cơ trễ hàng 3 giờ";
        
        IncidentReport result1 = incidentETLService.processIncident(messageCase1, false);

        // -------------------------------------------------------------------------------------------------
        // TRƯỜNG HỢP 2: PHÁT CẢNH BÁO THẤT BẠI NHƯNG DỮ LIỆU VẪN ĐƯỢC BẢO TOÀN (FAULT TOLERANCE FAILED CASE)
        // -------------------------------------------------------------------------------------------------
        log.info(">>> [KỊCH BẢN 2] TIẾP NHẬN BÁO CÁO ĐẶC BIỆT NGUY HIỂM (CRITICAL) -> MÔ PHỎNG LỖI CẢNH BÁO (FAULT ISOLATION)");
        String messageCase2 = "Mã đơn: ORD-99201 | Biển số: 51D-777.99 | Mức độ: CRITICAL | Thời gian: 2026-08-17 21:10:00 | Mô tả: Xe va chạm liên hoàn tại hầm Hải Vân, thùng xe bốc khói";
        
        IncidentReport result2 = incidentETLService.processIncident(messageCase2, true);

        // -------------------------------------------------------------------------------------------------
        // TRƯỜNG HỢP 3: BÁO CÁO SỰ CỐ THÔNG THƯỜNG (NOT REQUIRED CASE)
        // -------------------------------------------------------------------------------------------------
        log.info(">>> [KỊCH BẢN 3] TIẾP NHẬN BÁO CÁO THÔNG THƯỜNG (LOW) -> KHÔNG CẦN CẢNH BÁO ĐỎ");
        String messageCase3 = "Mã đơn: ORD-10245 | Biển số: 43B-123.45 | Mức độ: LOW | Thời gian: 2026-08-17 21:12:00 | Mô tả: Trời mưa nhỏ, tài xế giảm tốc độ, dự kiến trễ 10 phút";
        
        IncidentReport result3 = incidentETLService.processIncident(messageCase3, false);

        // -------------------------------------------------------------------------------------------------
        // KIỂM TRA TRẠNG THÁI CUỐI CÙNG TRONG DATABASE
        // -------------------------------------------------------------------------------------------------
        log.info("\n==========================================================================================");
        log.info("📊 TỔNG HỢP DỮ LIỆU SỰ CỐ TRONG DATABASE SAU KHI XỬ LÝ TOÀN BỘ WORKFLOW:");
        log.info("==========================================================================================");
        
        List<IncidentReport> allIncidents = incidentRepository.findAll();
        for (IncidentReport incident : allIncidents) {
            log.info("-> ID: [{}] | Đơn: [{}] | Biển số: [{}] | Mức độ: [{}] | Status: [{}] | Lý do lỗi: [{}]",
                    incident.getId(),
                    incident.getOrderCode(),
                    incident.getLicensePlate(),
                    incident.getUrgencyLevel(),
                    incident.getNotificationStatus(),
                    incident.getFailureReason() != null ? incident.getFailureReason() : "None");
        }
        log.info("==========================================================================================\n");
    }
}
