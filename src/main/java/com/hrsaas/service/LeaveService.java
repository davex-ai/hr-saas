package com.hrsaas.service;

import com.hrsaas.dto.LeaveBalanceResponse;
import com.hrsaas.dto.LeaveRequestCreateDto;
import com.hrsaas.dto.LeaveReviewDto;
import com.hrsaas.entity.Company;
import com.hrsaas.entity.LeaveRequest;
import com.hrsaas.entity.User;
import com.hrsaas.enums.LeaveStatus;
import com.hrsaas.enums.LeaveType;
import com.hrsaas.exception.ApiException;
import com.hrsaas.repository.CompanyRepository;
import com.hrsaas.repository.LeaveRequestRepository;
import com.hrsaas.repository.UserRepository;
import com.hrsaas.tenant.TenantContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class LeaveService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final NotificationService notificationService;
    private final MailService mailService;

    public LeaveService(
            LeaveRequestRepository leaveRequestRepository,
            UserRepository userRepository,
            CompanyRepository companyRepository,
            NotificationService notificationService,
            MailService mailService
    ) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.userRepository = userRepository;
        this.companyRepository = companyRepository;
        this.notificationService = notificationService;
        this.mailService = mailService;
    }

    @Transactional
    public LeaveRequest createLeaveRequest(LeaveRequestCreateDto dto) {
        UUID tenantId = TenantContext.getTenantId();
        UUID employeeId = TenantContext.getUserId();

        if (dto.getEndDate().isBefore(dto.getStartDate())) {
            throw ApiException.badRequest("End date cannot be before start date");
        }

        LeaveRequest leaveRequest = LeaveRequest.builder()
                .companyId(tenantId)
                .employeeId(employeeId)
                .leaveType(dto.getLeaveType())
                .startDate(dto.getStartDate())
                .endDate(dto.getEndDate())
                .reason(dto.getReason())
                .status(LeaveStatus.PENDING)
                .build();

        return leaveRequestRepository.save(leaveRequest);
    }

    public Page<LeaveRequest> listCompanyLeaveRequests(Pageable pageable) {
        return leaveRequestRepository.findByCompanyId(TenantContext.getTenantId(), pageable);
    }

    public Page<LeaveRequest> listOwnLeaveRequests(Pageable pageable) {
        return leaveRequestRepository.findByCompanyIdAndEmployeeId(
                TenantContext.getTenantId(), TenantContext.getUserId(), pageable
        );
    }

    @Transactional
    public LeaveRequest reviewLeaveRequest(UUID leaveRequestId, LeaveReviewDto dto) {
        UUID tenantId = TenantContext.getTenantId();

        LeaveRequest leaveRequest = leaveRequestRepository.findByIdAndCompanyId(leaveRequestId, tenantId)
                .orElseThrow(() -> ApiException.notFound("Leave request not found"));

        if (leaveRequest.getStatus() != LeaveStatus.PENDING) {
            throw ApiException.badRequest("This leave request has already been reviewed");
        }

        leaveRequest.setStatus(dto.isApprove() ? LeaveStatus.APPROVED : LeaveStatus.REJECTED);
        leaveRequest.setReviewedBy(TenantContext.getUserId());
        leaveRequest.setReviewedAt(LocalDateTime.now());
        leaveRequest.setReviewNote(dto.getNote());

        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);

        User employee = userRepository.findById(leaveRequest.getEmployeeId()).orElse(null);
        if (employee != null) {
            String outcome = saved.getStatus().name().toLowerCase();
            mailService.sendLeaveStatusEmail(
                    employee.getEmail(),
                    employee.getFirstName(),
                    saved.getStatus().name(),
                    saved.getLeaveType().name()
            );
            notificationService.create(
                    employee.getId(),
                    "LEAVE_" + saved.getStatus().name(),
                    "Your " + saved.getLeaveType().name() + " leave request has been " + outcome + "."
            );
        }

        return saved;
    }

    public LeaveBalanceResponse getLeaveBalance() {
        return getLeaveBalanceFor(TenantContext.getUserId());
    }

    public LeaveBalanceResponse getLeaveBalanceFor(UUID employeeId) {
        UUID tenantId = TenantContext.getTenantId();

        Company company = companyRepository.findById(tenantId)
                .orElseThrow(() -> ApiException.notFound("Company not found"));
        int annual = company.getAnnualLeaveDays();

        LocalDate yearStart = LocalDate.now().withDayOfYear(1);
        LocalDate yearEnd = yearStart.withDayOfYear(yearStart.lengthOfYear());

        List<LeaveRequest> approved = leaveRequestRepository
                .findByEmployeeIdAndStatusAndEndDateAfter(employeeId, LeaveStatus.APPROVED, yearStart.minusDays(1));

        int used = 0;
        for (LeaveRequest leave : approved) {
            if (leave.getLeaveType() != LeaveType.ANNUAL) {
                continue;
            }
            LocalDate overlapStart = leave.getStartDate().isAfter(yearStart) ? leave.getStartDate() : yearStart;
            LocalDate overlapEnd = leave.getEndDate().isBefore(yearEnd) ? leave.getEndDate() : yearEnd;
            if (overlapStart.isAfter(overlapEnd)) {
                continue;
            }
            used += (int) ChronoUnit.DAYS.between(overlapStart, overlapEnd) + 1;
        }

        return new LeaveBalanceResponse(annual, used);
    }

    @Transactional
    public void cancelLeaveRequest(UUID leaveRequestId) {
        UUID tenantId = TenantContext.getTenantId();
        UUID employeeId = TenantContext.getUserId();

        LeaveRequest leaveRequest = leaveRequestRepository.findByIdAndCompanyId(leaveRequestId, tenantId)
                .orElseThrow(() -> ApiException.notFound("Leave request not found"));

        if (!leaveRequest.getEmployeeId().equals(employeeId)) {
            throw ApiException.forbidden("You can only cancel your own leave requests");
        }

        if (leaveRequest.getStatus() != LeaveStatus.PENDING) {
            throw ApiException.badRequest("Only pending leave requests can be cancelled");
        }

        leaveRequest.setStatus(LeaveStatus.CANCELLED);
        leaveRequestRepository.save(leaveRequest);
    }
}
