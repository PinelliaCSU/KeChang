package com.kechang.controller.assignment;

import com.kechang.common.PageResult;
import com.kechang.common.Result;
import com.kechang.dto.AssignmentDTO;
import com.kechang.service.AssignmentService;
import com.kechang.vo.AssignmentSubmitVO;
import com.kechang.vo.AssignmentVO;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/assignments")
@RequiredArgsConstructor
public class AssignmentController {

    private final AssignmentService assignmentService;

    private Long getUserId() {
        return (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    private String getRole() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication.getAuthorities().stream().findFirst().map(Object::toString).orElse("");
    }

    @GetMapping
    public Result<PageResult<AssignmentVO>> list(@RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long chapterId) {
        size = PageResult.clampSize(size);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) authentication.getPrincipal();
        String role = authentication.getAuthorities().stream()
                .findFirst()
                .map(Object::toString)
                .orElse("");
        return Result.success(assignmentService.list(page, size, courseId, chapterId, userId, role));
    }

    /**
     * 学生作业历史（兼容前端历史接口路径）：返回当前学生已选课程作业及已提交作业。
     */
    @GetMapping("/student/my")
    public Result<PageResult<AssignmentVO>> myAssignments(@RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        size = PageResult.clampSize(size);
        return Result.success(assignmentService.list(page, size, null, null, getUserId(), getRole()));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_TEACHER')")
    public Result<Void> create(@Valid @RequestBody AssignmentDTO dto) {
        assignmentService.create(dto, getUserId());
        return Result.success();
    }

    @GetMapping("/{id}")
    public Result<AssignmentVO> detail(@PathVariable Long id) {
        return Result.success(assignmentService.getDetail(id, getUserId(), getRole()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_TEACHER')")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody AssignmentDTO dto) {
        assignmentService.update(id, dto, getUserId());
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_TEACHER')")
    public Result<Void> delete(@PathVariable Long id) {
        assignmentService.delete(id, getUserId());
        return Result.success();
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('ROLE_STUDENT')")
    public Result<Void> submit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        String content = body.get("content") != null ? body.get("content").toString() : null;
        String attachmentUrl = body.get("attachmentUrl") != null ? body.get("attachmentUrl").toString() : null;
        List<String> attachmentUrls = body.get("attachmentUrls") instanceof List
                ? ((List<?>) body.get("attachmentUrls")).stream().map(Object::toString).toList() : null;
        List<String> attachmentNames = body.get("attachmentNames") instanceof List
                ? ((List<?>) body.get("attachmentNames")).stream().map(Object::toString).toList() : null;
        List<Long> attachmentSizes = null;
        if (body.get("attachmentSizes") instanceof List<?> sizeItems) {
            try {
                attachmentSizes = sizeItems.stream()
                        .map(o -> o instanceof Number
                                ? ((Number) o).longValue()
                                : Long.parseLong(o.toString()))
                        .toList();
            } catch (NumberFormatException e) {
                throw new com.kechang.common.BusinessException(400, "附件大小格式不正确");
            }
        }
        assignmentService.submit(id, getUserId(), content, attachmentUrl, attachmentUrls, attachmentNames, attachmentSizes);
        return Result.success();
    }

    @GetMapping("/{id}/submits")
    @PreAuthorize("hasAuthority('ROLE_TEACHER')")
    public Result<PageResult<AssignmentSubmitVO>> submits(@PathVariable Long id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        size = PageResult.clampSize(size);
        return Result.success(assignmentService.getSubmitList(id, page, size, getUserId()));
    }

    @GetMapping("/{id}/submits/archive")
    @PreAuthorize("hasAuthority('ROLE_TEACHER')")
    public void downloadSubmitArchive(@PathVariable Long id, HttpServletResponse response) throws IOException {
        String fileName = assignmentService.archiveFileName(id);
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("application/zip");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + encoded);
        assignmentService.writeSubmitArchive(id, getUserId(), response.getOutputStream());
    }

    @PutMapping("/submits/{submitId}/grade")
    @PreAuthorize("hasAuthority('ROLE_TEACHER')")
    public Result<Void> grade(@PathVariable Long submitId,
            @RequestBody(required = false) Map<String, Object> body,
            @RequestParam(required = false) Double score,
            @RequestParam(required = false) String comment,
            @RequestParam(required = false) String feedbackMarks,
            @RequestParam(required = false) Boolean isExcellent) {
        if (body != null) {
            if (body.get("score") instanceof Number number) {
                score = number.doubleValue();
            } else if (body.get("score") != null) {
                score = Double.parseDouble(body.get("score").toString());
            }
            if (body.get("comment") != null) {
                comment = body.get("comment").toString();
            }
            if (body.get("feedbackMarks") != null) {
                feedbackMarks = body.get("feedbackMarks").toString();
            }
            if (body.get("isExcellent") instanceof Boolean value) {
                isExcellent = value;
            } else if (body.get("isExcellent") != null) {
                isExcellent = Boolean.parseBoolean(body.get("isExcellent").toString());
            }
        }
        assignmentService.grade(submitId, score, comment, feedbackMarks, isExcellent, getUserId());
        return Result.success();
    }
}
