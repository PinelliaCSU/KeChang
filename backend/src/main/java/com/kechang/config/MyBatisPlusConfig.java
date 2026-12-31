package com.kechang.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.sql.SQLException;

/**
 * MyBatis-Plus 配置 —— 分页插件
 */
@Configuration
public class MyBatisPlusConfig {

    private static final long DEFAULT_PAGE_SIZE = 10L;
    private static final long MAX_PAGE_SIZE = 100L;

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 统一修正 page/size，防止 page=0、负数或超大 size 进入 SQL 分页
        interceptor.addInnerInterceptor(new InnerInterceptor() {
            @Override
            public boolean willDoQuery(Executor executor, MappedStatement ms, Object parameter,
                    RowBounds rowBounds, ResultHandler resultHandler, BoundSql boundSql) throws SQLException {
                normalizePage(parameter);
                return true;
            }

            @Override
            public void beforeQuery(Executor executor, MappedStatement ms, Object parameter,
                    RowBounds rowBounds, ResultHandler resultHandler, BoundSql boundSql) throws SQLException {
                normalizePage(parameter);
            }
        });
        // 分页插件（MySQL）
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(MAX_PAGE_SIZE);
        pagination.setOverflow(false);
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }

    static void normalizePage(Object parameter) {
        if (parameter instanceof IPage<?> page) {
            if (page.getCurrent() < 1) {
                page.setCurrent(1);
            }
            if (page.getSize() < 1) {
                page.setSize(DEFAULT_PAGE_SIZE);
            } else if (page.getSize() > MAX_PAGE_SIZE) {
                page.setSize(MAX_PAGE_SIZE);
            }
        }
    }
}
