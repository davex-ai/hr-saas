package com.hrsaas.service;

import com.hrsaas.dto.CreateEmployeeRequest;
import com.hrsaas.dto.ProfileUpdateRequest;
import com.hrsaas.entity.Company;
import com.hrsaas.entity.Invitation;
import com.hrsaas.entity.User;
import com.hrsaas.enums.Role;
import com.hrsaas.enums.UserStatus;
import com.hrsaas.exception.ApiException;
import com.hrsaas.repository.CompanyRepository;
import com.hrsaas.repository.InvitationRepository;
import com.hrsaas.repository.RefreshTokenRepository;
import com.hrsaas.repository.UserRepository;
import com.hrsaas.tenant.TenantContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

@Service
public class EmployeeService {

    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final InvitationRepository invitationRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final MailService mailService;

    @Value("${app.invite.expiration-hours}")
    private long inviteExpirationHours;

    @Value("${app.frontend.base-url}")
    private String frontendBaseUrl;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public EmployeeService(
            UserRepository userRepository,
            CompanyRepository companyRepository,
            InvitationRepository invitationRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            MailService mailService
    ) {
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.invitationRepository = invitationRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.mailService = mailService;
    }

    @Transactional
    public User createEmployee(CreateEmployeeRequest request) {
        UUID tenantId = TenantContext.getTenantId();

        if (userRepository.existsByCompanyIdAndEmailIgnoreCase(tenantId, request.getEmail())) {
            throw ApiException.conflict("An employee with this email already exists in your company");
        }

        Company company = companyRepository.findById(tenantId)
                .orElseThrow(() -> ApiException.notFound("Company not found"));

        User employee = User.builder()
                .companyId(tenantId)
                .email(request.getEmail().toLowerCase(Locale.ROOT))
                .role(Role.EMPLOYEE)
                .status(UserStatus.PENDING)
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .phone(request.getPhone())
                .jobTitle(request.getJobTitle())
                .departmentId(request.getDepartmentId())
                .managerId(request.getManagerId())
                .dateOfHire(request.getDateOfHire())
                .build();
        employee = userRepository.save(employee);

        sendInvitation(employee);
        return employee;
    }

    public Page<User> listEmployees(
            Pageable pageable,
            String search,
            UUID departmentId,
            UserStatus status,
            String jobTitle
    ) {
        UUID tenantId = TenantContext.getTenantId();

        Specification<User> spec = (root, query, cb) -> cb.and(
                cb.equal(root.get("companyId"), tenantId),
                cb.isNull(root.get("deletedAt"))
        );

        if (search != null && !search.isBlank()) {
            String like = "%" + search.toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("firstName")), like),
                    cb.like(cb.lower(root.get("lastName")), like),
                    cb.like(cb.lower(root.get("email")), like)
            ));
        }
        if (departmentId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("departmentId"), departmentId));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (jobTitle != null && !jobTitle.isBlank()) {
            spec = spec.and((root, query, cb) ->
                    cb.equal(cb.lower(root.get("jobTitle")), jobTitle.toLowerCase(Locale.ROOT)));
        }

        return userRepository.findAll(spec, pageable);
    }

    public User getEmployee(UUID employeeId) {
        User user = userRepository.findByIdAndCompanyId(employeeId, TenantContext.getTenantId())
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
        if (user.getDeletedAt() != null) {
            throw ApiException.notFound("Employee not found");
        }
        return user;
    }

    @Transactional
    public User updateEmployee(UUID employeeId, CreateEmployeeRequest request) {
        User employee = getEmployee(employeeId);
        employee.setFirstName(request.getFirstName());
        employee.setLastName(request.getLastName());
        employee.setPhone(request.getPhone());
        employee.setJobTitle(request.getJobTitle());
        employee.setDepartmentId(request.getDepartmentId());
        employee.setManagerId(request.getManagerId());
        employee.setDateOfHire(request.getDateOfHire());
        return userRepository.save(employee);
    }

    @Transactional
    public User updateOwnProfile(ProfileUpdateRequest request) {
        User user = getEmployee(TenantContext.getUserId());
        user.setPhone(request.getPhone());
        user.setAddress(request.getAddress());
        user.setEmergencyContactName(request.getEmergencyContactName());
        user.setEmergencyContactPhone(request.getEmergencyContactPhone());
        user.setProfilePictureUrl(request.getProfilePictureUrl());
        user.setDateOfBirth(request.getDateOfBirth());
        return userRepository.save(user);
    }

    @Transactional
    public void changePassword(String currentPassword, String newPassword) {
        User user = getEmployee(TenantContext.getUserId());

        if (user.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        refreshTokenRepository.deleteByUserId(user.getId());
    }

    @Transactional
    public void deactivateEmployee(UUID employeeId) {
        User employee = getEmployee(employeeId);
        employee.setStatus(UserStatus.SUSPENDED);
        userRepository.save(employee);
    }

    @Transactional
    public void reactivateEmployee(UUID employeeId) {
        User employee = getEmployee(employeeId);
        employee.setStatus(UserStatus.ACTIVE);
        userRepository.save(employee);
    }

    @Transactional
    public void suspendEmployee(UUID employeeId) {
        deactivateEmployee(employeeId);
    }

    @Transactional
    public void terminateEmployee(UUID employeeId) {
        User employee = getEmployee(employeeId);
        employee.setStatus(UserStatus.TERMINATED);
        userRepository.save(employee);
    }

    @Transactional
    public void softDeleteEmployee(UUID employeeId) {
        User employee = getEmployee(employeeId);
        employee.setDeletedAt(LocalDateTime.now());
        employee.setDeletedBy(TenantContext.getUserId());
        userRepository.save(employee);
    }

    @Transactional
    public void resendInvitation(UUID employeeId) {
        User employee = getEmployee(employeeId);

        if (employee.getStatus() != UserStatus.PENDING) {
            throw ApiException.badRequest("Only employees who have not accepted their invitation can be re-invited");
        }

        invitationRepository.findByUserIdAndAcceptedAtIsNull(employeeId)
                .ifPresent(invitationRepository::delete);

        sendInvitation(employee);
    }

    private void sendInvitation(User employee) {
        Company company = companyRepository.findById(employee.getCompanyId())
                .orElseThrow(() -> ApiException.notFound("Company not found"));

        String token = generateSecureToken();
        Invitation invitation = Invitation.builder()
                .companyId(employee.getCompanyId())
                .userId(employee.getId())
                .token(token)
                .expiresAt(LocalDateTime.now().plusHours(inviteExpirationHours))
                .build();
        invitationRepository.save(invitation);

        String inviteLink = frontendBaseUrl + "/accept-invite?token=" + token;
        mailService.sendEmployeeInvitation(employee.getEmail(), employee.getFirstName(), company.getName(), inviteLink);
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
