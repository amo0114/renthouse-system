package com.snowvictor.renthousebackend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * <p>
 * 数据字典表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@TableName("sys_dict")
@Accessors(chain = true)
public class SysDict extends BaseEntity {

    private static final long serialVersionUID = 1L;


    /**
     * 父级ID(0为顶级字典)
     */
    @TableField("parent_id")
    private Long parentId;

    /**
     * 字典编码
     */
    @TableField("code")
    private String code;

    /**
     * 字典名称/值
     */
    @TableField("name")
    private String name;

    /**
     * 字典值
     */
    @TableField("value")
    private String value;

    /**
     * 排序
     */
    @TableField("sort")
    private Integer sort;

    /**
     * 样式标识(用于前端Tag颜色、图标等)
     */
    @TableField("style")
    private String style;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 状态: 0-禁用 1-启用
     */
    @TableField("status")
    private Byte status;
}
