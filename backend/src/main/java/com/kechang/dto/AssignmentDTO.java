package com.kechang.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 作业创建 DTO
 */
@Data
public class AssignmentDTO {

    @NotNull(message = "课程ID不能为空")
    private Long courseId;
    private Long chapterId;

    @NotBlank(message = "作业标题不能为空")
    private String title;

    private String content;
    private String attachmentUrl;
    private List<String> attachmentUrls;
    private List<String> attachmentNames;
    private List<Long> attachmentSizes;

    @NotNull(message = "截止时间不能为空")
    private LocalDateTime deadline;

    @DecimalMin(value = "0.01", message = "作业总分必须大于0")
    @DecimalMax(value = "100", message = "作业总分不能超过100")
    private Double totalScore;
}
