package com.hrsaas.repository;

import com.hrsaas.entity.AttendanceRecord;
import com.hrsaas.enums.AttendanceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, UUID> {
    Page<AttendanceRecord> findByCompanyIdAndEmployeeId(UUID companyId, UUID employeeId, Pageable pageable);
    Optional<AttendanceRecord> findByEmployeeIdAndWorkDate(UUID employeeId, LocalDate workDate);
    Page<AttendanceRecord> findByCompanyId(UUID companyId, Pageable pageable);

    List<AttendanceRecord> findByCompanyIdAndEmployeeIdAndWorkDateBetween(
            UUID companyId, UUID employeeId, LocalDate start, LocalDate end);

    List<AttendanceRecord> findByCompanyIdAndWorkDate(UUID companyId, LocalDate workDate);

    long countByCompanyIdAndWorkDateAndStatus(UUID companyId, LocalDate workDate, AttendanceStatus status);
    long countByCompanyIdAndEmployeeId(UUID companyId, UUID employeeId);
}
