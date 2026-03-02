package com.snowvictor.renthousebackend.modules.system.service;

import com.snowvictor.renthousebackend.modules.system.entity.SysDict;
import com.baomidou.mybatisplus.extension.service.IService;

import com.snowvictor.renthousebackend.modules.system.vo.DictItemVO;
import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.modules.system.dto.SysDictQueryDTO;

/**
 * <p>
 * 数据字典表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface SysDictService extends IService<SysDict> {

    /**
     * 字典分页查询
     * @param queryDTO 查询条件
     * @return 分页结果
     */
    IPage<SysDict> pageDict(SysDictQueryDTO queryDTO);

    /**
     * 根据字典编码获取字典列表
     * 优先查找枚举，其次查找数据库(带缓存)
     *
     * @param code 字典编码 (例如: user_role, orientation)
     * @return 字典项列表
     */
    List<DictItemVO> listByCode(String code);

    /**
     * 清除字典缓存
     * @param code 字典编码
     */
    void clearCache(String code);

    /**
     * 级联删除字典（删除当前节点及其所有子节点）
     * @param id 字典ID
     */
    void removeCascadeById(Long id);
}
