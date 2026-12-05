package org.example.studentaffairsmanagementsystem.organization.service;

import org.example.studentaffairsmanagementsystem.common.BusinessException;
import org.example.studentaffairsmanagementsystem.common.ValidationSupport;
import org.example.studentaffairsmanagementsystem.organization.entity.OrganizationModels;
import org.example.studentaffairsmanagementsystem.organization.repository.OrganizationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class OrganizationService {
    private static final Set<String> ORGANIZATION_STATUS = Set.of("ACTIVE", "INACTIVE");
    private static final Set<String> STUDENT_STATUS = Set.of("ACTIVE", "INACTIVE", "GRADUATED");
    private static final Set<String> GENDERS = Set.of("FEMALE", "MALE", "UNSPECIFIED");

    private final OrganizationRepository repository;

    public OrganizationService(OrganizationRepository repository) {
        this.repository = repository;
    }

    public List<OrganizationModels.College> colleges() {
        return repository.findColleges();
    }

    @Transactional
    public long createCollege(String code, String name) {
        return repository.insertCollege(
                ValidationSupport.code(code, "学院编码"),
                ValidationSupport.requiredText(name, "学院名称")
        );
    }

    @Transactional
    public void updateCollege(long id, String name, String status) {
        repository.updateCollege(
                id,
                ValidationSupport.requiredText(name, "学院名称"),
                ValidationSupport.status(status, ORGANIZATION_STATUS, "学院状态")
        );
    }

    public List<OrganizationModels.Major> majors(Long collegeId) {
        return repository.findMajors(collegeId);
    }

    @Transactional
    public long createMajor(long collegeId, String code, String name) {
        requireActive("college", "college_id", collegeId, "学院不存在或未启用");
        return repository.insertMajor(
                collegeId,
                ValidationSupport.code(code, "专业编码"),
                ValidationSupport.requiredText(name, "专业名称")
        );
    }

    @Transactional
    public void updateMajor(long id, String name, String status) {
        repository.updateMajor(
                id,
                ValidationSupport.requiredText(name, "专业名称"),
                ValidationSupport.status(status, ORGANIZATION_STATUS, "专业状态")
        );
    }

    public List<OrganizationModels.ClassGroup> classes(Long majorId) {
        return repository.findClasses(majorId);
    }

    @Transactional
    public long createClass(long majorId, String code, String name, int entryYear) {
        requireActive("major", "major_id", majorId, "专业不存在或未启用");
        if (entryYear < 1900 || entryYear > 2155) {
            throw BusinessException.badRequest("VALIDATION_ERROR", "入学年份必须在 1900 至 2155 之间");
        }
        return repository.insertClass(
                majorId,
                ValidationSupport.code(code, "班级编码"),
                ValidationSupport.requiredText(name, "班级名称"),
                entryYear
        );
    }

    @Transactional
    public void updateClass(long id, String name, String status) {
        repository.updateClass(
                id,
                ValidationSupport.requiredText(name, "班级名称"),
                ValidationSupport.status(status, ORGANIZATION_STATUS, "班级状态")
        );
    }

    public List<OrganizationModels.Student> students(Long classId) {
        return repository.findStudents(classId);
    }

    public OrganizationModels.Student studentByUser(long userId) {
        return repository.findStudentByUser(userId)
                .orElseThrow(() -> BusinessException.notFound("学生资料不存在"));
    }

    @Transactional
    public long createStudent(long classId, String studentNo, String name, String gender) {
        requireActive("class_group", "class_id", classId, "班级不存在或未启用");
        return repository.insertStudent(
                classId,
                ValidationSupport.requiredText(studentNo, "学号"),
                ValidationSupport.requiredText(name, "学生姓名"),
                ValidationSupport.status(
                        gender == null ? "UNSPECIFIED" : gender, GENDERS, "性别"
                )
        );
    }

    @Transactional
    public void updateStudent(long id, String name, String gender, String status) {
        repository.updateStudent(
                id,
                ValidationSupport.requiredText(name, "学生姓名"),
                ValidationSupport.status(gender, GENDERS, "性别"),
                ValidationSupport.status(status, STUDENT_STATUS, "学生状态")
        );
    }

    public List<OrganizationModels.Teacher> teachers(Long collegeId) {
        return repository.findTeachers(collegeId);
    }

    public OrganizationModels.Teacher teacherByUser(long userId) {
        return repository.findTeacherByUser(userId)
                .orElseThrow(() -> BusinessException.notFound("教师资料不存在"));
    }

    @Transactional
    public long createTeacher(Long collegeId, String teacherNo, String name, String title) {
        if (collegeId != null) {
            requireActive("college", "college_id", collegeId, "学院不存在或未启用");
        }
        return repository.insertTeacher(
                collegeId,
                ValidationSupport.requiredText(teacherNo, "教师工号"),
                ValidationSupport.requiredText(name, "教师姓名"),
                title == null || title.isBlank() ? null : title.trim()
        );
    }

    @Transactional
    public void updateTeacher(long id, String name, String title, String status) {
        repository.updateTeacher(
                id,
                ValidationSupport.requiredText(name, "教师姓名"),
                title == null || title.isBlank() ? null : title.trim(),
                ValidationSupport.status(status, ORGANIZATION_STATUS, "教师状态")
        );
    }

    private void requireActive(String table, String idColumn, long id, String message) {
        if (!repository.activeExists(table, idColumn, id)) {
            throw BusinessException.badRequest("REFERENCE_INVALID", message);
        }
    }
}
