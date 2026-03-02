package com.snowvictor.renthousebackend.modules.system.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.modules.system.dto.SysLogQueryDTO;
import com.snowvictor.renthousebackend.modules.system.entity.SysLog;
import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.system.vo.SysLogVO;

/**
 * <p>
 * 操作日志表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface SysLogService extends IService<SysLog> {

    /**
     * 分页查询操作日志
     */
    IPage<SysLogVO> queryPage(SysLogQueryDTO dto);

    /**
     * 日志详情
     */
    SysLogVO getDetail(Long id);

    /**
     * 清理日志
     * @param days 保留天数，0表示全部清空
     */
    void clearLog(Integer days);
}
