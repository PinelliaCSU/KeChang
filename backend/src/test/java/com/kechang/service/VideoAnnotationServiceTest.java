package com.kechang.service;

import com.kechang.common.BusinessException;
import com.kechang.entity.Course;
import com.kechang.entity.CourseResource;
import com.kechang.mapper.CourseMapper;
import com.kechang.mapper.CourseResourceMapper;
import com.kechang.mapper.CourseStudentMapper;
import com.kechang.mapper.VideoAnnotationMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VideoAnnotationServiceTest {

    @Mock private VideoAnnotationMapper videoAnnotationMapper;
    @Mock private CourseResourceMapper courseResourceMapper;
    @Mock private CourseStudentMapper courseStudentMapper;
    @Mock private CourseMapper courseMapper;

    @InjectMocks
    private VideoAnnotationService videoAnnotationService;

    private CourseResource resource() {
        CourseResource resource = new CourseResource();
        resource.setId(1L);
        resource.setCourseId(5L);
        resource.setFileUrl("/uploads/courses/5/video.mp4");
        return resource;
    }

    private Course course(Long teacherId) {
        Course course = new Course();
        course.setId(5L);
        course.setTeacherId(teacherId);
        return course;
    }

    @Test
    void rejectsUnknownFileKeyInsteadOfFailOpen() {
        when(courseResourceMapper.selectOne(any())).thenReturn(null);

        assertThatThrownBy(() -> videoAnnotationService.list(7L, "/uploads/unknown.mp4"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权");
        verify(videoAnnotationMapper, never()).selectList(any());
    }

    @Test
    void enrolledStudentCanReadAnnotations() {
        when(courseResourceMapper.selectOne(any())).thenReturn(resource());
        when(courseMapper.selectById(5L)).thenReturn(course(99L));
        when(courseStudentMapper.selectCount(any())).thenReturn(1L);
        when(videoAnnotationMapper.selectList(any())).thenReturn(List.of());

        assertThat(videoAnnotationService.list(7L, "/uploads/courses/5/video.mp4")).isEmpty();
    }

    @Test
    void unenrolledStudentIsRejected() {
        when(courseResourceMapper.selectOne(any())).thenReturn(resource());
        when(courseMapper.selectById(5L)).thenReturn(course(99L));
        when(courseStudentMapper.selectCount(any())).thenReturn(0L);

        assertThatThrownBy(() -> videoAnnotationService.list(7L, "/uploads/courses/5/video.mp4"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("选修");
    }

    @Test
    void saveRejectsNullAnnotationItemWithBadRequest() {
        when(courseResourceMapper.selectOne(any())).thenReturn(resource());
        when(courseMapper.selectById(5L)).thenReturn(course(99L));
        when(courseStudentMapper.selectCount(any())).thenReturn(1L);
        java.util.List<java.util.Map<String, Object>> items = new java.util.ArrayList<>();
        items.add(null);

        assertThatThrownBy(() -> videoAnnotationService.save(7L, "/uploads/courses/5/video.mp4", items))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("格式不正确");
        verify(videoAnnotationMapper, never()).insert(any());
    }

    @Test
    void courseOwnerTeacherCanReadAnnotations() {
        when(courseResourceMapper.selectOne(any())).thenReturn(resource());
        when(courseMapper.selectById(5L)).thenReturn(course(7L));
        when(videoAnnotationMapper.selectList(any())).thenReturn(List.of());

        assertThat(videoAnnotationService.list(7L, "/uploads/courses/5/video.mp4")).isEmpty();
        verify(courseStudentMapper, never()).selectCount(any());
    }
}
