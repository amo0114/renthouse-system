package com.snowvictor.renthousebackend.modules.system.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 字典项 VO
 * 统一封装来自数据库和枚举的字典数据
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DictItemVO {

    /**
     * 字典显示标签 (Name)
     */
    private String label;

    /**
     * 字典实际值 (Code/Value)
     */
    private Object value;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 扩展样式 (可选，用于前端 Tag 颜色等)
     */
    private String style;
}
