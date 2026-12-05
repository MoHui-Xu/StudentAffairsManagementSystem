package org.example.studentaffairsmanagementsystem.attendance.service;

import org.example.studentaffairsmanagementsystem.attendance.entity.AttendanceModels;
import org.example.studentaffairsmanagementsystem.attendance.repository.AttendanceRepository;
import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.ValidationSupport;
import org.example.studentaffairsmanagementsystem.offering.entity.OfferingModels;
import org.example.studentaffairsmanagementsystem.offering.repository.OfferingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AttendanceService {
    private static final Set<String> ATTENDANCE_STATUSES =
            Set.of("PRESENT", "LATE", "ABSENT", "LEAVE");

    private final AttendanceRepository repository;
    private final OfferingRepository offeringRepository;

    public AttendanceService(
            AttendanceRepository repository, OfferingRepository offeringRepository
    ) {
        this.repository = repository;
        this.offeringRepository = offeringRepository;
    }

    @Transactional
    public long createSession(
            CurrentActor actor, long offeringId, LocalDate date, int sessionNo
    ) {
        OfferingModels.OfferingLock offering = offeringRepository.lockOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        authorize(actor, offering.teacherId());
        if ("CANCELLED".equals(offering.status())) {
            throw BusinessException.conflict("BUSINESS_CONFLICT", "已取消开课不能创建考勤");
        }
        if (date == null || sessionNo <= 0) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "考勤日期和课次序号必须有效");
        }
        java.time.LocalDate[] termDates = offeringRepository.findOfferingTermDates(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        if (date.isBefore(termDates[0]) || date.isAfter(termDates[1])) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "考勤日期必须位于学期范围内");
        }
        List<Long> enrollmentIds = repository.lockActiveEnrollmentIds(offeringId);
        if (enrollmentIds.isEmpty()) {
            throw BusinessException.conflict("E_SESSION_EMPTY_ROSTER", "没有有效选课学生");
        }
        long sessionId = repository.insertSession(offeringId, date, sessionNo, actor.userId());
        for (long enrollmentId : enrollmentIds) {
            repository.insertSnapshot(sessionId, enrollmentId);
        }
        return sessionId;
    }

    @Transactional
    public void register(
            CurrentActor actor, long sessionId, List<AttendanceEntry> entries
    ) {
        AttendanceModels.SessionLock observed = repository.findSessionContext(sessionId)
                .orElseThrow(() -> BusinessException.notFound("考勤课次不存在"));
        offeringRepository.lockOffering(observed.offeringId())
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        if (entries == null || entries.isEmpty()) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "考勤明细不能为空");
        }
        List<Long> enrollmentIds = entries.stream()
                .map(AttendanceEntry::enrollmentId)
                .sorted()
                .toList();
        if (new HashSet<>(enrollmentIds).size() != enrollmentIds.size()) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "考勤明细存在重复选课");
        }
        List<Long> lockedEnrollments = repository.lockEnrollmentIds(
                observed.offeringId(), enrollmentIds
        );
        if (lockedEnrollments.size() != enrollmentIds.size()) {
            throw BusinessException.conflict(
                    "ATTENDANCE_ENROLLMENT_MISMATCH", "存在不属于该课次有效名单的选课"
            );
        }
        AttendanceModels.SessionLock session = repository.lockSession(sessionId)
                .orElseThrow(() -> BusinessException.notFound("考勤课次不存在"));
        authorize(actor, session.teacherId());
        if (!"DRAFT".equals(session.status())) {
            throw BusinessException.conflict("BUSINESS_CONFLICT", "只有草稿课次可登记考勤");
        }
        List<Long> valid = repository.validEnrollmentIds(sessionId, enrollmentIds);
        if (valid.size() != enrollmentIds.size()) {
            throw BusinessException.conflict(
                    "ATTENDANCE_ENROLLMENT_MISMATCH", "存在不属于该课次有效名单的选课"
            );
        }
        for (AttendanceEntry entry : entries) {
            String status = ValidationSupport.status(
                    entry.status(), ATTENDANCE_STATUSES, "考勤状态"
            );
            String remark = entry.remark() == null || entry.remark().isBlank()
                    ? null
                    : entry.remark().trim();
            int affected = repository.updateRecord(
                    sessionId, entry.enrollmentId(), status, remark, actor.userId()
            );
            if (affected != 1) {
                throw BusinessException.conflict(
                        "ATTENDANCE_ENROLLMENT_MISMATCH", "考勤明细保存失败"
                );
            }
        }
    }

    @Transactional
    public void complete(CurrentActor actor, long sessionId) {
        AttendanceModels.SessionLock observed = repository.findSessionContext(sessionId)
                .orElseThrow(() -> BusinessException.notFound("考勤课次不存在"));
        offeringRepository.lockOffering(observed.offeringId())
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        repository.lockActiveEnrollmentIds(observed.offeringId());
        AttendanceModels.SessionLock session = repository.lockSession(sessionId)
                .orElseThrow(() -> BusinessException.notFound("考勤课次不存在"));
        authorize(actor, session.teacherId());
        if (!"DRAFT".equals(session.status())) {
            throw BusinessException.conflict("BUSINESS_CONFLICT", "只有草稿课次可完成");
        }
        if (repository.recordCount(sessionId) == 0 || repository.unregisteredCount(sessionId) > 0) {
            throw BusinessException.conflict("E_SESSION_ROSTER_INCOMPLETE", "名册尚未全部登记");
        }
        repository.complete(sessionId);
    }

    @Transactional
    public void cancel(CurrentActor actor, long sessionId) {
        AttendanceModels.SessionLock observed = repository.findSessionContext(sessionId)
                .orElseThrow(() -> BusinessException.notFound("考勤课次不存在"));
        offeringRepository.lockOffering(observed.offeringId())
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        repository.lockActiveEnrollmentIds(observed.offeringId());
        AttendanceModels.SessionLock session = repository.lockSession(sessionId)
                .orElseThrow(() -> BusinessException.notFound("考勤课次不存在"));
        authorize(actor, session.teacherId());
        if (!"DRAFT".equals(session.status())) {
            throw BusinessException.conflict("BUSINESS_CONFLICT", "只有草稿课次可取消");
        }
        repository.cancel(sessionId);
    }

    public List<AttendanceModels.SessionSummary> sessions(
            CurrentActor actor, long offeringId
    ) {
        OfferingModels.Offering offering = offeringRepository.findOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        authorize(actor, offering.teacherId());
        return repository.findSessionsByOffering(offeringId);
    }

    public List<AttendanceModels.AttendanceRow> sessionRecords(
            CurrentActor actor, long sessionId
    ) {
        AttendanceModels.SessionLock session = repository.findSessionContext(sessionId)
                .orElseThrow(() -> BusinessException.notFound("考勤课次不存在"));
        authorize(actor, session.teacherId());
        return repository.findRecords(sessionId);
    }

    public List<AttendanceModels.AttendanceRow> myAttendance(CurrentActor actor) {
        if (!actor.isStudent()) {
            throw BusinessException.forbidden("仅学生本人可查询该接口");
        }
        return repository.findForStudent(actor.studentId());
    }

    @Transactional
    public void correctCompletedRecord(
            CurrentActor actor, long attendanceId, String status, String remark
    ) {
        if (!actor.isAdmin()) {
            throw BusinessException.forbidden("已完成考勤只能由管理员受控更正");
        }
        AttendanceModels.RecordLock observed = repository.findRecordContext(attendanceId)
                .orElseThrow(() -> BusinessException.notFound("考勤明细不存在"));
        offeringRepository.lockOffering(observed.offeringId())
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        AttendanceModels.RecordLock record = repository.lockRecord(attendanceId)
                .orElseThrow(() -> BusinessException.notFound("考勤明细不存在"));
        if (!"COMPLETED".equals(record.sessionStatus())) {
            throw BusinessException.conflict("BUSINESS_CONFLICT", "该接口只接受已完成课次更正");
        }
        repository.correctRecord(
                attendanceId,
                ValidationSupport.status(status, ATTENDANCE_STATUSES, "考勤状态"),
                remark == null || remark.isBlank() ? null : remark.trim(),
                actor.userId()
        );
    }

    private void authorize(CurrentActor actor, long teacherId) {
        if (!actor.isAdmin() && !(actor.isTeacher() && actor.teacherId() == teacherId)) {
            throw BusinessException.forbidden("仅授课教师或管理员可管理考勤");
        }
    }

    public record AttendanceEntry(long enrollmentId, String status, String remark) {
    }
}
