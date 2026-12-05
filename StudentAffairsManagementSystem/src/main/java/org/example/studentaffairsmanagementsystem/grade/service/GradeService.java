package org.example.studentaffairsmanagementsystem.grade.service;

import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.grade.entity.GradeModels;
import org.example.studentaffairsmanagementsystem.grade.repository.GradeRepository;
import org.example.studentaffairsmanagementsystem.offering.entity.OfferingModels;
import org.example.studentaffairsmanagementsystem.offering.repository.OfferingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class GradeService {
    private final GradeRepository repository;
    private final OfferingRepository offeringRepository;

    public GradeService(GradeRepository repository, OfferingRepository offeringRepository) {
        this.repository = repository;
        this.offeringRepository = offeringRepository;
    }

    public List<GradeModels.GradeRow> offeringGrades(CurrentActor actor, long offeringId) {
        authorizeOffering(actor, offeringId);
        return repository.findByOffering(offeringId);
    }

    @Transactional
    public GradeModels.GradeRow save(
            CurrentActor actor, long enrollmentId, BigDecimal usualScore, BigDecimal examScore
    ) {
        validateScore(usualScore, "平时成绩");
        validateScore(examScore, "期末成绩");
        OfferingModels.EnrollmentContext context = lockEnrollmentContext(enrollmentId);
        authorizeContext(actor, context);
        if (!"ACTIVE".equals(context.enrollmentStatus())) {
            throw BusinessException.conflict("E_GRADE_ENROLLMENT_NOT_ACTIVE", "只有有效选课可录入成绩");
        }
        repository.lockGradeRow(enrollmentId);
        GradeModels.GradeRow existing = repository.findOne(enrollmentId)
                .orElseThrow(() -> BusinessException.notFound("选课不存在"));
        // Re-read the grade after locks so the update cannot act on an older observation.
        if (existing.gradeId() == null) {
            repository.insertDraft(enrollmentId, usualScore, examScore, actor.userId());
        } else {
            repository.updateDraft(enrollmentId, usualScore, examScore, actor.userId());
        }
        return repository.findOne(enrollmentId).orElseThrow();
    }

    @Transactional
    public GradeModels.GradeRow publish(CurrentActor actor, long enrollmentId) {
        OfferingModels.EnrollmentContext context = lockEnrollmentContext(enrollmentId);
        authorizeContext(actor, context);
        if (!"ACTIVE".equals(context.enrollmentStatus())) {
            throw BusinessException.conflict("E_GRADE_ENROLLMENT_NOT_ACTIVE", "只有有效选课可发布成绩");
        }
        repository.lockGradeRow(enrollmentId);
        GradeModels.GradeRow grade = repository.findOne(enrollmentId)
                .orElseThrow(() -> BusinessException.notFound("尚未录入成绩"));
        if (grade.gradeId() == null || grade.usualScore() == null || grade.examScore() == null) {
            throw BusinessException.badRequest("GRADE_INCOMPLETE", "平时和期末成绩完整后才能发布");
        }
        int affected = repository.publish(enrollmentId);
        if (affected != 1) {
            throw BusinessException.conflict("GRADE_INCOMPLETE", "成绩不完整，不能发布");
        }
        return repository.findOne(enrollmentId).orElseThrow();
    }

    @Transactional
    public GradeModels.GradeRow withdraw(CurrentActor actor, long enrollmentId) {
        OfferingModels.EnrollmentContext context = lockEnrollmentContext(enrollmentId);
        authorizeContext(actor, context);
        repository.lockGradeRow(enrollmentId);
        GradeModels.GradeRow grade = repository.findOne(enrollmentId)
                .orElseThrow(() -> BusinessException.notFound("尚未录入成绩"));
        if (grade.gradeId() == null) {
            throw BusinessException.notFound("尚未录入成绩");
        }
        if ("REVOKED".equals(grade.publicationStatus())) {
            return grade;
        }
        repository.withdraw(enrollmentId);
        return repository.findOne(enrollmentId).orElseThrow();
    }

    public List<GradeModels.GradeRow> myGrades(CurrentActor actor) {
        if (!actor.isStudent()) {
            throw BusinessException.forbidden("仅学生本人可查询该接口");
        }
        return repository.findPublishedForStudent(actor.studentId());
    }

    private OfferingModels.EnrollmentContext lockEnrollmentContext(long enrollmentId) {
        OfferingModels.EnrollmentContext context = offeringRepository.findEnrollmentContext(enrollmentId)
                .orElseThrow(() -> BusinessException.notFound("选课不存在"));
        offeringRepository.lockOffering(context.offeringId())
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        offeringRepository.lockEnrollment(enrollmentId)
                .orElseThrow(() -> BusinessException.notFound("选课不存在"));
        return offeringRepository.findEnrollmentContext(enrollmentId).orElseThrow();
    }

    private void authorizeOffering(CurrentActor actor, long offeringId) {
        OfferingModels.Offering offering = offeringRepository.findOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        if (!actor.isAdmin()
                && !(actor.isTeacher() && actor.teacherId() == offering.teacherId())) {
            throw BusinessException.forbidden("仅授课教师或管理员可管理该开课成绩");
        }
    }

    private void authorizeContext(
            CurrentActor actor, OfferingModels.EnrollmentContext context
    ) {
        if (!actor.isAdmin()
                && !(actor.isTeacher() && actor.teacherId() == context.teacherId())) {
            throw BusinessException.forbidden("仅授课教师或管理员可管理该成绩");
        }
    }

    private void validateScore(BigDecimal value, String field) {
        if (value != null && (value.compareTo(BigDecimal.ZERO) < 0
                || value.compareTo(new BigDecimal("100")) > 0)) {
            throw BusinessException.badRequest("GRADE_OUT_OF_RANGE", field + "必须在 0 至 100 之间");
        }
    }
}
