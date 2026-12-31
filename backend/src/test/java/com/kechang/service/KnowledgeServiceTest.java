package com.kechang.service;

import com.kechang.common.BusinessException;
import com.kechang.entity.Course;
import com.kechang.entity.LearningNote;
import com.kechang.entity.StudentMaterial;
import com.kechang.mapper.CourseMapper;
import com.kechang.mapper.KnowledgeArticleMapper;
import com.kechang.mapper.LearningNoteMapper;
import com.kechang.mapper.StudentMaterialMapper;
import com.kechang.mapper.StudentWrongQuestionMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KnowledgeServiceTest {

    @Mock private KnowledgeArticleMapper articleMapper;
    @Mock private LearningNoteMapper noteMapper;
    @Mock private StudentMaterialMapper materialMapper;
    @Mock private StudentWrongQuestionMapper wrongQuestionMapper;
    @Mock private CourseMapper courseMapper;

    @InjectMocks
    private KnowledgeService knowledgeService;

    private LearningNote existingNote() {
        LearningNote note = new LearningNote();
        note.setId(1L);
        note.setStudentId(7L);
        note.setTitle("原标题");
        note.setIsPublic(0);
        return note;
    }

    @Test
    void updateNoteRejectsOtherStudentAndNeverPersistsChanges() {
        when(noteMapper.selectById(1L)).thenReturn(existingNote());
        LearningNote request = new LearningNote();
        request.setTitle("被篡改");
        request.setContent("hacked");
        request.setIsPublic(1);

        assertThatThrownBy(() -> knowledgeService.updateNote(1L, request, 99L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权");
        verify(noteMapper, never()).updateById(any());
    }

    @Test
    void updateNoteByOwnerCannotOverwriteOwnershipFields() {
        when(noteMapper.selectById(1L)).thenReturn(existingNote());
        LearningNote request = new LearningNote();
        request.setStudentId(99L);
        request.setTitle("新标题");
        request.setContent("新内容");
        request.setIsPublic(1);

        knowledgeService.updateNote(1L, request, 7L);

        ArgumentCaptor<LearningNote> captor = ArgumentCaptor.forClass(LearningNote.class);
        verify(noteMapper).updateById(captor.capture());
        LearningNote saved = captor.getValue();
        assertThat(saved.getId()).isEqualTo(1L);
        assertThat(saved.getStudentId()).isNull();
        assertThat(saved.getTitle()).isEqualTo("新标题");
        assertThat(saved.getIsPublic()).isEqualTo(1);
    }

    @Test
    void deleteAndTogglePublicRejectNonOwner() {
        when(noteMapper.selectById(1L)).thenReturn(existingNote());

        assertThatThrownBy(() -> knowledgeService.deleteNote(1L, 99L))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> knowledgeService.togglePublic(1L, 99L))
                .isInstanceOf(BusinessException.class);

        verify(noteMapper, never()).deleteById(any(Long.class));
        verify(noteMapper, never()).updateById(any());
    }

    @Test
    void togglePublicByOwnerFlipsFlag() {
        LearningNote note = existingNote();
        when(noteMapper.selectById(1L)).thenReturn(note);

        knowledgeService.togglePublic(1L, 7L);

        assertThat(note.getIsPublic()).isEqualTo(1);
        verify(noteMapper).updateById(note);
    }

    @Test
    void createNoteRejectsBlankTitle() {
        LearningNote note = new LearningNote();
        note.setTitle("   ");
        note.setContent("x");

        assertThatThrownBy(() -> knowledgeService.createNote(note))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("标题");
        verify(noteMapper, never()).insert(any());
    }

    @Test
    void createMaterialRejectsNonExistingCourse() {
        StudentMaterial material = new StudentMaterial();
        material.setTitle("资料");
        material.setCourseId(999L);
        when(courseMapper.selectById(999L)).thenReturn(null);

        assertThatThrownBy(() -> knowledgeService.createMaterial(material))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("课程");
        verify(materialMapper, never()).insert(any());
    }

    @Test
    void createMaterialAcceptsExistingCourse() {
        StudentMaterial material = new StudentMaterial();
        material.setTitle("资料");
        material.setCourseId(5L);
        Course course = new Course();
        course.setId(5L);
        course.setIsDeleted(0);
        when(courseMapper.selectById(5L)).thenReturn(course);

        knowledgeService.createMaterial(material);

        verify(materialMapper).insert(material);
    }
}
