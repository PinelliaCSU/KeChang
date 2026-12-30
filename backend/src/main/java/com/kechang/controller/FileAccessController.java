package com.kechang.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.kechang.common.BusinessException;
import com.kechang.entity.*;
import com.kechang.mapper.*;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class FileAccessController {

    private final CourseResourceMapper courseResourceMapper;
    private final AttachmentFileMapper attachmentFileMapper;
    private final AssignmentMapper assignmentMapper;
    private final AssignmentSubmitMapper assignmentSubmitMapper;
    private final CourseMapper courseMapper;
    private final CourseStudentMapper courseStudentMapper;

    @Value("${kechang.upload.path:./uploads}")
    private String uploadBasePath;

    @GetMapping("/api/files")
    public void download(@RequestParam("url") String url, HttpServletResponse response) throws Exception {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
            throw BusinessException.unauthorized("请先登录");
        }
        String role = authentication.getAuthorities().stream().findFirst()
                .map(Object::toString).orElse("");

        if (!StringUtils.hasText(url) || !url.startsWith("/uploads/")) {
            throw BusinessException.badRequest("非法文件地址");
        }
        authorize(url, userId, role);

        String relative = url.substring("/uploads/".length());
        Path root = Paths.get(uploadBasePath).toAbsolutePath().normalize();
        Path file = root.resolve(relative).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw BusinessException.notFound("文件不存在");
        }

        String fileName = file.getFileName().toString();
        String mime = URLConnection.guessContentTypeFromName(fileName);
        if (!StringUtils.hasText(mime)) {
            mime = "application/octet-stream";
        }
        response.setContentType(mime);
        response.setHeader("Content-Disposition", "inline; filename*=UTF-8''"
                + java.net.URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20"));
        response.setContentLengthLong(Files.size(file));
        Files.copy(file, response.getOutputStream());
        response.getOutputStream().flush();
    }

    private void authorize(String url, Long userId, String role) {
        if ("ROLE_ADMIN".equals(role)) {
            return;
        }

        CourseResource resource = courseResourceMapper.selectOne(
                new LambdaQueryWrapper<CourseResource>()
                        .eq(CourseResource::getFileUrl, url).last("limit 1"));
        if (resource != null) {
            checkCourseAccess(resource.getCourseId(), userId, role);
            return;
        }

        AttachmentFile attachment = attachmentFileMapper.selectOne(
                new LambdaQueryWrapper<AttachmentFile>()
                        .eq(AttachmentFile::getFileUrl, url).last("limit 1"));
        if (attachment != null) {
            if ("ASSIGNMENT".equals(attachment.getTargetType())) {
                Assignment assignment = assignmentMapper.selectById(attachment.getTargetId());
                if (assignment != null) {
                    checkCourseAccess(assignment.getCourseId(), userId, role);
                    return;
                }
            }
            if ("SUBMIT".equals(attachment.getTargetType()) || "FEEDBACK_SUBMIT".equals(attachment.getTargetType())) {
                AssignmentSubmit submit = assignmentSubmitMapper.selectById(attachment.getTargetId());
                if (submit != null) {
                    Assignment assignment = assignmentMapper.selectById(submit.getAssignmentId());
                    if (assignment != null) {
                        if ("ROLE_STUDENT".equals(role) && !submit.getStudentId().equals(userId)) {
                            throw BusinessException.forbidden("只能访问自己的作业附件");
                        }
                        checkCourseAccess(assignment.getCourseId(), userId, role);
                        return;
                    }
                }
            }
        }

        Assignment assignment = assignmentMapper.selectOne(
                new LambdaQueryWrapper<Assignment>()
                        .eq(Assignment::getAttachmentUrl, url).last("limit 1"));
        if (assignment != null) {
            checkCourseAccess(assignment.getCourseId(), userId, role);
            return;
        }
        AssignmentSubmit submit = assignmentSubmitMapper.selectOne(
                new LambdaQueryWrapper<AssignmentSubmit>()
                        .eq(AssignmentSubmit::getAttachmentUrl, url).last("limit 1"));
        if (submit != null) {
            if ("ROLE_STUDENT".equals(role) && !submit.getStudentId().equals(userId)) {
                throw BusinessException.forbidden("只能访问自己的作业附件");
            }
            Assignment ownedAssignment = assignmentMapper.selectById(submit.getAssignmentId());
            if (ownedAssignment != null) {
                checkCourseAccess(ownedAssignment.getCourseId(), userId, role);
                return;
            }
        }

        if (url.startsWith("/uploads/previews/")) {
            String previewName = url.substring(url.lastIndexOf('/') + 1);
            String sourcePrefix = previewName.endsWith("_preview.pdf")
                    ? previewName.substring(0, previewName.length() - "_preview.pdf".length())
                    : previewName;
            List<CourseResource> resources = courseResourceMapper.selectList(
                    new LambdaQueryWrapper<CourseResource>()
                            .like(CourseResource::getFileUrl, sourcePrefix));
            for (CourseResource relatedResource : resources) {
                checkCourseAccess(relatedResource.getCourseId(), userId, role);
                return;
            }
            List<AttachmentFile> attachments = attachmentFileMapper.selectList(
                    new LambdaQueryWrapper<AttachmentFile>()
                            .like(AttachmentFile::getFileUrl, sourcePrefix));
            for (AttachmentFile relatedAttachment : attachments) {
                if ("ASSIGNMENT".equals(relatedAttachment.getTargetType())) {
                    Assignment relatedAssignment = assignmentMapper.selectById(relatedAttachment.getTargetId());
                    if (relatedAssignment != null) {
                        checkCourseAccess(relatedAssignment.getCourseId(), userId, role);
                        return;
                    }
                }
                if ("SUBMIT".equals(relatedAttachment.getTargetType())) {
                    AssignmentSubmit relatedSubmit = assignmentSubmitMapper.selectById(relatedAttachment.getTargetId());
                    if (relatedSubmit != null) {
                        Assignment relatedAssignment = assignmentMapper.selectById(relatedSubmit.getAssignmentId());
                        if (relatedAssignment != null) {
                            if ("ROLE_STUDENT".equals(role) && !relatedSubmit.getStudentId().equals(userId)) {
                                throw BusinessException.forbidden("只能访问自己的作业附件");
                            }
                            checkCourseAccess(relatedAssignment.getCourseId(), userId, role);
                            return;
                        }
                    }
                }
            }
            throw BusinessException.forbidden("无权访问该预览文件");
        }
        throw BusinessException.forbidden("无权访问该文件");
    }

    private void checkCourseAccess(Long courseId, Long userId, String role) {
        Course course = courseMapper.selectById(courseId);
        if (course == null || (course.getIsDeleted() != null && course.getIsDeleted() == 1)) {
            throw BusinessException.notFound("课程不存在或已删除");
        }
        if ("ROLE_TEACHER".equals(role)) {
            if (!course.getTeacherId().equals(userId)) {
                throw BusinessException.forbidden("无权访问该课程文件");
            }
            return;
        }
        if ("ROLE_STUDENT".equals(role)) {
            Long count = courseStudentMapper.selectCount(
                    new LambdaQueryWrapper<CourseStudent>()
                            .eq(CourseStudent::getCourseId, courseId)
                            .eq(CourseStudent::getStudentId, userId));
            if (count == null || count == 0) {
                throw BusinessException.forbidden("请先选修课程后再访问文件");
            }
            return;
        }
        throw BusinessException.forbidden("无权访问该课程文件");
    }
}
