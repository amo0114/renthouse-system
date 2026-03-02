package com.snowvictor.renthousebackend.modules.agreement.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 租赁合同表 Mapper 接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Mapper
public interface AgreementMapper extends BaseMapper<Agreement> {

}
