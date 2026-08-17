package com.example.ss04_hw05_phanthuanthanh_176.repository;

import com.example.ss04_hw05_phanthuanthanh_176.model.IncidentReport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Repository quản lý lưu trữ và truy vấn IncidentReport trong cơ sở dữ liệu
 */
@Repository
public class IncidentRepository {

    private final Map<Long, IncidentReport> database = new ConcurrentHashMap<>();
    private final AtomicLong idGenerator = new AtomicLong(1000);

    /**
     * Lưu bản ghi sự cố (Hỗ trợ cả Insert Phase 1 và Update Phase 2)
     */
    public IncidentReport save(IncidentReport report) {
        if (report == null) {
            throw new IllegalArgumentException("IncidentReport cannot be null");
        }

        LocalDateTime now = LocalDateTime.now();
        if (report.getId() == null) {
            // Phase 1: Tạo mới bản ghi
            long newId = idGenerator.incrementAndGet();
            report.setId(newId);
            report.setCreatedAt(now);
            report.setUpdatedAt(now);
        } else {
            // Phase 2: Cập nhật bản ghi hiện tại
            report.setUpdatedAt(now);
        }

        database.put(report.getId(), cloneReport(report));
        return cloneReport(report);
    }

    /**
     * Tìm kiếm sự cố theo ID
     */
    public Optional<IncidentReport> findById(Long id) {
        if (id == null) return Optional.empty();
        IncidentReport report = database.get(id);
        return Optional.ofNullable(report != null ? cloneReport(report) : null);
    }

    /**
     * Lấy toàn bộ danh sách sự cố đã lưu trong DB
     */
    public List<IncidentReport> findAll() {
        List<IncidentReport> list = new ArrayList<>();
        for (IncidentReport report : database.values()) {
            list.add(cloneReport(report));
        }
        return list;
    }

    /**
     * Đếm số lượng bản ghi
     */
    public long count() {
        return database.size();
    }

    /**
     * Xóa toàn bộ DB (phục vụ test)
     */
    public void deleteAll() {
        database.clear();
    }

    private IncidentReport cloneReport(IncidentReport src) {
        return IncidentReport.builder()
                .id(src.getId())
                .orderCode(src.getOrderCode())
                .licensePlate(src.getLicensePlate())
                .urgencyLevel(src.getUrgencyLevel())
                .description(src.getDescription())
                .incidentTime(src.getIncidentTime())
                .notificationStatus(src.getNotificationStatus())
                .failureReason(src.getFailureReason())
                .createdAt(src.getCreatedAt())
                .updatedAt(src.getUpdatedAt())
                .build();
    }
}
