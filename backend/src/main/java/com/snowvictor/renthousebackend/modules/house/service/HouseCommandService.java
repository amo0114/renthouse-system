package com.snowvictor.renthousebackend.modules.house.service;

import com.snowvictor.renthousebackend.modules.house.dto.HouseAuditDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HousePublishDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HouseUpdateDTO;
import jakarta.validation.Valid;

/**
 * 房源命令服务接口
 *
 * <p>遵循 CQRS 模式，仅包含命令操作：
 * <ul>
 *   <li>审核房源</li>
 *   <li>下架房源</li>
 *   <li>上下架切换</li>
 *   <li>删除房源</li>
 *   <li>发布房源</li>
 *   <li>更新房源</li>
 * </ul>
 *
 * <p>重构说明：
 * <ul>
 *   <li>从 HouseService 中分离命令职责</li>
 *   <li>命令操作修改数据，需要事务保证</li>
 *   <li>与 HouseQueryService 配合使用</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-25
 */
public interface HouseCommandService {

    /**
     * 房源审核
     *
     * @param id       房源ID
     * @param auditDTO 审核信息
     */
    void auditHouse(Long id, HouseAuditDTO auditDTO);

    /**
     * 管理员下架房源
     *
     * @param id            房源ID
     * @param offlineReason 下架原因
     */
    void offlineHouse(Long id, String offlineReason);

    /**
     * 房东上下架房源
     *
     * @param id 房源ID
     */
    void toggleStatus(Long id);

    /**
     * 删除房源(逻辑删除)
     *
     * @param id 房源ID
     */
    void deleteHouse(Long id);

    /**
     * 房东发布房源
     *
     * @param housePublishDTO 发布房源信息
     */
    void publishHouse(@Valid HousePublishDTO housePublishDTO);

    /**
     * 房东编辑房源
     *
     * @param id            房源ID
     * @param houseUpdateDTO 更新数据
     */
    void updateHouse(Long id, HouseUpdateDTO houseUpdateDTO);
}
