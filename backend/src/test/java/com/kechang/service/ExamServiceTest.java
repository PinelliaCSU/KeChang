package com.kechang.service;

import com.kechang.common.BusinessException;
import com.kechang.dto.ExamSubmitDTO;
import com.kechang.entity.Exam;
import com.kechang.entity.ExamPaper;
import com.kechang.entity.ExamPaperQuestion;
import com.kechang.entity.ExamRecord;
import com.kechang.entity.Question;
import com.kechang.mapper.CourseMapper;
import com.kechang.mapper.CourseStudentMapper;
import com.kechang.mapper.ExamMapper;
import com.kechang.mapper.ExamPaperMapper;
import com.kechang.mapper.ExamPaperQuestionMapper;
import com.kechang.mapper.ExamRecordAnswerMapper;
import com.kechang.mapper.ExamRecordMapper;
import com.kechang.mapper.QuestionMapper;
import com.kechang.mapper.SysUserMapper;
import com.kechang.vo.ExamListVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExamServiceTest {

    @Mock private QuestionMapper questionMapper;
    @Mock private ExamPaperMapper paperMapper;
    @Mock private ExamPaperQuestionMapper paperQuestionMapper;
    @Mock private ExamMapper examMapper;
    @Mock private ExamRecordMapper recordMapper;
    @Mock private ExamRecordAnswerMapper answerMapper;
    @Mock private SysUserMapper userMapper;
    @Mock private CourseMapper courseMapper;
    @Mock private CourseStudentMapper courseStudentMapper;
    @Mock private GradeService gradeService;
    @Mock private NotificationService notificationService;
    @Mock private OperationLogService operationLogService;
    @Mock private BailianApiService bailianApiService;
    @Mock private KnowledgeService knowledgeService;
    @Mock private CodeExecutionService codeExecutionService;

    @InjectMocks
    private ExamService examService;

    private Exam activeExam() {
        Exam exam = new Exam();
        exam.setId(1L);
        exam.setPaperId(10L);
        exam.setCourseId(5L);
        exam.setExamName("测试考试");
        exam.setStartTime(LocalDateTime.now().minusHours(1));
        exam.setEndTime(LocalDateTime.now().plusHours(1));
        exam.setDuration(60);
        return exam;
    }

    private ExamRecord record(LocalDateTime startTime) {
        ExamRecord record = new ExamRecord();
        record.setId(100L);
        record.setExamId(1L);
        record.setStudentId(7L);
        record.setStartTime(startTime);
        record.setIsSubmitted(0);
        return record;
    }

    private ExamPaper paper(double totalScore, double passScore) {
        ExamPaper paper = new ExamPaper();
        paper.setId(10L);
        paper.setCourseId(5L);
        paper.setTotalScore(totalScore);
        paper.setPassScore(passScore);
        return paper;
    }

    private ExamPaperQuestion paperQuestion(long questionId, double score) {
        ExamPaperQuestion pq = new ExamPaperQuestion();
        pq.setPaperId(10L);
        pq.setQuestionId(questionId);
        pq.setQuestionScore(score);
        return pq;
    }

    private Question question(long id, String type, String options, String answer) {
        Question q = new Question();
        q.setId(id);
        q.setQuestionType(type);
        q.setOptions(options);
        q.setAnswer(answer);
        q.setScore(10.0);
        return q;
    }

    private ExamSubmitDTO.AnswerItem answer(long questionId, String text) {
        ExamSubmitDTO.AnswerItem item = new ExamSubmitDTO.AnswerItem();
        item.setQuestionId(questionId);
        item.setAnswer(text);
        return item;
    }

    private void stubEnrollmentAndRecord(ExamRecord record) {
        when(examMapper.selectById(1L)).thenReturn(activeExam());
        when(courseStudentMapper.selectCount(any())).thenReturn(1L);
        when(recordMapper.selectOne(any())).thenReturn(record);
    }

    @Test
    void submitRejectsDuplicateQuestionIds() {
        stubEnrollmentAndRecord(record(LocalDateTime.now().minusMinutes(5)));
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(paperQuestion(21L, 10.0)));
        lenient().when(questionMapper.selectById(21L)).thenReturn(question(21L, "SINGLE", "[\"A\",\"B\"]", "A"));

        ExamSubmitDTO dto = new ExamSubmitDTO();
        dto.setAnswers(List.of(answer(21L, "A"), answer(21L, "A")));

        assertThatThrownBy(() -> examService.submitExam(1L, 7L, dto))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("重复");
        verify(answerMapper, never()).insert(any());
        verify(recordMapper, never()).updateById(any());
    }

    @Test
    void submitClampsTotalToPaperFullScoreInsteadOfHundred() {
        ExamRecord record = record(LocalDateTime.now().minusMinutes(5));
        stubEnrollmentAndRecord(record);
        ExamPaperQuestion pq = paperQuestion(21L, 50.0);
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(pq));
        lenient().when(paperQuestionMapper.selectOne(any())).thenReturn(pq);
        when(questionMapper.selectById(21L)).thenReturn(question(21L, "SINGLE", "[\"A\",\"B\"]", "A"));
        when(paperMapper.selectById(10L)).thenReturn(paper(30.0, 18.0));

        ExamSubmitDTO dto = new ExamSubmitDTO();
        dto.setAnswers(List.of(answer(21L, "A")));

        examService.submitExam(1L, 7L, dto);

        assertThat(record.getTotalScore()).isEqualTo(30.0);
        assertThat(record.getPassStatus()).isEqualTo(1);
        verify(answerMapper).insert(any());
        verify(recordMapper).updateById(eq(record));
    }

    @Test
    void submitLeavesScorePendingWhenPaperHasEssayEvenIfOmittedFromRequest() {
        ExamRecord record = record(LocalDateTime.now().minusMinutes(5));
        stubEnrollmentAndRecord(record);
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of(
                paperQuestion(21L, 40.0), paperQuestion(22L, 60.0)));
        when(questionMapper.selectById(21L)).thenReturn(question(21L, "SINGLE", "[\"A\",\"B\"]", "A"));
        when(questionMapper.selectById(22L)).thenReturn(question(22L, "ESSAY", null, "参考答案"));
        when(paperMapper.selectById(10L)).thenReturn(paper(100.0, 60.0));

        ExamSubmitDTO dto = new ExamSubmitDTO();
        dto.setAnswers(List.of(answer(21L, "A")));

        examService.submitExam(1L, 7L, dto);

        assertThat(record.getTotalScore()).isNull();
        assertThat(record.getPassStatus()).isNull();
    }

    @Test
    void submitRejectsWhenDurationExceededBeyondGrace() {
        stubEnrollmentAndRecord(record(LocalDateTime.now().minusMinutes(60).minusSeconds(30)));
        lenient().when(paperQuestionMapper.selectList(any())).thenReturn(List.of());

        ExamSubmitDTO dto = new ExamSubmitDTO();
        dto.setAnswers(List.of());

        assertThatThrownBy(() -> examService.submitExam(1L, 7L, dto))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("超过规定时长");
        verify(answerMapper, never()).insert(any());
    }

    @Test
    void submitAcceptsAutoSubmitWithinGracePeriod() {
        ExamRecord record = record(LocalDateTime.now().minusMinutes(60).minusSeconds(1));
        stubEnrollmentAndRecord(record);
        when(paperQuestionMapper.selectList(any())).thenReturn(List.of());
        when(paperMapper.selectById(10L)).thenReturn(paper(100.0, 60.0));

        ExamSubmitDTO dto = new ExamSubmitDTO();
        dto.setAnswers(List.of());

        examService.submitExam(1L, 7L, dto);

        assertThat(record.getIsSubmitted()).isEqualTo(1);
        assertThat(record.getTotalScore()).isEqualTo(0.0);
    }

    @Test
    void markSubjectiveBatchTreatsNullScoreAsZeroButRejectsNegativeOrOverflow() {
        ExamRecord record = record(LocalDateTime.now().minusMinutes(5));
        record.setId(100L);
        record.setIsSubmitted(1);
        Exam exam = activeExam();
        com.kechang.entity.Course course = new com.kechang.entity.Course();
        course.setId(5L);
        course.setTeacherId(1L);
        course.setIsDeleted(0);
        com.kechang.entity.ExamRecordAnswer answer = new com.kechang.entity.ExamRecordAnswer();
        answer.setId(1L);
        answer.setRecordId(100L);
        answer.setQuestionId(21L);
        answer.setScore(10.0);
        com.kechang.entity.ExamPaperQuestion pq = paperQuestion(21L, 10.0);

        when(recordMapper.selectById(100L)).thenReturn(record);
        when(examMapper.selectById(1L)).thenReturn(exam);
        when(courseMapper.selectById(5L)).thenReturn(course);
        when(answerMapper.selectList(any())).thenReturn(List.of(answer));
        lenient().when(paperQuestionMapper.selectOne(any())).thenReturn(pq);
        lenient().when(paperMapper.selectById(10L)).thenReturn(paper(100.0, 60.0));

        java.util.Map<String, Double> nullScores = new java.util.HashMap<>();
        nullScores.put("21", null);
        examService.markSubjectiveBatch(100L, nullScores, 1L);
        assertThat(answer.getScore()).isEqualTo(0.0);
        assertThat(record.getTotalScore()).isEqualTo(0.0);

        java.util.Map<String, Double> overScores = new java.util.HashMap<>();
        overScores.put("21", 11.0);
        assertThatThrownBy(() -> examService.markSubjectiveBatch(100L, overScores, 1L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("分数必须");
    }

    @Test
    void studentCannotReadExamDetailOfUnenrolledCourse() {
        when(examMapper.selectById(1L)).thenReturn(activeExam());
        when(courseStudentMapper.selectCount(any())).thenReturn(0L);
        assertThatThrownBy(() -> examService.getExamDetail(1L, 7L, "ROLE_STUDENT"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("加入课程");
    }

    @Test
    void otherTeacherCannotDeletePaperOrEditQuestion() {
        com.kechang.entity.ExamPaper paper = paper(100.0, 60.0);
        paper.setCreateBy(1L);
        com.kechang.entity.Course course = new com.kechang.entity.Course();
        course.setId(5L);
        course.setTeacherId(1L);
        course.setIsDeleted(0);
        when(paperMapper.selectById(10L)).thenReturn(paper);
        when(courseMapper.selectById(5L)).thenReturn(course);
        assertThatThrownBy(() -> examService.deletePaper(10L, 2L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("只能管理自己课程");
        verify(paperMapper, never()).deleteById(any(Long.class));

        Question q = question(21L, "SINGLE", "[\"A\"]", "A");
        q.setCreateBy(1L);
        when(questionMapper.selectById(21L)).thenReturn(q);
        assertThatThrownBy(() -> examService.updateQuestion(21L, new Question(), 2L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("只能编辑自己");
        verify(questionMapper, never()).updateById(any());
    }

    @Test
    void studentFilterKeyMatchesFrontendStatusGroups() {
        LocalDateTime now = LocalDateTime.now();
        ExamListVO pending = new ExamListVO();
        pending.setSubmitted(0);
        pending.setStartTime(now.plusHours(1));
        pending.setEndTime(now.plusHours(2));
        assertThat(ExamService.studentFilterKey(pending, now)).isEqualTo("pending");

        ExamListVO ongoing = new ExamListVO();
        ongoing.setSubmitted(0);
        ongoing.setStartTime(now.minusHours(1));
        ongoing.setEndTime(now.plusHours(1));
        assertThat(ExamService.studentFilterKey(ongoing, now)).isEqualTo("ongoing");

        ExamListVO ended = new ExamListVO();
        ended.setSubmitted(0);
        ended.setStartTime(now.minusHours(2));
        ended.setEndTime(now.minusHours(1));
        assertThat(ExamService.studentFilterKey(ended, now)).isEqualTo("ended");

        ExamListVO submitted = new ExamListVO();
        submitted.setSubmitted(1);
        submitted.setStartTime(now.minusHours(1));
        submitted.setEndTime(now.plusHours(1));
        assertThat(ExamService.studentFilterKey(submitted, now)).isEqualTo("submitted");

        ExamListVO retryOngoing = new ExamListVO();
        retryOngoing.setSubmitted(1);
        retryOngoing.setAllowRetry(1);
        retryOngoing.setStartTime(now.minusHours(1));
        retryOngoing.setEndTime(now.plusHours(1));
        assertThat(ExamService.studentFilterKey(retryOngoing, now)).isEqualTo("ongoing");
    }
}
