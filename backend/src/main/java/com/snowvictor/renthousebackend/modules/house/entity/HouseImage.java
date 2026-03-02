package com.snowvictor.renthousebackend.modules.house.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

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
public class HouseImage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 逻辑删除: 0-未删除 1-已删除
     */
    @TableLogic
    @TableField("is_deleted")
    private Byte isDeleted;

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
     * 文件ID (对应 file_detail 表的主键)
     */
    @TableField("file_id")
    private String fileId;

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
