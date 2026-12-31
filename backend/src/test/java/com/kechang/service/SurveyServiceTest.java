package com.kechang.service;

import com.kechang.common.BusinessException;
import com.kechang.entity.Course;
import com.kechang.entity.Survey;
import com.kechang.dto.SurveyCreateDTO;
import com.kechang.mapper.CourseMapper;
import com.kechang.mapper.CourseStudentMapper;
import com.kechang.mapper.SurveyMapper;
import com.kechang.mapper.SurveyQuestionMapper;
import com.kechang.mapper.SurveyResponseMapper;
import com.kechang.mapper.SysUserMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SurveyServiceTest {

    @Mock private SurveyMapper surveyMapper;
    @Mock private SurveyQuestionMapper questionMapper;
    @Mock private SurveyResponseMapper responseMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private SysUserMapper userMapper;
    @Mock private CourseStudentMapper courseStudentMapper;

    @InjectMocks
    private SurveyService surveyService;

    @Test
    void otherTeacherCannotViewSurveyStatsOrRawResponses() {
        Survey survey = new Survey();
        survey.setId(3L);
        survey.setCreateBy(1L);
        when(surveyMapper.selectById(3L)).thenReturn(survey);

        assertThatThrownBy(() -> surveyService.getStats(3L, 2L, "ROLE_TEACHER"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("自己创建");
        assertThatThrownBy(() -> surveyService.getRawResponses(3L, 2L, "ROLE_TEACHER"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("自己创建");
        verify(responseMapper, never()).selectList(any());
    }

    @Test
    void adminCanViewAnySurveyStats() {
        Survey survey = new Survey();
        survey.setId(3L);
        survey.setCreateBy(1L);
        survey.setTitle("问卷");
        when(surveyMapper.selectById(3L)).thenReturn(survey);
        when(questionMapper.selectList(any())).thenReturn(java.util.List.of());
        when(responseMapper.selectList(any())).thenReturn(java.util.List.of());

        // admin role bypasses ownership and reaches normal stats computation
        assertThatCode(() -> surveyService.getStats(3L, 2L, "ROLE_ADMIN")).doesNotThrowAnyException();
    }

    @Test
    void teacherCannotCreateSurveyForAnotherTeachersCourse() {
        Course course = new Course();
        course.setId(5L);
        course.setTeacherId(1L);
        when(courseMapper.selectById(5L)).thenReturn(course);
        SurveyCreateDTO dto = new SurveyCreateDTO();
        dto.setTitle("跨课问卷");
        dto.setCourseId(5L);

        assertThatThrownBy(() -> surveyService.create(dto, 2L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("自己授课");
        verify(surveyMapper, never()).insert(any());
    }

    @Test
    void createRejectsEndDateBeforeStartDate() {
        Course course = new Course();
        course.setId(5L);
        course.setTeacherId(1L);
        when(courseMapper.selectById(5L)).thenReturn(course);
        SurveyCreateDTO dto = new SurveyCreateDTO();
        dto.setTitle("日期错误");
        dto.setCourseId(5L);
        dto.setStartDate(java.time.LocalDate.now().plusDays(5));
        dto.setEndDate(java.time.LocalDate.now());

        assertThatThrownBy(() -> surveyService.create(dto, 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("结束日期");
        verify(surveyMapper, never()).insert(any());
    }
}
