package org.example.studentaffairsmanagementsystem.offering.service;

import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.ValidationSupport;
import org.example.studentaffairsmanagementsystem.offering.entity.OfferingModels;
import org.example.studentaffairsmanagementsystem.offering.repository.OfferingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class OfferingService {
    private static final Set<String> STATUSES = Set.of("DRAFT", "OPEN", "CLOSED", "CANCELLED");
    private static final Set<String> CREATE_STATUSES = Set.of("DRAFT", "OPEN");

    private final OfferingRepository repository;

    public OfferingService(OfferingRepository repository) {
        this.repository = repository;
    }

    public List<OfferingModels.Offering> offerings(
            CurrentActor actor, Long termId, Long courseId, String status
    ) {
        String normalizedStatus = status == null ? null
                : ValidationSupport.status(status, STATUSES, "开课状态");
        if (actor.isAdmin()) {
            return repository.findOfferings(termId, courseId, normalizedStatus, null);
        }
        if (actor.isTeacher()) {
            return repository.findOfferings(termId, courseId, normalizedStatus, actor.teacherId());
        }
        throw BusinessException.forbidden("学生请使用开放课程查询接口");
    }

    public OfferingModels.Offering offering(CurrentActor actor, long offeringId) {
        OfferingModels.Offering offering = repository.findOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        if (actor.isAdmin() || (actor.isTeacher() && actor.teacherId() == offering.teacherId())) {
            return offering;
        }
        if (actor.isStudent() && "OPEN".equals(offering.status())) {
            return offering;
        }
        throw BusinessException.forbidden("无权查看该开课");
    }

    public List<OfferingModels.OpenOffering> openForStudent(CurrentActor actor) {
        if (!actor.isStudent()) {
            throw BusinessException.forbidden("仅学生可查询本人可选课程");
        }
        return repository.findOpenForStudent(actor.studentId());
    }

    @Transactional
    public long create(CurrentActor actor, OfferingCommand command) {
        if (!actor.isAdmin()) {
            throw BusinessException.forbidden("仅管理员可创建开课");
        }
        if (command.capacity() <= 0) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "容量必须为正整数");
        }
        LocalDateTime open = secondPrecision(command.enrollOpenAt());
        LocalDateTime close = secondPrecision(command.enrollCloseAt());
        LocalDateTime drop = secondPrecision(command.dropDeadline());
        ValidationSupport.requireChronology(open, close, drop);
        if (!repository.activeReferenceExists("course", "course_id", command.courseId())) {
            throw BusinessException.badRequest("REFERENCE_INVALID", "课程不存在或未启用");
        }
        if (!repository.termCanAcceptOfferings(command.termId())) {
            throw BusinessException.badRequest("REFERENCE_INVALID", "学期不存在或已完成");
        }
        if (!repository.activeReferenceExists("teacher", "teacher_id", command.teacherId())) {
            throw BusinessException.badRequest("REFERENCE_INVALID", "教师不存在或未启用");
        }
        if (command.targetClassId() != null
                && !repository.activeReferenceExists(
                "class_group", "class_id", command.targetClassId())) {
            throw BusinessException.badRequest("REFERENCE_INVALID", "目标班级不存在或未启用");
        }
        String status = ValidationSupport.status(
                command.status() == null ? "DRAFT" : command.status(),
                CREATE_STATUSES,
                "开课状态"
        );
        return repository.insertOffering(
                ValidationSupport.code(command.offeringCode(), "开课编号"),
                command.courseId(), command.termId(), command.teacherId(), command.targetClassId(),
                command.capacity(), status, open, close, drop, actor.userId()
        );
    }

    @Transactional
    public void updateCapacity(CurrentActor actor, long offeringId, int capacity) {
        if (!actor.isAdmin()) {
            throw BusinessException.forbidden("仅管理员可调整容量");
        }
        if (capacity <= 0) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "容量必须为正整数");
        }
        repository.lockOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        int active = repository.activeEnrollmentCount(offeringId);
        if (capacity < active) {
            throw BusinessException.conflict("E_CAPACITY_BELOW_ENROLLED",
                    "容量不能低于当前有效选课人数 " + active);
        }
        repository.updateCapacity(offeringId, capacity);
    }

    @Transactional
    public void changeStatus(CurrentActor actor, long offeringId, String status) {
        if (!actor.isAdmin()) {
            throw BusinessException.forbidden("仅管理员可变更开课状态");
        }
        String target = ValidationSupport.status(status, STATUSES, "开课状态");
        if ("CANCELLED".equals(target)) {
            cancel(actor, offeringId);
            return;
        }
        OfferingModels.OfferingLock offering = repository.lockOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        boolean allowed = ("DRAFT".equals(offering.status()) && "OPEN".equals(target))
                || ("OPEN".equals(offering.status()) && "CLOSED".equals(target));
        if (!allowed) {
            throw BusinessException.conflict("E_OFFERING_STATUS_TRANSITION", "不允许该开课状态转换");
        }
        repository.updateStatus(offeringId, target);
    }

    @Transactional
    public void cancel(CurrentActor actor, long offeringId) {
        if (!actor.isAdmin()) {
            throw BusinessException.forbidden("仅管理员可取消开课");
        }
        OfferingModels.OfferingLock offering = repository.lockOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        if ("CANCELLED".equals(offering.status())) {
            return;
        }
        if ("DRAFT".equals(offering.status())
                && (repository.enrollmentCount(offeringId) > 0
                || repository.sessionCount(offeringId) > 0)) {
            throw BusinessException.conflict("E_CANCEL_DRAFT_HAS_HISTORY",
                    "草稿开课已有选课或课次，不能直接取消");
        }
        if (repository.gradeCount(offeringId) > 0
                || repository.completedSessionCount(offeringId) > 0) {
            throw BusinessException.conflict("E_CANCEL_OFFERING_ORDER_OR_HISTORY",
                    "开课已有成绩或已完成考勤，不能取消");
        }
        repository.cancelDraftSessions(offeringId);
        repository.dropActiveEnrollments(offeringId);
        repository.updateStatus(offeringId, "CANCELLED");
    }

    @Transactional
    public long enroll(CurrentActor actor, long offeringId) {
        if (!actor.isStudent()) {
            throw BusinessException.forbidden("仅学生本人可选课");
        }
        OfferingModels.OfferingLock offering = repository.lockOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        OfferingModels.StudentEligibility student = repository
                .findStudentEligibility(actor.studentId())
                .orElseThrow(() -> BusinessException.forbidden("学生资料不存在"));
        LocalDateTime now = ValidationSupport.businessNow();
        if (!"OPEN".equals(offering.status()) || now.isBefore(offering.enrollOpenAt())
                || now.isAfter(offering.enrollCloseAt())) {
            throw BusinessException.conflict("ENROLLMENT_CLOSED", "当前不在选课窗口内");
        }
        if (!"ACTIVE".equals(student.studentStatus())
                || !"ACTIVE".equals(offering.courseStatus())
                || "COMPLETED".equals(offering.termStatus())
                || !"ACTIVE".equals(offering.teacherStatus())
                || (offering.targetClassId() != null
                && (!"ACTIVE".equals(offering.targetClassStatus())
                || student.classId() != offering.targetClassId()))) {
            throw BusinessException.conflict("ENROLLMENT_NOT_ELIGIBLE", "当前学生不符合该开课范围");
        }
        int activeCount = repository.activeEnrollmentCount(offeringId);
        if (activeCount >= offering.capacity()) {
            throw BusinessException.conflict("OFFERING_FULL", "该开课已满");
        }
        OfferingModels.EnrollmentLock existing = repository
                .lockEnrollment(actor.studentId(), offeringId).orElse(null);
        if (existing != null) {
            if ("ACTIVE".equals(existing.status())) {
                throw BusinessException.conflict("DUPLICATE_ENROLLMENT", "已经选择该开课");
            }
            if (repository.hasGrade(existing.enrollmentId())
                    || repository.hasBlockingAttendance(existing.enrollmentId())) {
                throw BusinessException.conflict("REENROLL_HAS_HISTORY",
                        "历史成绩或已登记考勤阻止重新选课");
            }
            repository.restoreEnrollment(existing.enrollmentId());
            return existing.enrollmentId();
        }
        return repository.insertEnrollment(actor.studentId(), offeringId);
    }

    @Transactional
    public void drop(CurrentActor actor, long offeringId) {
        if (!actor.isStudent()) {
            throw BusinessException.forbidden("仅学生本人可退课");
        }
        OfferingModels.OfferingLock offering = repository.lockOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        OfferingModels.EnrollmentLock enrollment = repository
                .lockEnrollment(actor.studentId(), offeringId)
                .orElseThrow(() -> BusinessException.notFound("未选择该开课"));
        if (!"ACTIVE".equals(enrollment.status())) {
            throw BusinessException.conflict("BUSINESS_CONFLICT", "该选课已经退课");
        }
        if (!"OPEN".equals(offering.status())
                || ValidationSupport.businessNow().isAfter(offering.dropDeadline())) {
            throw BusinessException.conflict("ENROLLMENT_CLOSED", "当前不在退课窗口内");
        }
        if (repository.hasGrade(enrollment.enrollmentId())) {
            throw BusinessException.conflict("E_DROP_HAS_GRADE", "已有成绩，不能普通退课");
        }
        if (repository.hasBlockingAttendance(enrollment.enrollmentId())) {
            throw BusinessException.conflict("E_DROP_HAS_ATTENDANCE", "已有已登记或完成考勤，不能普通退课");
        }
        repository.deleteEmptyDraftAttendance(enrollment.enrollmentId());
        repository.markDropped(enrollment.enrollmentId());
    }

    public List<OfferingModels.RosterMember> roster(
            CurrentActor actor, long offeringId
    ) {
        OfferingModels.Offering offering = repository.findOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        if (!actor.isAdmin()
                && !(actor.isTeacher() && actor.teacherId() == offering.teacherId())) {
            throw BusinessException.forbidden("仅授课教师或管理员可查看名单");
        }
        return repository.findRoster(offeringId);
    }

    private LocalDateTime secondPrecision(LocalDateTime value) {
        if (value == null) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "选退课时间不能为空");
        }
        return value.withNano(0);
    }

    public record OfferingCommand(
            String offeringCode,
            long courseId,
            long termId,
            long teacherId,
            Long targetClassId,
            int capacity,
            String status,
            LocalDateTime enrollOpenAt,
            LocalDateTime enrollCloseAt,
            LocalDateTime dropDeadline
    ) {
    }
}
