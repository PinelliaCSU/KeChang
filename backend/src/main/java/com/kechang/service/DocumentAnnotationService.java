package com.kechang.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kechang.common.BusinessException;
import com.kechang.entity.Course;
import com.kechang.entity.CourseResource;
import com.kechang.entity.CourseStudent;
import com.kechang.entity.DocumentAnnotation;
import com.kechang.mapper.CourseMapper;
import com.kechang.mapper.CourseResourceMapper;
import com.kechang.mapper.CourseStudentMapper;
import com.kechang.mapper.DocumentAnnotationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 课程文档批注服务：仅课程教师与已选课学生可读写自己的文档批注。
 */
@Service
@RequiredArgsConstructor
public class DocumentAnnotationService {

    private static final int MAX_MARKS = 200;

    private final DocumentAnnotationMapper annotationMapper;
    private final CourseResourceMapper courseResourceMapper;
    private final CourseMapper courseMapper;
    private final CourseStudentMapper courseStudentMapper;
    private final ObjectMapper objectMapper;

    public List<Map<String, Object>> list(Long resourceId, Long userId) {
        requireAccess(resourceId, userId);
        DocumentAnnotation record = annotationMapper.selectOne(new LambdaQueryWrapper<DocumentAnnotation>()
                .eq(DocumentAnnotation::getUserId, userId)
                .eq(DocumentAnnotation::getResourceId, resourceId)
                .last("limit 1"));
        if (record == null || record.getAnnotationsJson() == null || record.getAnnotationsJson().isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(record.getAnnotationsJson(), new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    @Transactional
    public void save(Long resourceId, Long userId, List<Map<String, Object>> annotations) {
        requireAccess(resourceId, userId);
        List<Map<String, Object>> sanitized = new ArrayList<>();
        if (annotations != null) {
            if (annotations.size() > MAX_MARKS) {
                throw BusinessException.badRequest("文档批注数量不能超过" + MAX_MARKS + "条");
            }
            for (Map<String, Object> mark : annotations) {
                if (mark == null) {
                    throw BusinessException.badRequest("批注内容不能包含空项");
                }
                sanitized.add(mark);
            }
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(sanitized);
        } catch (Exception e) {
            throw BusinessException.badRequest("批注内容格式不正确");
        }
        DocumentAnnotation exist = annotationMapper.selectOne(new LambdaQueryWrapper<DocumentAnnotation>()
                .eq(DocumentAnnotation::getUserId, userId)
                .eq(DocumentAnnotation::getResourceId, resourceId)
                .last("limit 1"));
        if (exist == null) {
            DocumentAnnotation record = new DocumentAnnotation();
            record.setUserId(userId);
            record.setResourceId(resourceId);
            record.setAnnotationsJson(json);
            annotationMapper.insert(record);
        } else {
            exist.setAnnotationsJson(json);
            annotationMapper.updateById(exist);
        }
    }

    private CourseResource requireAccess(Long resourceId, Long userId) {
        CourseResource resource = courseResourceMapper.selectById(resourceId);
        if (resource == null) {
            throw BusinessException.notFound("课程资源不存在");
        }
        if ("VIDEO".equalsIgnoreCase(resource.getResourceType())) {
            throw BusinessException.badRequest("视频资源请使用视频时间点批注");
        }
        Course course = courseMapper.selectById(resource.getCourseId());
        if (course == null || (course.getIsDeleted() != null && course.getIsDeleted() == 1)) {
            throw BusinessException.notFound("课程不存在或已删除");
        }
        if (userId != null && userId.equals(course.getTeacherId())) {
            return resource;
        }
        Long count = courseStudentMapper.selectCount(new LambdaQueryWrapper<CourseStudent>()
                .eq(CourseStudent::getCourseId, resource.getCourseId())
                .eq(CourseStudent::getStudentId, userId));
        if (count == null || count == 0) {
            throw BusinessException.forbidden("请先选修该课程后再使用文档批注");
        }
        return resource;
    }
}
