package com.arivoliacademy.auth.application;

import com.arivoliacademy.auth.api.dto.response.ScopeResponse;
import com.arivoliacademy.auth.api.dto.response.ScopedUserResponse;
import com.arivoliacademy.auth.api.dto.response.UserScopesResponse;
import com.arivoliacademy.auth.domain.AuthUserStatus;
import com.arivoliacademy.auth.domain.ScopeLevel;
import com.arivoliacademy.auth.infrastructure.persistence.entity.AuthUserEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.RoleEntity;
import com.arivoliacademy.auth.infrastructure.persistence.entity.UserRoleEntity;
import com.arivoliacademy.auth.infrastructure.persistence.repository.AuthUserRepository;
import com.arivoliacademy.auth.infrastructure.persistence.repository.RoleRepository;
import com.arivoliacademy.auth.infrastructure.persistence.repository.UserRoleRepository;
import com.arivoliacademy.maan.core.api.PageResponse;
import com.arivoliacademy.maan.core.exception.ResourceNotFoundException;
import com.arivoliacademy.maan.security.context.CurrentUserContext;
import com.arivoliacademy.maan.security.model.AuthenticatedUser;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Users as seen from the caller's active level (D-9): platform sees everyone, any narrower level sees users holding an
 * active role assignment at that level or below it.
 */
@Service
@RequiredArgsConstructor
public class ScopedUserService {

    static final int MAX_PAGE_SIZE = 100;

    private final AuthUserRepository authUserRepository;
    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;

    @Transactional(readOnly = true)
    public PageResponse<ScopedUserResponse> listUsers(
            String search,
            String roleCode,
            AuthUserStatus status,
            int page,
            int size
    ) {
        ActiveScope scope = callerScope();
        int pageNumber = Math.max(page, 0);
        int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);

        Long roleId = null;
        if (StringUtils.hasText(roleCode)) {
            Optional<RoleEntity> role = roleRepository.findByCode(roleCode.trim().toUpperCase(Locale.ROOT));
            if (role.isEmpty()) {
                return PageResponse.empty(pageNumber, pageSize);
            }
            roleId = role.get().getId();
        }

        Specification<AuthUserEntity> specification = Specification.where(hasStatus(status))
                .and(matchesSearch(search))
                .and(hasAssignmentInside(scope, roleId));
        Sort sort = Sort.by("displayName").ascending().and(Sort.by("id"));
        Page<AuthUserEntity> result = authUserRepository.findAll(specification, PageRequest.of(pageNumber, pageSize, sort));

