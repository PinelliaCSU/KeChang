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
    private final StudentMaterialMapper studentMaterialMapper;
    private final TrainingMaterialMapper trainingMaterialMapper;
    private final TrainingProjectMapper trainingProjectMapper;
    private final TrainingTaskMapper trainingTaskMapper;
    private final TrainingReportMapper trainingReportMapper;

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
            authorizeAttachment(attachment, userId, role);
            return;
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
            checkAssignmentSubmitAccess(submit, userId, role);
            return;
        }

        Course coverCourse = courseMapper.selectOne(new LambdaQueryWrapper<Course>()
                .eq(Course::getCoverImg, url).last("limit 1"));
        if (coverCourse != null) {
            if ("ROLE_TEACHER".equals(role) || "ROLE_STUDENT".equals(role)) {
                return;
            }
            throw BusinessException.forbidden("无权访问该课程封面");
        }

        StudentMaterial material = studentMaterialMapper.selectOne(new LambdaQueryWrapper<StudentMaterial>()
                .eq(StudentMaterial::getFileUrl, url).last("limit 1"));
        if (material != null) {
            checkStudentMaterialAccess(material, userId, role);
            return;
        }

        TrainingMaterial trainingMaterial = trainingMaterialMapper.selectOne(new LambdaQueryWrapper<TrainingMaterial>()
                .eq(TrainingMaterial::getFileUrl, url).last("limit 1"));
        if (trainingMaterial != null) {
            checkTrainingProjectAccess(trainingMaterial.getProjectId(), userId, role);
            return;
        }

        if (url.startsWith("/uploads/previews/")) {
            authorizePreview(url, userId, role);
            return;
        }
        // 富文本内联图片、未提交作业的临时上传等通用资源没有业务表记录，
        // 以不可枚举的 UUID 路径保存；仅允许已登录的师生读取。
        if (url.startsWith("/uploads/common/")
                && ("ROLE_TEACHER".equals(role) || "ROLE_STUDENT".equals(role))) {
            return;
        }
        throw BusinessException.forbidden("无权访问该文件");
    }

    private void authorizeAttachment(AttachmentFile attachment, Long userId, String role) {
        String targetType = attachment.getTargetType();
        if ("ASSIGNMENT".equals(targetType)) {
            Assignment assignment = assignmentMapper.selectById(attachment.getTargetId());
            if (assignment != null) {
                checkCourseAccess(assignment.getCourseId(), userId, role);
                return;
            }
        }
        if ("SUBMIT".equals(targetType) || "FEEDBACK_SUBMIT".equals(targetType)) {
            AssignmentSubmit submit = assignmentSubmitMapper.selectById(attachment.getTargetId());
            if (submit != null) {
                checkAssignmentSubmitAccess(submit, userId, role);
                return;
            }
        }
        if ("PLAN".equals(targetType)) {
            checkTrainingProjectAccess(attachment.getTargetId(), userId, role);
            return;
        }
        if ("TASK".equals(targetType)) {
            TrainingTask task = trainingTaskMapper.selectById(attachment.getTargetId());
            if (task != null) {
                checkTrainingProjectAccess(task.getProjectId(), userId, role);
                return;
            }
        }
        if ("REPORT".equals(targetType)) {
            TrainingReport report = trainingReportMapper.selectById(attachment.getTargetId());
            if (report != null) {
                checkTrainingReportAccess(report, userId, role);
                return;
            }
        }
        throw BusinessException.forbidden("无权访问该文件");
    }

    private void checkAssignmentSubmitAccess(AssignmentSubmit submit, Long userId, String role) {
        Assignment assignment = assignmentMapper.selectById(submit.getAssignmentId());
        if (assignment == null) {
            throw BusinessException.notFound("作业不存在");
        }
        if ("ROLE_STUDENT".equals(role) && !submit.getStudentId().equals(userId)) {
            boolean excellentShared = Boolean.TRUE.equals(submit.getIsExcellent());
            if (!excellentShared) {
                throw BusinessException.forbidden("只能访问自己的作业附件");
            }
        }
        checkCourseAccess(assignment.getCourseId(), userId, role);
    }

    private void checkStudentMaterialAccess(StudentMaterial material, Long userId, String role) {
        if (!"ROLE_STUDENT".equals(role) || !userId.equals(material.getStudentId())) {
            throw BusinessException.forbidden("只能访问自己的学习资料");
        }
    }

    private void checkTrainingProjectAccess(Long projectId, Long userId, String role) {
        TrainingProject project = projectId == null ? null : trainingProjectMapper.selectById(projectId);
        if (project == null) {
            throw BusinessException.notFound("实训项目不存在");
        }
        if ("ROLE_TEACHER".equals(role)) {
            if (!userId.equals(project.getCreateBy())) {
                throw BusinessException.forbidden("无权访问该实训项目的文件");
            }
            return;
        }
        if ("ROLE_STUDENT".equals(role)) {
            return;
        }
        throw BusinessException.forbidden("无权访问该实训项目的文件");
    }

    private void checkTrainingReportAccess(TrainingReport report, Long userId, String role) {
        if ("ROLE_STUDENT".equals(role)) {
            if (!userId.equals(report.getStudentId())) {
                throw BusinessException.forbidden("只能访问自己的实训报告附件");
            }
            return;
        }
        TrainingTask task = trainingTaskMapper.selectById(report.getTaskId());
        if (task == null) {
            throw BusinessException.notFound("实训任务不存在");
        }
        checkTrainingProjectAccess(task.getProjectId(), userId, role);
    }

    private void authorizePreview(String url, Long userId, String role) {
        String sourcePrefix;
        if (url.startsWith("/uploads/previews/pages/")) {
            String rest = url.substring("/uploads/previews/pages/".length());
            int slash = rest.indexOf('/');
            if (slash <= 0) {
                throw BusinessException.forbidden("无权访问该预览文件");
            }
            String baseName = rest.substring(0, slash);
            sourcePrefix = baseName.endsWith("_preview")
                    ? baseName.substring(0, baseName.length() - "_preview".length()) : baseName;
        } else {
            String previewName = url.substring(url.lastIndexOf('/') + 1);
            sourcePrefix = previewName.endsWith("_preview.pdf")
                    ? previewName.substring(0, previewName.length() - "_preview.pdf".length())
                    : previewName;
        }
        if (!StringUtils.hasText(sourcePrefix)) {
            throw BusinessException.forbidden("无权访问该预览文件");
        }

        List<CourseResource> resources = courseResourceMapper.selectList(
                new LambdaQueryWrapper<CourseResource>().like(CourseResource::getFileUrl, sourcePrefix));
        if (!resources.isEmpty()) {
            checkCourseAccess(resources.get(0).getCourseId(), userId, role);
            return;
        }
        List<AttachmentFile> attachments = attachmentFileMapper.selectList(
                new LambdaQueryWrapper<AttachmentFile>().like(AttachmentFile::getFileUrl, sourcePrefix));
        if (!attachments.isEmpty()) {
            authorizeAttachment(attachments.get(0), userId, role);
            return;
        }
        List<StudentMaterial> materials = studentMaterialMapper.selectList(
                new LambdaQueryWrapper<StudentMaterial>().like(StudentMaterial::getFileUrl, sourcePrefix));
        if (!materials.isEmpty()) {
            checkStudentMaterialAccess(materials.get(0), userId, role);
            return;
        }
        List<TrainingMaterial> trainingMaterials = trainingMaterialMapper.selectList(
                new LambdaQueryWrapper<TrainingMaterial>().like(TrainingMaterial::getFileUrl, sourcePrefix));
        if (!trainingMaterials.isEmpty()) {
            checkTrainingProjectAccess(trainingMaterials.get(0).getProjectId(), userId, role);
            return;
        }
        Assignment assignment = assignmentMapper.selectOne(new LambdaQueryWrapper<Assignment>()
                .like(Assignment::getAttachmentUrl, sourcePrefix).last("limit 1"));
        if (assignment != null) {
            checkCourseAccess(assignment.getCourseId(), userId, role);
            return;
        }
        AssignmentSubmit submit = assignmentSubmitMapper.selectOne(new LambdaQueryWrapper<AssignmentSubmit>()
                .like(AssignmentSubmit::getAttachmentUrl, sourcePrefix).last("limit 1"));
        if (submit != null) {
            checkAssignmentSubmitAccess(submit, userId, role);
            return;
        }
        // 通用上传目录中尚未绑定业务记录的临时文件预览，仅向已登录师生开放。
        if (("ROLE_TEACHER".equals(role) || "ROLE_STUDENT".equals(role))
                && hasCommonSource(sourcePrefix)) {
            return;
        }
        throw BusinessException.forbidden("无权访问该预览文件");
    }

    private boolean hasCommonSource(String sourcePrefix) {
        Path commonDir = Paths.get(uploadBasePath).toAbsolutePath().normalize().resolve("common");
        if (!Files.isDirectory(commonDir)) {
            return false;
        }
        String prefix = sourcePrefix + ".";
        try (var stream = Files.list(commonDir)) {
            return stream.anyMatch(path -> path.getFileName().toString().startsWith(prefix));
        } catch (Exception e) {
            return false;
        }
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
