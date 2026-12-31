package com.kechang.config;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MybatisPlusConfigTest {

    @Test
    void pageZeroAndNegativeAreNormalizedToFirstPage() {
        Page<Object> page = new Page<>(0, 10);
        MyBatisPlusConfig.normalizePage(page);
        assertThat(page.getCurrent()).isEqualTo(1);

        Page<Object> negative = new Page<>(-3, 20);
        MyBatisPlusConfig.normalizePage(negative);
        assertThat(negative.getCurrent()).isEqualTo(1);
        assertThat(negative.getSize()).isEqualTo(20);
    }

    @Test
    void invalidOrOversizedPageSizeIsClamped() {
        Page<Object> zeroSize = new Page<>(1, 0);
        MyBatisPlusConfig.normalizePage(zeroSize);
        assertThat(zeroSize.getSize()).isEqualTo(10);

        Page<Object> huge = new Page<>(1, 100000);
        MyBatisPlusConfig.normalizePage(huge);
        assertThat(huge.getSize()).isEqualTo(100);
    }
}
