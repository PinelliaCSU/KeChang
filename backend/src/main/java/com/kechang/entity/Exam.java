package com.kechang.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;

/**
 * 考试安排实体
 */
@Data
@TableName("exam")
public class Exam {

    @TableId(type = IdType.AUTO)
    private Long id;

    @NotBlank(message = "考试名称不能为空")
    private String examName;
    @NotNull(message = "试卷不能为空")
    private Long paperId;
    @NotNull(message = "课程不能为空")
    private Long courseId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    @Positive(message = "考试时长必须大于0")
    private Integer duration;
    private String status;         // 未开始 / 进行中 / 已结束
    private Integer allowRetry;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer isDeleted;
}
