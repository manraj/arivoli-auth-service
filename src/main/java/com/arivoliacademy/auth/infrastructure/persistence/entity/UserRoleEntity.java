package com.arivoliacademy.auth.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "user_roles")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserRoleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "role_id", nullable = false)
    private Long roleId;

    /** Empty string means platform / unscoped (stored for unique constraint portability). */
    @Column(name = "tenant_id", nullable = false, length = 36)
    @Builder.Default
    private String tenantId = "";

    /** Empty string means no organization scope. */
    @Column(name = "organization_id", nullable = false, length = 36)
    @Builder.Default
    private String organizationId = "";

    /** Empty string means no organization-unit scope. */
    @Column(name = "organization_unit_id", nullable = false, length = 36)
    @Builder.Default
    private String organizationUnitId = "";

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        normalizeScopeKeys();
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    @PreUpdate
    void onUpdate() {
        normalizeScopeKeys();
        updatedAt = Instant.now();
    }

    private void normalizeScopeKeys() {
        if (tenantId == null) {
            tenantId = "";
        }
        if (organizationId == null) {
            organizationId = "";
        }
        if (organizationUnitId == null) {
            organizationUnitId = "";
        }
    }

    public String scopedTenantId() {
        return tenantId == null || tenantId.isBlank() ? null : tenantId;
    }

    public String scopedOrganizationId() {
        return organizationId == null || organizationId.isBlank() ? null : organizationId;
    }

    public String scopedOrganizationUnitId() {
        return organizationUnitId == null || organizationUnitId.isBlank() ? null : organizationUnitId;
    }
}
