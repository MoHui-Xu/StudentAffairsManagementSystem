package org.example.studentaffairsmanagementsystem.statistics.service;

import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.offering.entity.OfferingModels;
import org.example.studentaffairsmanagementsystem.offering.repository.OfferingRepository;
import org.example.studentaffairsmanagementsystem.statistics.entity.StatisticsModels;
import org.example.studentaffairsmanagementsystem.statistics.repository.StatisticsRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class StatisticsService {
    private final StatisticsRepository repository;
    private final OfferingRepository offeringRepository;

    public StatisticsService(
            StatisticsRepository repository, OfferingRepository offeringRepository
    ) {
        this.repository = repository;
        this.offeringRepository = offeringRepository;
    }

    public List<StatisticsModels.StudentCount> studentCounts(CurrentActor actor) {
        requireAdmin(actor);
        return repository.studentCounts();
    }

    public List<StatisticsModels.OfferingStatistics> enrollmentStatistics(
            CurrentActor actor, Long termId
    ) {
        if (actor.isAdmin()) {
            return repository.offeringStatistics(termId, null);
        }
        if (actor.isTeacher()) {
            return repository.offeringStatistics(termId, actor.teacherId());
        }
        throw BusinessException.forbidden("仅管理员或教师可查看开课统计");
    }

    public List<StatisticsModels.CoursePerformance> coursePerformance(
            CurrentActor actor, long termId
    ) {
        if (actor.isAdmin()) {
            return repository.coursePerformance(termId, null);
        }
        if (actor.isTeacher()) {
            return repository.coursePerformance(termId, actor.teacherId());
        }
        throw BusinessException.forbidden("仅管理员或教师可查看课程成绩统计");
    }

    public List<StatisticsModels.StudentRanking> rankings(
            CurrentActor actor, long offeringId
    ) {
        if (actor.isAdmin()) {
            return repository.studentRanking(offeringId, null);
        }
        OfferingModels.Offering offering = offeringRepository.findOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        if (actor.isTeacher() && actor.teacherId() == offering.teacherId()) {
            return repository.studentRanking(offeringId, null);
        }
        if (actor.isStudent()) {
            return repository.studentRanking(offeringId, actor.studentId());
        }
        throw BusinessException.forbidden("无权查看该开课排名");
    }

    public List<StatisticsModels.AttendanceTrend> attendanceTrends(
            CurrentActor actor, long offeringId
    ) {
        authorizeOffering(actor, offeringId);
        return repository.attendanceTrends(offeringId);
    }

    public List<StatisticsModels.WarningSummary> warningSummary(CurrentActor actor) {
        if (actor.isAdmin()) {
            return repository.warningSummary(null);
        }
        if (actor.isTeacher()) {
            return repository.warningSummary(actor.teacherId());
        }
        throw BusinessException.forbidden("仅管理员或教师可查看预警统计");
    }

    private void authorizeOffering(CurrentActor actor, long offeringId) {
        OfferingModels.Offering offering = offeringRepository.findOffering(offeringId)
                .orElseThrow(() -> BusinessException.notFound("开课不存在"));
        if (!actor.isAdmin()
                && !(actor.isTeacher() && actor.teacherId() == offering.teacherId())) {
            throw BusinessException.forbidden("无权查看该开课统计");
        }
    }

    private void requireAdmin(CurrentActor actor) {
        if (!actor.isAdmin()) {
            throw BusinessException.forbidden("仅管理员可查看该统计");
        }
    }
}
