package com.bosskin.dto.warehouse;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/** DTO của kho, loại kho và người được gán kho — dạng JSON theo docs/thiet-ke/warehouse-api.md. */
public final class WarehouseDTO {
    private WarehouseDTO() {}

    @Getter @Setter
    public static class Response {
        private Long id;
        private String code;
        private String name;
        private String address;
        private Long typeId;
        private String typeName;
        private String note;
        private boolean active;
        private long memberCount;
    }

    @Getter @Setter
    public static class Upsert {
        private String code;
        private String name;
        private String address;
        private Long typeId;
        private String note;
        /** Không gửi → giữ nguyên khi sửa, bật khi tạo. */
        private Boolean active;
    }

    @Getter @Setter
    public static class ActiveRequest {
        private boolean active;
    }

    @Getter @Setter
    public static class Member {
        private Long userId;
        private String name;
        private String email;
    }

    @Getter @Setter
    public static class MembersRequest {
        private List<Long> userIds = new ArrayList<>();
    }

    @Getter @Setter
    public static class UserOption {
        private Long id;
        private String name;
        private String email;
    }

    @Getter @Setter
    public static class TypeResponse {
        private Long id;
        private String code;
        private String name;
        private boolean active;
    }

    @Getter @Setter
    public static class TypeUpsert {
        private String code;
        private String name;
        private Boolean active;
    }
}
