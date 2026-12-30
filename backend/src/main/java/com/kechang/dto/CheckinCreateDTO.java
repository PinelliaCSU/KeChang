package com.kechang.dto;

import lombok.Data;

import java.math.BigDecimal;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
public class CheckinCreateDTO {

    @NotNull(message = "课程不能为空")
    private Long courseId;
    private String title;
    private String checkinType;     // NUMERIC_CODE / LOCATION
    private BigDecimal latitude;    // LOCATION方式：教师设定纬度
    private BigDecimal longitude;   // LOCATION方式：教师设定经度
    private Integer locationRadius; // LOCATION方式：有效半径（米），默认100
    @Positive(message = "签到持续时间必须大于0")
    private Integer durationMinutes; // 持续分钟数，默认5
}
