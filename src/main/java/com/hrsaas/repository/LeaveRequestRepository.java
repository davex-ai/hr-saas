package com.hrsaas.repository;

import com.hrsaas.entity.LeaveRequest;
import com.hrsaas.enums.LeaveStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, UUID> {
    Page<LeaveRequest> findByCompanyId(UUID companyId, Pageable pageable);
    Page<LeaveRequest> findByCompanyIdAndEmployeeId(UUID companyId, UUID employeeId, Pageable pageable);
    Optional<LeaveRequest> findByIdAndCompanyId(UUID id, UUID companyId);

    long countByCompanyIdAndStatus(UUID companyId, LeaveStatus status);
    long countByCompanyIdAndEmployeeIdAndStatus(UUID companyId, UUID employeeId, LeaveStatus status);

    List<LeaveRequest> findByCompanyIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            UUID companyId, LeaveStatus status, LocalDate startDate, LocalDate endDate);

    List<LeaveRequest> findByEmployeeIdAndStatusAndEndDateAfter(
            UUID employeeId, LeaveStatus status, LocalDate after);
}
