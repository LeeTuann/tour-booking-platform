package com.booking.tourbookingplatform.exception;

import lombok.Getter;

@Getter
public enum ErrorCode {
    SEATS_NOT_AVAILABLE(400, "Không đủ chỗ trống"),
    SCHEDULE_NOT_FOUND(404, "Không tìm thấy lịch trình"),
    USER_NOT_FOUND(404, "Không tìm thấy người dùng"),
    TOUR_NOT_FOUND(404, "Không tìm thấy tour"),
    BOOKING_NOT_FOUND(404, "Không tìm thấy đơn đặt tour"),
    BOOKING_ACCESS_DENIED(403, "Bạn không có quyền truy cập đơn đặt tour này"),
    BOOKING_INVALID_STATUS(400, "Trạng thái đơn đặt tour không hợp lệ để thanh toán"),
    BOOKING_EXPIRED(400, "Đơn đặt tour đã hết hạn thanh toán"),
    PAYMENT_NOT_FOUND(404, "Không tìm thấy giao dịch thanh toán"),
    INVALID_PAYMENT_SIGNATURE(400, "Chữ ký thanh toán không hợp lệ");

    private final int status;
    private final String message;

    ErrorCode(int status, String message) {
        this.status = status;
        this.message = message;
    }
}
