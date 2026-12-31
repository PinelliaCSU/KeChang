package com.kechang.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kechang.common.BusinessException;
import com.kechang.entity.Course;
import com.kechang.entity.CourseResource;
import com.kechang.entity.DocumentAnnotation;
import com.kechang.mapper.CourseMapper;
import com.kechang.mapper.CourseResourceMapper;
import com.kechang.mapper.CourseStudentMapper;
import com.kechang.mapper.DocumentAnnotationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentAnnotationServiceTest {

    @Mock private DocumentAnnotationMapper annotationMapper;
    @Mock private CourseResourceMapper courseResourceMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private CourseStudentMapper courseStudentMapper;

    private DocumentAnnotationService service;

    @BeforeEach
    void setUp() {
        service = new DocumentAnnotationService(annotationMapper, courseResourceMapper, courseMapper,
                courseStudentMapper, new ObjectMapper());
    }

    private CourseResource resource(String type) {
        CourseResource resource = new CourseResource();
        resource.setId(9L);
        resource.setCourseId(5L);
        resource.setResourceType(type);
        return resource;
    }

    private Course course() {
        Course course = new Course();
        course.setId(5L);
        course.setTeacherId(1L);
        course.setIsDeleted(0);
        return course;
    }

    @Test
    void unenrolledStudentCannotReadOrSaveDocumentAnnotations() {
        when(courseResourceMapper.selectById(9L)).thenReturn(resource("PDF"));
        when(courseMapper.selectById(5L)).thenReturn(course());
        when(courseStudentMapper.selectCount(any())).thenReturn(0L);

        assertThatThrownBy(() -> service.list(9L, 7L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("选修");
        assertThatThrownBy(() -> service.save(9L, 7L, List.of(Map.of("page", 1, "text", "x"))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("选修");
        verify(annotationMapper, never()).insert(any());
    }

    @Test
    void enrolledStudentCanSaveNewAnnotations() {
        when(courseResourceMapper.selectById(9L)).thenReturn(resource("PDF"));
        when(courseMapper.selectById(5L)).thenReturn(course());
        when(courseStudentMapper.selectCount(any())).thenReturn(1L);
        when(annotationMapper.selectOne(any())).thenReturn(null);

        service.save(9L, 7L, List.of(Map.of("page", 2, "type", "text", "text", "重点")));

        ArgumentCaptor<DocumentAnnotation> captor = ArgumentCaptor.forClass(DocumentAnnotation.class);
        verify(annotationMapper).insert(captor.capture());
        DocumentAnnotation saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(7L);
        assertThat(saved.getResourceId()).isEqualTo(9L);
        assertThat(saved.getAnnotationsJson()).contains("重点").contains("\"page\":2");
    }

    @Test
    void existingAnnotationsAreUpdatedInsteadOfDuplicated() {
        when(courseResourceMapper.selectById(9L)).thenReturn(resource("DOCX"));
        when(courseMapper.selectById(5L)).thenReturn(course());
        when(courseStudentMapper.selectCount(any())).thenReturn(1L);
        DocumentAnnotation exist = new DocumentAnnotation();
        exist.setId(3L);
        exist.setUserId(7L);
        exist.setResourceId(9L);
        exist.setAnnotationsJson("[]");
        when(annotationMapper.selectOne(any())).thenReturn(exist);

        service.save(9L, 7L, List.of(Map.of("page", 1, "text", "更新")));

        verify(annotationMapper, never()).insert(any());
        verify(annotationMapper).updateById(exist);
        assertThat(exist.getAnnotationsJson()).contains("更新");
    }

    @Test
    void courseOwnerTeacherCanSaveAndListOwnAnnotations() {
        when(courseResourceMapper.selectById(9L)).thenReturn(resource("PDF"));
        when(courseMapper.selectById(5L)).thenReturn(course());
        DocumentAnnotation record = new DocumentAnnotation();
        record.setAnnotationsJson("[{\"page\":1,\"text\":\"教师批注\"}]");
        when(annotationMapper.selectOne(any())).thenReturn(record);

        List<Map<String, Object>> marks = service.list(9L, 1L);
        assertThat(marks).hasSize(1);
        assertThat(marks.get(0).get("text")).isEqualTo("教师批注");
        verify(courseStudentMapper, never()).selectCount(any());

        service.save(9L, 1L, List.of(Map.of("page", 1, "text", "教师批注")));
        verify(annotationMapper).updateById(record);
    }

    @Test
    void videoResourceIsDirectedToVideoAnnotationApi() {
        when(courseResourceMapper.selectById(9L)).thenReturn(resource("VIDEO"));
        assertThatThrownBy(() -> service.save(9L, 7L, List.of()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("视频");
    }

    @Test
    void nullMarkIsRejectedWithBadRequest() {
        when(courseResourceMapper.selectById(9L)).thenReturn(resource("PDF"));
        when(courseMapper.selectById(5L)).thenReturn(course());
        when(courseStudentMapper.selectCount(any())).thenReturn(1L);
        java.util.List<Map<String, Object>> marks = new java.util.ArrayList<>();
        marks.add(null);

        assertThatThrownBy(() -> service.save(9L, 7L, marks))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("空项");
    }
}
