package org.example.studentaffairsmanagementsystem.catalog.service;

import org.example.studentaffairsmanagementsystem.catalog.entity.CatalogModels;
import org.example.studentaffairsmanagementsystem.catalog.repository.CatalogRepository;
import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.ValidationSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
public class CatalogService {
    private static final Set<String> COURSE_STATUS = Set.of("ACTIVE", "INACTIVE");
    private static final Set<String> TERM_STATUS = Set.of("PLANNED", "ACTIVE", "COMPLETED");

    private final CatalogRepository repository;

    public CatalogService(CatalogRepository repository) {
        this.repository = repository;
    }

    public List<CatalogModels.Course> courses() {
        return repository.findCourses();
    }

    @Transactional
    public long createCourse(String code, String name, BigDecimal credit) {
        validateCredit(credit);
        return repository.insertCourse(
                ValidationSupport.code(code, "课程编码"),
                ValidationSupport.requiredText(name, "课程名称"),
                credit
        );
    }

    @Transactional
    public void updateCourse(long id, String name, BigDecimal credit, String status) {
        validateCredit(credit);
        repository.updateCourse(
                id,
                ValidationSupport.requiredText(name, "课程名称"),
                credit,
                ValidationSupport.status(status, COURSE_STATUS, "课程状态")
        );
    }

    public List<CatalogModels.AcademicTerm> terms() {
        return repository.findTerms();
    }

    @Transactional
    public long createTerm(
            String code, String name, LocalDate start, LocalDate end, String status
    ) {
        validateTerm(start, end);
        return repository.insertTerm(
                ValidationSupport.code(code, "学期编码"),
                ValidationSupport.requiredText(name, "学期名称"),
                start,
                end,
                ValidationSupport.status(status, TERM_STATUS, "学期状态")
        );
    }

    @Transactional
    public void updateTerm(
            long id, String name, LocalDate start, LocalDate end, String status
    ) {
        validateTerm(start, end);
        repository.updateTerm(
                id,
                ValidationSupport.requiredText(name, "学期名称"),
                start,
                end,
                ValidationSupport.status(status, TERM_STATUS, "学期状态")
        );
    }

    private void validateCredit(BigDecimal credit) {
        if (credit == null || credit.compareTo(BigDecimal.ZERO) <= 0
                || credit.compareTo(new BigDecimal("99.9")) > 0) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "学分必须大于 0 且不超过 99.9");
        }
    }

    private void validateTerm(LocalDate start, LocalDate end) {
        if (start == null || end == null || !start.isBefore(end)) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "学期开始日期必须早于结束日期");
        }
    }
}