        Map<String, List<UserScopesResponse.Assignment>> assignmentsByUser = assignmentsInside(scope, result.getContent());
        List<ScopedUserResponse> content = result.getContent().stream()
                .map(user -> toResponse(user, assignmentsByUser.getOrDefault(user.getId(), List.of())))
                .toList();
        return PageResponse.of(content, pageNumber, pageSize, result.getTotalElements());
    }

    /**
     * Finds one user by exact username or email so an admin can grant access to someone not yet at their level. Only
     * assignments inside the caller's level are included.
     */
    @Transactional(readOnly = true)
    public ScopedUserResponse lookupUser(String identifier) {
        String value = StringUtils.hasText(identifier) ? identifier.trim() : "";
        String normalized = value.contains("@") ? value.toLowerCase(Locale.ROOT) : value;
        AuthUserEntity user = authUserRepository.findByUsernameOrEmail(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("AuthUser", value));
        List<UserScopesResponse.Assignment> assignments =
                assignmentsInside(callerScope(), List.of(user)).getOrDefault(user.getId(), List.of());
        return toResponse(user, assignments);
    }

    /** One user with the assignments inside the caller's level. */
    @Transactional(readOnly = true)
    public ScopedUserResponse describeUser(String userId) {
        AuthUserEntity user = authUserRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("AuthUser", userId));
        List<UserScopesResponse.Assignment> assignments =
                assignmentsInside(callerScope(), List.of(user)).getOrDefault(user.getId(), List.of());
        return toResponse(user, assignments);
    }

    /**
     * The user's role assignments that lie inside the caller's level. Users with nothing there are reported as not
     * found so admins cannot probe users outside their level.
     */
    @Transactional(readOnly = true)
    public List<UserRoleEntity> visibleAssignments(String userId) {
        ActiveScope scope = callerScope();
        List<UserRoleEntity> assignments = userRoleRepository.findByUserId(userId);
        if (scope.level() == ScopeLevel.PLATFORM) {
            return assignments;
        }
        boolean visible = assignments.stream().anyMatch(assignment -> assignment.isActive() && isInside(scope, assignment));
        if (!visible) {
            throw new ResourceNotFoundException("AuthUser", userId);
        }
        return assignments.stream().filter(assignment -> isInside(scope, assignment)).toList();
    }

    private Map<String, List<UserScopesResponse.Assignment>> assignmentsInside(ActiveScope scope, List<AuthUserEntity> users) {
        if (users.isEmpty()) {
            return Map.of();
        }
        List<UserRoleEntity> assignments = userRoleRepository.findByUserIdInAndActiveTrue(
                        users.stream().map(AuthUserEntity::getId).toList())
                .stream()
                .filter(assignment -> isInside(scope, assignment))
                .sorted(Comparator.comparing(UserRoleEntity::getId))
                .toList();
        Map<Long, String> roleCodes = roleRepository.findAllById(
                        assignments.stream().map(UserRoleEntity::getRoleId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(RoleEntity::getId, RoleEntity::getCode));
        return assignments.stream().collect(Collectors.groupingBy(
                UserRoleEntity::getUserId,
                Collectors.mapping(assignment -> toAssignment(assignment, roleCodes), Collectors.toList())));
    }

    private static Specification<AuthUserEntity> hasStatus(AuthUserStatus status) {
        return status == null ? null : (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    private static Specification<AuthUserEntity> matchesSearch(String search) {
        if (!StringUtils.hasText(search)) {
            return null;
        }
        String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("username")), pattern),
                cb.like(cb.lower(root.get("email")), pattern),
                cb.like(cb.lower(root.get("displayName")), pattern));
    }

    private static Specification<AuthUserEntity> hasAssignmentInside(ActiveScope scope, Long roleId) {
        if (scope.level() == ScopeLevel.PLATFORM && roleId == null) {
            return null;
        }
        return (root, query, cb) -> {
            Subquery<Long> assignment = query.subquery(Long.class);
            Root<UserRoleEntity> userRole = assignment.from(UserRoleEntity.class);
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(userRole.get("userId"), root.get("id")));
            predicates.add(cb.isTrue(userRole.get("active")));
            if (roleId != null) {
                predicates.add(cb.equal(userRole.get("roleId"), roleId));
            }
            addScopeKey(predicates, cb, userRole, "tenantId", scope.tenantId());
            addScopeKey(predicates, cb, userRole, "organizationId", scope.organizationId());
            addScopeKey(predicates, cb, userRole, "organizationUnitId", scope.organizationUnitId());
            assignment.select(userRole.get("id")).where(predicates.toArray(Predicate[]::new));
            return cb.exists(assignment);
        };
    }

    private static void addScopeKey(
            List<Predicate> predicates,
            CriteriaBuilder cb,
            Root<UserRoleEntity> userRole,
            String attribute,
            String value
    ) {
        if (value != null) {
            predicates.add(cb.equal(userRole.get(attribute), value));
        }
    }

    private static boolean isInside(ActiveScope scope, UserRoleEntity assignment) {
        return scope.contains(scopeOf(assignment));
    }

    private static ActiveScope scopeOf(UserRoleEntity assignment) {
        return ActiveScope.of(
                assignment.scopedTenantId(),
                assignment.scopedOrganizationId(),
                assignment.scopedOrganizationUnitId());
    }

    private static ActiveScope callerScope() {
        AuthenticatedUser caller = CurrentUserContext.getRequiredUser();
        return ActiveScope.of(caller.tenantId(), caller.organizationId(), caller.organizationUnitId());
    }

    private static UserScopesResponse.Assignment toAssignment(UserRoleEntity assignment, Map<Long, String> roleCodes) {
        return UserScopesResponse.Assignment.builder()
                .assignmentId(assignment.getId())
                .roleCode(roleCodes.get(assignment.getRoleId()))
                .scope(ScopeResponse.of(scopeOf(assignment)))
                .build();
    }

    private static ScopedUserResponse toResponse(AuthUserEntity user, List<UserScopesResponse.Assignment> assignments) {
        return ScopedUserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .displayName(user.getDisplayName())
                .status(user.getStatus())
                .lastLoginAt(user.getLastLoginAt())
                .createdAt(user.getCreatedAt())
                .assignments(assignments)
                .build();
    }
}
