package com.bosskin.service.connector;

/**
 * Lỗi kết nối với máy / nguồn chấm công. {@code code} là mã ngắn (không phải {@code error.*}): {@code http_401}, {@code timeout}, {@code connect},
 * {@code blocked_address}, {@code login_*}, {@code protocol}, {@code auth}… — lưu ở {@code pull_last_error} và hiện qua nhãn của app.
 * Không có ngăn xếp (chỉ là kết quả thất bại dự kiến, không phải lỗi hệ thống).
 */
public class ConnectorException extends RuntimeException {
    private final String code;

    public ConnectorException(String code) {
        super(code, null, false, false);
        this.code = code;
    }

    public ConnectorException(String code, Throwable cause) {
        super(code, cause, false, false);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
