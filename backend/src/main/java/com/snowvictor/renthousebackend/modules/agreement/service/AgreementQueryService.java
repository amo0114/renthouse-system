package com.snowvictor.renthousebackend.modules.agreement.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementPageQueryDTO;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementDetailVO;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementPageVO;

/**
 * 合同查询服务接口
 * 职责：所有合同相关的查询操作
 */
public interface AgreementQueryService {

    /**
     * 获取租客合同列表
     * @param dto 查询参数
     * @return 分页结果
     */
    IPage<AgreementPageVO> getTenantAgreementPage(AgreementPageQueryDTO dto);

    /**
     * 获取房东合同列表
     * @param dto 查询参数
     * @return 分页结果
     */
    IPage<AgreementPageVO> getLandlordAgreementPage(AgreementPageQueryDTO dto);

    /**
     * 获取管理员合同列表
     * @param dto 查询参数
     * @return 分页结果
     */
    IPage<AgreementPageVO> getAdminAgreementPage(AgreementPageQueryDTO dto);

    /**
     * 获取合同详情
     * @param id 合同ID
     * @return 合同详情
     */
    AgreementDetailVO getAgreementDetail(Long id);

    /**
     * 导出单条合同
     * @param id 合同ID
     * @return Excel 文件字节数组
     */
    byte[] exportAgreement(Long id);
}
