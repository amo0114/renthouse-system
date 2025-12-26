package com.snowvictor.renthousebackend.modules.appointment.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.snowvictor.renthousebackend.modules.appointment.entity.Appointment;
import org.apache.ibatis.annotations.Mapper;

/**
 * <p>
 * 预约看房表 Mapper 接口
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Mapper
public interface AppointmentMapper extends BaseMapper<Appointment> {

}
