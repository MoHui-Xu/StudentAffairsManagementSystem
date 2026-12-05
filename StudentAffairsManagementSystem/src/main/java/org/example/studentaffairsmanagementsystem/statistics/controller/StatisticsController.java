package org.example.studentaffairsmanagementsystem.statistics.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotNull;
import org.example.studentaffairsmanagementsystem.common.CurrentActor;
import org.example.studentaffairsmanagementsystem.common.Role;
import org.example.studentaffairsmanagementsystem.common.SessionAuthentication;
import org.example.studentaffairsmanagementsystem.statistics.entity.StatisticsModels;
import org.example.studentaffairsmanagementsystem.statistics.service.StatisticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/statistics")
public class StatisticsController {
    private final StatisticsService service;
    private final SessionAuthentication authentication;

    public StatisticsController(StatisticsService service, SessionAuthentication authentication) {
        this.service = service;
        this.authentication = authentication;
    }

    @GetMapping("/student-counts")
    public List<StatisticsModels.StudentCount> studentCounts(HttpServletRequest request) {
        return service.studentCounts(authentication.requireRole(request, Role.ADMIN));
    }

    @GetMapping("/enrollments")
    public List<StatisticsModels.OfferingStatistics> enrollments(
            @RequestParam(required = false) Long termId,
            HttpServletRequest request
    ) {
        return service.enrollmentStatistics(
                authentication.requireRole(request, Role.ADMIN, Role.TEACHER), termId
        );
    }

    @GetMapping("/course-performance")
    public List<StatisticsModels.CoursePerformance> coursePerformance(
            @RequestParam @NotNull Long termId,
            HttpServletRequest request
    ) {
        return service.coursePerformance(
                authentication.requireRole(request, Role.ADMIN, Role.TEACHER), termId
        );
    }

    @GetMapping("/student-rankings")
    public List<StatisticsModels.StudentRanking> rankings(
            @RequestParam @NotNull Long offeringId,
            HttpServletRequest request
    ) {
        return service.rankings(
                authentication.requireRole(request, Role.ADMIN, Role.TEACHER, Role.STUDENT),
                offeringId
        );
    }

    @GetMapping("/attendance-trends")
    public List<StatisticsModels.AttendanceTrend> attendanceTrends(
            @RequestParam @NotNull Long offeringId,
            HttpServletRequest request
    ) {
        return service.attendanceTrends(
                authentication.requireRole(request, Role.ADMIN, Role.TEACHER), offeringId
        );
    }

    @GetMapping("/warnings")
    public List<StatisticsModels.WarningSummary> warnings(HttpServletRequest request) {
        return service.warningSummary(
                authentication.requireRole(request, Role.ADMIN, Role.TEACHER)
        );
    }
}
