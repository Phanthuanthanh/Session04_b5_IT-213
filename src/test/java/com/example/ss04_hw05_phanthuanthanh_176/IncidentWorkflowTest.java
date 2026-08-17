package com.example.ss04_hw05_phanthuanthanh_176;

import com.example.ss04_hw05_phanthuanthanh_176.model.IncidentReport;
import com.example.ss04_hw05_phanthuanthanh_176.model.NotificationStatus;
import com.example.ss04_hw05_phanthuanthanh_176.model.UrgencyLevel;
import com.example.ss04_hw05_phanthuanthanh_176.repository.IncidentRepository;
import com.example.ss04_hw05_phanthuanthanh_176.service.ConsoleAlertService;
import com.example.ss04_hw05_phanthuanthanh_176.service.IncidentETLService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class IncidentWorkflowTest {

    private IncidentRepository incidentRepository;
    private ConsoleAlertService consoleAlertService;
    private IncidentETLService incidentETLService;

    @BeforeEach
    void setUp() {
        incidentRepository = new IncidentRepository();
        consoleAlertService = new ConsoleAlertService();
        incidentETLService = new IncidentETLService(incidentRepository, consoleAlertService);
    }

    @Test
    @DisplayName("Case 1: Mức độ HIGH phát cảnh báo thành công, trạng thái DB cập nhật SUCCESS")
    void testAlertSuccessWorkflow() {
        String message = "Mã đơn: ORD-11223 | Biển số: 30F-999.88 | Mức độ: HIGH | Thời gian: 2026-08-17 20:00:00 | Mô tả: Bị hỏng phanh";

        IncidentReport result = incidentETLService.processIncident(message, false);

        assertNotNull(result);
        assertNotNull(result.getId());
        assertEquals("ORD-11223", result.getOrderCode());
        assertEquals("30F-999.88", result.getLicensePlate());
        assertEquals(UrgencyLevel.HIGH, result.getUrgencyLevel());
        assertEquals(NotificationStatus.SUCCESS, result.getNotificationStatus());
        assertNull(result.getFailureReason());

        // Kiểm tra trong DB
        Optional<IncidentReport> fromDb = incidentRepository.findById(result.getId());
        assertTrue(fromDb.isPresent());
        assertEquals(NotificationStatus.SUCCESS, fromDb.get().getNotificationStatus());
    }

    @Test
    @DisplayName("Case 2: Fault Tolerance - Mô phỏng lỗi cảnh báo, DB vẫn lưu thành công với status FAILED")
    void testAlertFailureFaultToleranceWorkflow() {
        String message = "Mã đơn: ORD-99887 | Biển số: 51E-123.45 | Mức độ: CRITICAL | Thời gian: 2026-08-17 20:15:00 | Mô tả: Cháy cabin xe";

        // Chạy với simulateAlertFailure = true
        IncidentReport result = incidentETLService.processIncident(message, true);

        // Khẳng định quy trình không bị crash, bản ghi được lưu với status FAILED
        assertNotNull(result);
        assertNotNull(result.getId());
        assertEquals("ORD-99887", result.getOrderCode());
        assertEquals(UrgencyLevel.CRITICAL, result.getUrgencyLevel());
        assertEquals(NotificationStatus.FAILED, result.getNotificationStatus());
        assertNotNull(result.getFailureReason());

        // Khẳng định dữ liệu sự cố trong DB KHÔNG bị mất mát
        Optional<IncidentReport> fromDb = incidentRepository.findById(result.getId());
        assertTrue(fromDb.isPresent());
        assertEquals("ORD-99887", fromDb.get().getOrderCode());
        assertEquals("51E-123.45", fromDb.get().getLicensePlate());
        assertEquals(NotificationStatus.FAILED, fromDb.get().getNotificationStatus());
        assertTrue(fromDb.get().getFailureReason().contains("Simulated Alert Device"));
    }

    @Test
    @DisplayName("Case 3: Mức độ LOW không yêu cầu cảnh báo, status là NOT_REQUIRED")
    void testLowUrgencyWorkflow() {
        String message = "Mã đơn: ORD-33445 | Biển số: 43A-678.90 | Mức độ: LOW | Thời gian: 2026-08-17 20:30:00 | Mô tả: Giao hàng chậm 5 phút";

        IncidentReport result = incidentETLService.processIncident(message, false);

        assertNotNull(result);
        assertEquals(UrgencyLevel.LOW, result.getUrgencyLevel());
        assertEquals(NotificationStatus.NOT_REQUIRED, result.getNotificationStatus());

        Optional<IncidentReport> fromDb = incidentRepository.findById(result.getId());
        assertTrue(fromDb.isPresent());
        assertEquals(NotificationStatus.NOT_REQUIRED, fromDb.get().getNotificationStatus());
    }
}
