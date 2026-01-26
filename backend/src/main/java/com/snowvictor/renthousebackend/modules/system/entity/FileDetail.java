package com.snowvictor.renthousebackend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 * 文件记录表
 * 注意：此实体不继承BaseEntity，因为其ID类型为String而非Long
 * 且数据库表由 x-file-storage 框架管理，字段结构与标准实体不同
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
@TableName("file_detail")
public class FileDetail implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 文件ID (String类型)
     */
    @TableId("id")
    private String id;

    /**
     * 文件访问地址
     */
    @TableField("url")
    private String url;

    /**
     * 文件大小(字节)
     */
    @TableField("size")
    private Long size;

    /**
     * 存储文件名
     */
    @TableField("filename")
    private String filename;

    /**
     * 原始文件名
     */
    @TableField("original_filename")
    private String originalFilename;

    /**
     * 基础存储路径
     */
    @TableField("base_path")
    private String basePath;

    /**
     * 存储路径
     */
    @TableField("path")
    private String path;

    /**
     * 文件扩展名
     */
    @TableField("ext")
    private String ext;

    /**
     * MIME类型
     */
    @TableField("content_type")
    private String contentType;

    /**
     * 存储平台
     */
    @TableField("platform")
    private String platform;

    /**
     * 缩略图访问路径
     */
    @TableField("th_url")
    private String thUrl;

    /**
     * 缩略图名称
     */
    @TableField("th_filename")
    private String thFilename;

    /**
     * 缩略图大小
     */
    @TableField("th_size")
    private Long thSize;

    /**
     * 缩略图MIME类型
     */
    @TableField("th_content_type")
    private String thContentType;

    /**
     * 文件所属对象ID
     */
    @TableField("object_id")
    private String objectId;

    /**
     * 文件所属对象类型
     */
    @TableField("object_type")
    private String objectType;

    /**
     * 创建时间
     */
    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 0-TEMP临时, 1-BOUND已绑定, 2-TO_DELETE待删, 3-DELETING删除中, 4-DELETED已删, 5-DELETE_FAIL删除失败
     */
    private Integer status;
}
