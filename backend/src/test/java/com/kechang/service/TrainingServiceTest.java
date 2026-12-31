package com.kechang.service;

import com.kechang.common.BusinessException;
import com.kechang.entity.AttachmentFile;
import com.kechang.entity.TrainingReport;
import com.kechang.entity.TrainingTask;
import com.kechang.mapper.AttachmentFileMapper;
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

    @InjectMocks
    private TrainingService trainingService;

    private TrainingTask task(LocalDateTime deadline) {
        TrainingTask task = new TrainingTask();
        task.setId(1L);
        task.setProjectId(2L);
        task.setDeadline(deadline);
        return task;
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
    void submitReportRejectsAfterDeadline() {
        when(taskMapper.selectById(1L)).thenReturn(task(LocalDateTime.now().minusHours(1)));

        assertThatThrownBy(() -> trainingService.submitReport(1L, 7L, "正文", null, null, null, null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("截止");
        verify(reportMapper, never()).selectOne(any());
    }

    @Test
    void editingContentOnlyKeepsExistingAttachment() {
        when(taskMapper.selectById(1L)).thenReturn(task(LocalDateTime.now().plusDays(1)));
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
