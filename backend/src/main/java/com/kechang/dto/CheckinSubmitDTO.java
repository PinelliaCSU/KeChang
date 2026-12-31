package com.kechang.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CheckinSubmitDTO {

    @Size(max = 10, message = "签到码格式不正确")
    private String code;           // 数字码签到
    @DecimalMin(value = "-90", message = "纬度超出范围")
    @DecimalMax(value = "90", message = "纬度超出范围")
    private BigDecimal latitude;   // 地理位置签到：学生纬度
    @DecimalMin(value = "-180", message = "经度超出范围")
    @DecimalMax(value = "180", message = "经度超出范围")
    private BigDecimal longitude;  // 地理位置签到：学生经度
}
