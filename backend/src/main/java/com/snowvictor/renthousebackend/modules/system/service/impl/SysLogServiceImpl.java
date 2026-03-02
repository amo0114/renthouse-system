package com.snowvictor.renthousebackend.modules.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.modules.system.dto.SysLogQueryDTO;
import com.snowvictor.renthousebackend.modules.system.entity.SysLog;
import com.snowvictor.renthousebackend.modules.system.mapper.SysLogMapper;
import com.snowvictor.renthousebackend.modules.system.service.SysLogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.system.vo.SysLogVO;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * <p>
 * 操作日志表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
public class SysLogServiceImpl extends ServiceImpl<SysLogMapper, SysLog> implements SysLogService {

    @Override
    public IPage<SysLogVO> queryPage(SysLogQueryDTO dto) {
        LambdaQueryWrapper<SysLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(dto.getUsername()), SysLog::getUsername, dto.getUsername())
                .like(StringUtils.hasText(dto.getModule()), SysLog::getModule, dto.getModule())
                .eq(dto.getStatus() != null, SysLog::getStatus, dto.getStatus())
                .ge(StringUtils.hasText(dto.getStartTime()), SysLog::getCreateTime,
                        StringUtils.hasText(dto.getStartTime()) ? LocalDate.parse(dto.getStartTime()).atStartOfDay() : null)
                .le(StringUtils.hasText(dto.getEndTime()), SysLog::getCreateTime,
                        StringUtils.hasText(dto.getEndTime()) ? LocalDate.parse(dto.getEndTime()).atTime(LocalTime.MAX) : null)
                .orderByDesc(SysLog::getCreateTime);
        IPage<SysLog> page = page(dto.toPage(), wrapper);
        return page.convert(this::toVO);
    }

    @Override
    public SysLogVO getDetail(Long id) {
        SysLog log = getById(id);
        if (log == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "日志不存在");
        }
        return toVO(log);
    }

    @Override
    public void clearLog(Integer days) {
        LambdaQueryWrapper<SysLog> wrapper = new LambdaQueryWrapper<>();
        if (days != null && days > 0) {
            LocalDateTime cutoff = LocalDateTime.now().minusDays(days);
            wrapper.lt(SysLog::getCreateTime, cutoff);
        }
        // sys_log 表无逻辑删除字段，直接物理删除
        baseMapper.delete(wrapper);
    }

    private SysLogVO toVO(SysLog log) {
        SysLogVO vo = new SysLogVO();
        BeanUtils.copyProperties(log, vo);
        return vo;
    }
}
