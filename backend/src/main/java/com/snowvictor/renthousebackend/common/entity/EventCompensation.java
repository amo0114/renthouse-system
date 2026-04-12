package com.snowvictor.renthousebackend.common.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 事件补偿实体
 *
 * <p>用于 AFTER_COMMIT 事件失败后的自动重试机制。
 *
 * @author MoYuan
 * @since 2026-03-28
 */
@Data
@TableName("event_compensation")
public class EventCompensation {

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 事件类型
     * AGREEMENT_TERMINATED_BILL_VOID - 合同终止账单作废
     * AGREEMENT_EXPIRED_BILL_VOID - 合同到期账单作废
     */
    private String eventType;

    /**
     * 业务ID（合同ID）
     */
    private Long bizId;

    /**
     * 事件载荷JSON
     */
    private String payload;

    /**
     * 状态：0-PENDING, 1-SUCCESS, 2-FAILED
     */
    private Integer status;

    /**
     * 重试次数
     */
    private Integer retryCount;

    /**
     * 下次重试时间
     */
    private LocalDateTime nextRetryTime;

    /**
     * 最后错误信息
     */
    private String lastError;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
