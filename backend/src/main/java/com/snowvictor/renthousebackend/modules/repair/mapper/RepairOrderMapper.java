package com.snowvictor.renthousebackend.modules.repair.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.repair.entity.RepairOrder;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 报修工单表 Mapper 接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Mapper
public interface RepairOrderMapper extends BaseMapper<RepairOrder> {

}
