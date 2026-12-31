package com.kechang.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 课程文档批注实体（按用户与课程资源保存批注标记）
 */
@Data
@TableName("document_annotation")
public class DocumentAnnotation {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private Long resourceId;
    private String annotationsJson;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer isDeleted;
}
