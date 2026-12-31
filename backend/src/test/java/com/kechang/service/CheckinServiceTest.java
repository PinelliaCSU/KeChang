package com.kechang.service;

import com.kechang.common.BusinessException;
import com.kechang.entity.CheckinSession;
import com.kechang.entity.Course;
import com.kechang.mapper.CheckinRecordMapper;
import com.kechang.mapper.CheckinSessionMapper;
import com.kechang.mapper.CourseMapper;
import com.kechang.mapper.CourseStudentMapper;
import com.kechang.mapper.ParticipationPointMapper;
import com.kechang.mapper.StudentProfileMapper;
import com.kechang.mapper.SysUserMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckinServiceTest {

    @Mock private CheckinSessionMapper sessionMapper;
    @Mock private CheckinRecordMapper recordMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private CourseStudentMapper courseStudentMapper;
    @Mock private SysUserMapper sysUserMapper;
    @Mock private StudentProfileMapper studentProfileMapper;
    @Mock private ParticipationPointMapper pointMapper;

    @InjectMocks
    private CheckinService checkinService;

    private CheckinSession session() {
        CheckinSession session = new CheckinSession();
        session.setId(10L);
        session.setCourseId(5L);
        session.setCreateBy(1L);
        session.setStatus("ACTIVE");
        return session;
    }

    private Course course() {
        Course course = new Course();
        course.setId(5L);
        course.setTeacherId(1L);
        return course;
    }

    @Test
    void otherTeacherCannotViewSessionDetailOrStats() {
        when(sessionMapper.selectById(10L)).thenReturn(session());
        when(courseMapper.selectById(5L)).thenReturn(course());

        assertThatThrownBy(() -> checkinService.detail(10L, 2L, "ROLE_TEACHER"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("自己发起");
        assertThatThrownBy(() -> checkinService.stats(10L, 2L, "ROLE_TEACHER"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("自己发起");
        verify(recordMapper, never()).selectList(any());
    }

    @Test
    void unenrolledStudentCannotViewCourseRecordsOrSessionDetail() {
        when(courseStudentMapper.selectCount(any())).thenReturn(0L);

        assertThatThrownBy(() -> checkinService.courseRecords(5L, 7L, "ROLE_STUDENT", 1, 10))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("选修");
        verify(sessionMapper, never()).selectPage(any(), any());

        when(sessionMapper.selectById(10L)).thenReturn(session());
        when(courseMapper.selectById(5L)).thenReturn(course());
        assertThatThrownBy(() -> checkinService.detail(10L, 7L, "ROLE_STUDENT"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("选修");
    }
}
