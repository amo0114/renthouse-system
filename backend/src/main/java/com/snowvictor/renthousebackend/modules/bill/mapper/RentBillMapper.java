package com.snowvictor.renthousebackend.modules.bill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.bill.entity.RentBill;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 租金账单表 Mapper 接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Mapper
public interface RentBillMapper extends BaseMapper<RentBill> {

}
