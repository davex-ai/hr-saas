package com.hrsaas.service;

import com.hrsaas.dto.AttendanceSummaryResponse;
import com.hrsaas.entity.AttendanceRecord;
import com.hrsaas.entity.Company;
import com.hrsaas.entity.LeaveRequest;
import com.hrsaas.enums.AttendanceStatus;
import com.hrsaas.enums.LeaveStatus;
import com.hrsaas.exception.ApiException;
import com.hrsaas.repository.AttendanceRecordRepository;
import com.hrsaas.repository.CompanyRepository;
import com.hrsaas.repository.LeaveRequestRepository;
import com.hrsaas.tenant.TenantContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AttendanceService {

    private final AttendanceRecordRepository attendanceRecordRepository;
    private final CompanyRepository companyRepository;
    private final LeaveRequestRepository leaveRequestRepository;

    public AttendanceService(
            AttendanceRecordRepository attendanceRecordRepository,
            CompanyRepository companyRepository,
            LeaveRequestRepository leaveRequestRepository
    ) {
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.companyRepository = companyRepository;
        this.leaveRequestRepository = leaveRequestRepository;
    }

    @Transactional
    public AttendanceRecord checkIn() {
        UUID tenantId = TenantContext.getTenantId();
        UUID employeeId = TenantContext.getUserId();
        LocalDate today = LocalDate.now();

        if (attendanceRecordRepository.findByEmployeeIdAndWorkDate(employeeId, today).isPresent()) {
            throw ApiException.conflict("You have already checked in today");
        }

        AttendanceRecord record = AttendanceRecord.builder()
                .companyId(tenantId)
                .employeeId(employeeId)
                .workDate(today)
                .checkIn(LocalDateTime.now())
                .status(AttendanceStatus.PRESENT)
                .build();

        return attendanceRecordRepository.save(record);
    }

    @Transactional
    public AttendanceRecord checkOut() {
        UUID employeeId = TenantContext.getUserId();
        LocalDate today = LocalDate.now();

        AttendanceRecord record = attendanceRecordRepository.findByEmployeeIdAndWorkDate(employeeId, today)
                .orElseThrow(() -> ApiException.badRequest("You have not checked in today"));

        if (record.getCheckOut() != null) {
            throw ApiException.conflict("You have already checked out today");
        }

        record.setCheckOut(LocalDateTime.now());
        return attendanceRecordRepository.save(record);
    }

    public Page<AttendanceRecord> listOwnAttendance(Pageable pageable) {
        return attendanceRecordRepository.findByCompanyIdAndEmployeeId(
                TenantContext.getTenantId(), TenantContext.getUserId(), pageable
        );
    }

    public Page<AttendanceRecord> listCompanyAttendance(Pageable pageable) {
        return attendanceRecordRepository.findByCompanyId(TenantContext.getTenantId(), pageable);
    }

    public List<AttendanceRecord> getCalendar(int year, int month) {
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate end = start.withDayOfMonth(start.lengthOfMonth());
        return attendanceRecordRepository.findByCompanyIdAndEmployeeIdAndWorkDateBetween(
                TenantContext.getTenantId(), TenantContext.getUserId(), start, end
        );
    }

    public AttendanceSummaryResponse getSummary() {
        UUID tenantId = TenantContext.getTenantId();
        UUID userId = TenantContext.getUserId();
        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);

        List<AttendanceRecord> records = attendanceRecordRepository
                .findByCompanyIdAndEmployeeIdAndWorkDateBetween(tenantId, userId, monthStart, today);

        LocalTime workStart = workStartTime(tenantId);
        LocalTime workEnd = workEndTime(tenantId);

        long present = 0;
        long late = 0;
        long overtime = 0;
        Set<LocalDate> recordedDates = new HashSet<>();
        for (AttendanceRecord record : records) {
            recordedDates.add(record.getWorkDate());
            if (record.getStatus() == AttendanceStatus.PRESENT) {
                present++;
            }
            if (record.getCheckIn() != null && record.getCheckIn().toLocalTime().isAfter(workStart)) {
                late++;
            }
            if (record.getCheckOut() != null && record.getCheckOut().toLocalTime().isAfter(workEnd)) {
                overtime++;
            }
        }

        Set<LocalDate> leaveDates = approvedLeaveDates(userId, monthStart, today);

        long absent = 0;
        for (LocalDate date = monthStart; !date.isAfter(today); date = date.plusDays(1)) {
            if (isWeekend(date) || recordedDates.contains(date) || leaveDates.contains(date)) {
                continue;
            }
            absent++;
        }

        return new AttendanceSummaryResponse(present, absent, late, overtime);
    }

    private LocalTime workStartTime(UUID tenantId) {
        return companyRepository.findById(tenantId)
                .map(Company::getWorkStartTime)
                .orElse(LocalTime.of(9, 0));
    }

    private LocalTime workEndTime(UUID tenantId) {
        return companyRepository.findById(tenantId)
                .map(Company::getWorkEndTime)
                .orElse(LocalTime.of(17, 0));
    }

    private Set<LocalDate> approvedLeaveDates(UUID employeeId, LocalDate from, LocalDate to) {
        List<LeaveRequest> leaves = leaveRequestRepository
                .findByEmployeeIdAndStatusAndEndDateAfter(employeeId, LeaveStatus.APPROVED, from.minusDays(1));

        Set<LocalDate> dates = new HashSet<>();
        for (LeaveRequest leave : leaves) {
            if (leave.getEndDate().isBefore(from) || leave.getStartDate().isAfter(to)) {
                continue;
            }
            LocalDate start = leave.getStartDate().isAfter(from) ? leave.getStartDate() : from;
            LocalDate end = leave.getEndDate().isBefore(to) ? leave.getEndDate() : to;
            for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
                dates.add(date);
            }
        }
        return dates;
    }

    private boolean isWeekend(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
    }
}
