package com.snowvictor.renthousebackend.modules.house.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.snowvictor.renthousebackend.common.entity.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * <p>
 * 房源评价表
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Getter
@Setter
@ToString
@Accessors(chain = true)
@TableName("house_comment")
public class HouseComment extends BaseEntity {

    private static final long serialVersionUID = 1L;


    /**
     * 房源ID
     */
    @TableField("house_id")
    private Long houseId;

    /**
     * 评价人ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 关联合同ID
     */
    @TableField("agreement_id")
    private Long agreementId;

    /**
     * 评价内容
     */
    @TableField("content")
    private String content;

    /**
     * 评分: 1-5分
     */
    @TableField("score")
    private Byte score;

    /**
     * 评价图片(逗号分隔)
     */
    @TableField("images")
    private String images;

    /**
     * 房东回复
     */
    @TableField("landlord_reply")
    private String landlordReply;

    /**
     * 回复时间
     */
    @TableField("reply_time")
    private LocalDateTime replyTime;

    /**
     * 是否匿名: 0-否 1-是
     */
    @TableField("is_anonymous")
    private Byte isAnonymous;
}
