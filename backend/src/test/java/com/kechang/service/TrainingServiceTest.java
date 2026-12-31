package com.kechang.service;

import com.kechang.common.BusinessException;
import com.kechang.entity.AttachmentFile;
import com.kechang.entity.TrainingProject;
import com.kechang.entity.TrainingReport;
import com.kechang.entity.TrainingTask;
import com.kechang.mapper.AttachmentFileMapper;
import com.kechang.mapper.TrainingProjectMapper;
import com.kechang.mapper.TrainingReportMapper;
import com.kechang.mapper.TrainingTaskMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrainingServiceTest {

    @Mock private TrainingTaskMapper taskMapper;
    @Mock private TrainingReportMapper reportMapper;
    @Mock private AttachmentFileMapper attachmentFileMapper;
    @Mock private TrainingProjectMapper projectMapper;

    @InjectMocks
    private TrainingService trainingService;

    private TrainingTask task(LocalDateTime deadline) {
        TrainingTask task = new TrainingTask();
        task.setId(1L);
        task.setProjectId(2L);
        task.setDeadline(deadline);
        task.setIsDeleted(0);
        return task;
    }

    private TrainingProject activeProject() {
        TrainingProject project = new TrainingProject();
        project.setId(2L);
        project.setCreateBy(1L);
        project.setIsDeleted(0);
        return project;
    }

    private TrainingReport existingReport() {
        TrainingReport report = new TrainingReport();
        report.setId(5L);
        report.setTaskId(1L);
        report.setStudentId(7L);
        report.setReportContent("旧正文");
        report.setAttachmentUrl("/uploads/common/old.pdf");
        report.setStatus("待批改");
        return report;
    }

    @Test
    void studentTaskAttachmentsStaySeparateFromOwnReportAttachments() {
        TrainingTask task = task(LocalDateTime.now().plusDays(1));
        TrainingReport report = existingReport();
        AttachmentFile teacherAtt = new AttachmentFile();
        teacherAtt.setId(1L);
        teacherAtt.setFileUrl("/uploads/common/teacher-task.pdf");
        teacherAtt.setFileName("teacher-task.pdf");
        AttachmentFile reportAtt = new AttachmentFile();
        reportAtt.setId(2L);
        reportAtt.setFileUrl("/uploads/common/my-report.pdf");
        reportAtt.setFileName("my-report.pdf");
        when(reportMapper.selectOne(any())).thenReturn(report);
        when(attachmentFileMapper.selectList(any())).thenReturn(List.of(teacherAtt), List.of(reportAtt));

        org.springframework.test.util.ReflectionTestUtils.invokeMethod(trainingService, "fillTaskExtra", task, 7L, true);

        assertThat(task.getAttachments()).extracting(AttachmentFile::getFileUrl)
                .containsExactly("/uploads/common/teacher-task.pdf");
        assertThat(task.getMyReportAttachments()).extracting(AttachmentFile::getFileUrl)
                .containsExactly("/uploads/common/my-report.pdf");
    }

    @Test
    void submitReportRejectsAfterDeadline() {
        when(taskMapper.selectById(1L)).thenReturn(task(LocalDateTime.now().minusHours(1)));
        when(projectMapper.selectById(2L)).thenReturn(activeProject());

        assertThatThrownBy(() -> trainingService.submitReport(1L, 7L, "正文", null, null, null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("截止");
        verify(reportMapper, never()).selectOne(any());
    }

    @Test
    void submitReportRejectsDeletedTask() {
        TrainingTask deleted = task(LocalDateTime.now().plusDays(1));
        deleted.setIsDeleted(1);
        when(taskMapper.selectById(1L)).thenReturn(deleted);

        assertThatThrownBy(() -> trainingService.submitReport(1L, 7L, "正文", null, null, null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("已删除");
        verify(reportMapper, never()).selectOne(any());
    }

    @Test
    void submitReportRejectsTaskUnderMissingOrDeletedProject() {
        when(taskMapper.selectById(1L)).thenReturn(task(LocalDateTime.now().plusDays(1)));
        when(projectMapper.selectById(2L)).thenReturn(null);

        assertThatThrownBy(() -> trainingService.submitReport(1L, 7L, "正文", null, null, null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("实训项目");
        verify(reportMapper, never()).selectOne(any());
    }

    @Test
    void editingContentOnlyKeepsExistingAttachment() {
        when(taskMapper.selectById(1L)).thenReturn(task(LocalDateTime.now().plusDays(1)));
        when(projectMapper.selectById(2L)).thenReturn(activeProject());
        TrainingReport report = existingReport();
        when(reportMapper.selectOne(any())).thenReturn(report);

        trainingService.submitReport(1L, 7L, "仅修改正文", null, null, null, null);

        ArgumentCaptor<TrainingReport> captor = ArgumentCaptor.forClass(TrainingReport.class);
        verify(reportMapper).updateById(captor.capture());
        assertThat(captor.getValue().getReportContent()).isEqualTo("仅修改正文");
        assertThat(captor.getValue().getAttachmentUrl()).isEqualTo("/uploads/common/old.pdf");
        verify(attachmentFileMapper, never()).delete(any());
        verify(attachmentFileMapper, never()).insert(any());
    }

    @Test
    void submittingNewAttachmentListReplacesOldFiles() {
        when(taskMapper.selectById(1L)).thenReturn(task(LocalDateTime.now().plusDays(1)));
        when(projectMapper.selectById(2L)).thenReturn(activeProject());
        TrainingReport report = existingReport();
        when(reportMapper.selectOne(any())).thenReturn(report);

        trainingService.submitReport(1L, 7L, "更新附件", "/uploads/common/new.pdf",
                List.of("/uploads/common/new.pdf"), List.of("new.pdf"), List.of(12L));

        verify(attachmentFileMapper).delete(any());
        ArgumentCaptor<AttachmentFile> captor = ArgumentCaptor.forClass(AttachmentFile.class);
        verify(attachmentFileMapper).insert(captor.capture());
        assertThat(captor.getValue().getFileUrl()).isEqualTo("/uploads/common/new.pdf");
        assertThat(report.getAttachmentUrl()).isEqualTo("/uploads/common/new.pdf");
    }
}
