package com.snowvictor.renthousebackend.common.entity;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分页查询基类
 *
 * @author MoYuan
 * @since 2025-12-28
 */
@Data
@Schema(description = "分页查询基类")
public class PageQuery {


    private static final int DEFAULT_PAGE_NO = 1;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;


    @Schema(description = "页码，从 1 开始", example = "1")
    private Integer pageNo;

    @Schema(description = "每页条数，最大100", example = "10")
    private Integer pageSize;

    /**
     * 获取页码，默认为 1
     */
    public Integer getPageNo() {
        if (pageNo == null || pageNo < 1) {
            return DEFAULT_PAGE_NO;
        }
        return pageNo;
    }

    /**
     * 获取每页条数，默认为 10，最大 100
     */
    public Integer getPageSize() {
        if (pageSize == null || pageSize < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    /**
     * 构建 MyBatis-Plus 分页对象
     *
     * @param <T> 实体类型
     * @return 分页对象
     */
    public <T> Page<T> toPage() {
        return new Page<>(getPageNo(), getPageSize());
    }
}

