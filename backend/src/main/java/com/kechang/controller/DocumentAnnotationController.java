package com.kechang.controller;

import com.kechang.common.Result;
import com.kechang.service.DocumentAnnotationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/document-annotations")
@RequiredArgsConstructor
public class DocumentAnnotationController {

    private final DocumentAnnotationService documentAnnotationService;

    @GetMapping("/{resourceId}")
    public Result<List<Map<String, Object>>> list(@PathVariable Long resourceId) {
        return Result.success(documentAnnotationService.list(resourceId, getUserId()));
    }

    @PutMapping("/{resourceId}")
    public Result<Void> save(@PathVariable Long resourceId,
            @RequestBody(required = false) List<Map<String, Object>> annotations) {
        documentAnnotationService.save(resourceId, getUserId(), annotations);
        return Result.success();
    }

    private Long getUserId() {
        return (Long) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }
}
