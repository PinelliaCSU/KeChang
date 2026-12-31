package com.kechang.controller;

import com.kechang.common.BusinessException;
import com.kechang.entity.Assignment;
import com.kechang.entity.AssignmentSubmit;
import com.kechang.entity.AttachmentFile;
import com.kechang.entity.Course;
import com.kechang.entity.CourseResource;
import com.kechang.entity.StudentMaterial;
import com.kechang.entity.TrainingProject;
import com.kechang.entity.TrainingReport;
import com.kechang.entity.TrainingTask;
import com.kechang.mapper.AssignmentMapper;
import com.kechang.mapper.AssignmentSubmitMapper;
import com.kechang.mapper.AttachmentFileMapper;
import com.kechang.mapper.CourseMapper;
import com.kechang.mapper.CourseResourceMapper;
import com.kechang.mapper.CourseStudentMapper;
import com.kechang.mapper.StudentMaterialMapper;
import com.kechang.mapper.TrainingMaterialMapper;
import com.kechang.mapper.TrainingProjectMapper;
import com.kechang.mapper.TrainingReportMapper;
import com.kechang.mapper.TrainingTaskMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FileAccessControllerTest {

    @Mock private CourseResourceMapper courseResourceMapper;
    @Mock private AttachmentFileMapper attachmentFileMapper;
    @Mock private AssignmentMapper assignmentMapper;
    @Mock private AssignmentSubmitMapper assignmentSubmitMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private CourseStudentMapper courseStudentMapper;
    @Mock private StudentMaterialMapper studentMaterialMapper;
    @Mock private TrainingMaterialMapper trainingMaterialMapper;
    @Mock private TrainingProjectMapper trainingProjectMapper;
    @Mock private TrainingTaskMapper trainingTaskMapper;
    @Mock private TrainingReportMapper trainingReportMapper;

    @InjectMocks
    private FileAccessController controller;

    private void authorize(String url, Long userId, String role) {
        ReflectionTestUtils.invokeMethod(controller, "authorize", url, userId, role);
    }

    private Course course() {
        Course course = new Course();
        course.setId(2L);
        course.setTeacherId(1L);
        course.setIsDeleted(0);
        return course;
    }

    @Test
    void commonUploadAllowsAuthenticatedUsers() {
        assertThatCode(() -> authorize("/uploads/common/uuid-image.png", 99L, "ROLE_STUDENT"))
                .doesNotThrowAnyException();
        assertThatCode(() -> authorize("/uploads/common/uuid-doc.docx", 1L, "ROLE_TEACHER"))
                .doesNotThrowAnyException();
    }

    @Test
    void otherStudentCannotReadPersonalMaterial() {
        StudentMaterial material = new StudentMaterial();
        material.setStudentId(7L);
        material.setFileUrl("/uploads/common/personal.pdf");
        when(studentMaterialMapper.selectOne(any())).thenReturn(material);

        assertThatThrownBy(() -> authorize("/uploads/common/personal.pdf", 99L, "ROLE_STUDENT"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("自己的学习资料");
    }

    @Test
    void classmateCanReadTeacherSharedExcellentHomeworkAttachment() {
        AttachmentFile attachment = new AttachmentFile();
        attachment.setTargetType("FEEDBACK_SUBMIT");
        attachment.setTargetId(5L);
        attachment.setFileUrl("/uploads/feedback/5/annotated.pdf");
        AssignmentSubmit submit = new AssignmentSubmit();
        submit.setId(5L);
        submit.setAssignmentId(3L);
        submit.setStudentId(7L);
        submit.setIsExcellent(Boolean.TRUE);
        Assignment assignment = new Assignment();
        assignment.setId(3L);
        assignment.setCourseId(2L);

        when(attachmentFileMapper.selectOne(any())).thenReturn(attachment);
        when(assignmentSubmitMapper.selectById(5L)).thenReturn(submit);
        when(assignmentMapper.selectById(3L)).thenReturn(assignment);
        when(courseMapper.selectById(2L)).thenReturn(course());
        when(courseStudentMapper.selectCount(any())).thenReturn(1L);

        assertThatCode(() -> authorize("/uploads/feedback/5/annotated.pdf", 99L, "ROLE_STUDENT"))
                .doesNotThrowAnyException();
    }

    @Test
    void classmateCannotReadNonExcellentSubmissionAttachment() {
        AttachmentFile attachment = new AttachmentFile();
        attachment.setTargetType("SUBMIT");
        attachment.setTargetId(5L);
        attachment.setFileUrl("/uploads/common/private.pdf");
        AssignmentSubmit submit = new AssignmentSubmit();
        submit.setId(5L);
        submit.setAssignmentId(3L);
        submit.setStudentId(7L);
        submit.setIsExcellent(Boolean.FALSE);

        Assignment assignment = new Assignment();
        assignment.setId(3L);
        assignment.setCourseId(2L);
        when(attachmentFileMapper.selectOne(any())).thenReturn(attachment);
        when(assignmentSubmitMapper.selectById(5L)).thenReturn(submit);
        when(assignmentMapper.selectById(3L)).thenReturn(assignment);

        assertThatThrownBy(() -> authorize("/uploads/common/private.pdf", 99L, "ROLE_STUDENT"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("自己的作业附件");
    }

    @Test
    void previewPageImagesAuthorizeThroughTheirSourceResource() {
        CourseResource resource = new CourseResource();
        resource.setCourseId(2L);
        resource.setFileUrl("/uploads/courses/2/uuid-name.docx");
        when(courseResourceMapper.selectList(any())).thenReturn(List.of(resource));
        when(courseMapper.selectById(2L)).thenReturn(course());
        when(courseStudentMapper.selectCount(any())).thenReturn(1L);

        assertThatCode(() -> authorize("/uploads/previews/pages/uuid-name_preview/page-1.png", 99L, "ROLE_STUDENT"))
                .doesNotThrowAnyException();
    }

    @Test
    void trainingReportAttachmentOnlyVisibleToSubmitterOrProjectOwner() {
        AttachmentFile attachment = new AttachmentFile();
        attachment.setTargetType("REPORT");
        attachment.setTargetId(5L);
        attachment.setFileUrl("/uploads/common/report.pdf");
        TrainingReport report = new TrainingReport();
        report.setId(5L);
        report.setTaskId(8L);
        report.setStudentId(7L);
        TrainingTask task = new TrainingTask();
        task.setId(8L);
        task.setProjectId(9L);
        TrainingProject project = new TrainingProject();
        project.setId(9L);
        project.setCreateBy(1L);

        when(attachmentFileMapper.selectOne(any())).thenReturn(attachment);
        when(trainingReportMapper.selectById(5L)).thenReturn(report);
        when(trainingTaskMapper.selectById(8L)).thenReturn(task);
        when(trainingProjectMapper.selectById(9L)).thenReturn(project);

        assertThatCode(() -> authorize("/uploads/common/report.pdf", 7L, "ROLE_STUDENT"))
                .doesNotThrowAnyException();
        assertThatCode(() -> authorize("/uploads/common/report.pdf", 1L, "ROLE_TEACHER"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> authorize("/uploads/common/report.pdf", 99L, "ROLE_STUDENT"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("自己的实训报告附件");
    }

    @Test
    void trainingMaterialUsesProjectOwnershipForTeachers() {
        com.kechang.entity.TrainingMaterial material = new com.kechang.entity.TrainingMaterial();
        material.setProjectId(9L);
        material.setFileUrl("/uploads/common/training.pdf");
        TrainingProject project = new TrainingProject();
        project.setId(9L);
        project.setCreateBy(1L);
        when(trainingMaterialMapper.selectOne(any())).thenReturn(material);
        when(trainingProjectMapper.selectById(9L)).thenReturn(project);

        assertThatCode(() -> authorize("/uploads/common/training.pdf", 99L, "ROLE_STUDENT"))
                .doesNotThrowAnyException();
        assertThatCode(() -> authorize("/uploads/common/training.pdf", 1L, "ROLE_TEACHER"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> authorize("/uploads/common/training.pdf", 2L, "ROLE_TEACHER"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权访问该实训项目");
    }
}
