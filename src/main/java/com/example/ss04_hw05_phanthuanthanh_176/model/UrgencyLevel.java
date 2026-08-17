package com.example.ss04_hw05_phanthuanthanh_176.model;

/**
 * Định nghĩa các mức độ khẩn cấp của sự cố vận tải
 */
public enum UrgencyLevel {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL;

    public static UrgencyLevel fromString(String value) {
        if (value == null || value.trim().isEmpty()) {
            return MEDIUM;
        }
        try {
            return UrgencyLevel.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return MEDIUM;
        }
    }
}
