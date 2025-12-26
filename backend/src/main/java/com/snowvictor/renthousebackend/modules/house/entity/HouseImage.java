package com.snowvictor.renthousebackend.modules.house.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * <p>
 * 房源图片表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
@TableName("house_image")
public class HouseImage extends BaseEntity {

    private static final long serialVersionUID = 1L;


    /**
     * 房源ID
     */
    @TableField("house_id")
    private Long houseId;

    /**
     * 图片URL
     */
    @TableField("img_url")
    private String imgUrl;

    /**
     * 图片类型: 1-室内图 2-户型图 3-小区图
     */
    @TableField("img_type")
    private Byte imgType;

    /**
     * 排序
     */
    @TableField("sort")
    private Integer sort;
}
