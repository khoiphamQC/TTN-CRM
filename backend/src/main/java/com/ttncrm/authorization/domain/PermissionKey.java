package com.ttncrm.authorization.domain;

import com.ttncrm.tenancy.domain.Role;
import java.util.EnumSet;
import java.util.Set;

public enum PermissionKey {
    MEMBERS_MANAGE("Quản trị", "Quản lý thành viên & lời mời", EnumSet.of(Role.ORG_ADMIN)),
    RBAC_MANAGE("Quản trị", "Tùy chỉnh ma trận phân quyền", EnumSet.of(Role.ORG_ADMIN)),
    PIPELINE_MANAGE("Sales", "Thêm, sửa, sắp xếp & xóa Pipeline Stages", EnumSet.of(Role.ORG_ADMIN, Role.SALES_MANAGER)),
    CRM_WRITE("CRM", "Tạo & chỉnh sửa Lead, Account, Contact, Opportunity", EnumSet.of(Role.ORG_ADMIN, Role.SALES_MANAGER, Role.SALES_REP)),
    BRIEF_WRITE("Outsourcing", "Soạn & cập nhật Requirement Brief", EnumSet.of(Role.ORG_ADMIN, Role.SALES_MANAGER, Role.SALES_REP, Role.PRESALES)),
    ESTIMATION_WRITE("Outsourcing", "Lập & chỉnh sửa Resource Estimation", EnumSet.of(Role.ORG_ADMIN, Role.SALES_MANAGER, Role.PRESALES)),
    QUOTATION_APPROVE("Commercial", "Phê duyệt báo giá (Quotation)", EnumSet.of(Role.ORG_ADMIN, Role.SALES_MANAGER)),
    CONTRACT_MANAGE("Commercial", "Tạo & cập nhật Contract, Payment Milestones", EnumSet.of(Role.ORG_ADMIN, Role.SALES_MANAGER)),
    HANDOVER_MANAGE("Delivery", "Xử lý bàn giao Delivery Handover", EnumSet.of(Role.ORG_ADMIN, Role.SALES_MANAGER, Role.DELIVERY)),
    CUSTOMER_SUCCESS_WRITE("Customer Success", "Cập nhật Health Score & Renewal Status", EnumSet.of(Role.ORG_ADMIN, Role.SALES_MANAGER, Role.SALES_REP, Role.DELIVERY)),
    AUTOMATION_MANAGE("Automation", "Cấu hình Custom Fields, Workflows & Webhooks", EnumSet.of(Role.ORG_ADMIN, Role.SALES_MANAGER)),
    ANALYTICS_VIEW("Reporting", "Xem phân tích nâng cao & dự báo doanh thu", EnumSet.of(Role.ORG_ADMIN, Role.SALES_MANAGER, Role.DELIVERY));

    private final String category;
    private final String description;
    private final Set<Role> defaultRoles;

    PermissionKey(String category, String description, Set<Role> defaultRoles) {
        this.category = category;
        this.description = description;
        this.defaultRoles = Set.copyOf(defaultRoles);
    }

    public String category() {
        return category;
    }

    public String description() {
        return description;
    }

    public boolean isDefaultAllowed(Role role) {
        return role == Role.ORG_ADMIN || defaultRoles.contains(role);
    }

    public static PermissionKey fromCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        try {
            return PermissionKey.valueOf(code.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
