package com.snowvictor.renthousebackend.modules.bill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.bill.entity.PaymentRecord;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 支付记录表 Mapper 接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Mapper
public interface PaymentRecordMapper extends BaseMapper<PaymentRecord> {

}
