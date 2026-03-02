package com.snowvictor.renthousebackend.modules.bill.service;

import com.snowvictor.renthousebackend.modules.bill.entity.PaymentRecord;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 支付记录表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface PaymentRecordService extends IService<PaymentRecord> {

    com.baomidou.mybatisplus.core.metadata.IPage<com.snowvictor.renthousebackend.modules.bill.vo.PaymentRecordPageVO> queryLandlordPage(
            com.snowvictor.renthousebackend.common.entity.PageQuery pageQuery, Integer status);
}
