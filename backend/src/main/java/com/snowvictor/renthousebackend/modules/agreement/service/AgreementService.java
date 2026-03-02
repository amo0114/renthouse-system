package com.snowvictor.renthousebackend.modules.agreement.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementApplyDTO;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementPageQueryDTO;
import com.snowvictor.renthousebackend.modules.agreement.dto.TerminateDTO;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementDetailVO;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementPageVO;

/**
 * <p>
 * 租赁合同表 服务类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface AgreementService extends IService<Agreement> {

    /**
     * 租客创建合同申请
     * @param dto 申请参数
     */
    void createAgreement(AgreementApplyDTO dto);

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
     * 租客签署合同
     * @param id 合同ID
     * @param signUrl 签名图片URL
     */
    void tenantSign(Long id, String signUrl);

    /**
     * 房东签署合同
     * @param id 合同ID
     * @param signUrl 签名图片URL
     */
    void landlordSign(Long id, String signUrl);

    /**
     * 房东审批通过（同意）
     * @param id 合同ID
     */
    void approveAgreement(Long id);

    /**
     * 房东拒绝/作废
     * @param id 合同ID
     */
    void rejectAgreement(Long id);

    /**
     * 租客取消申请
     * @param id 合同ID
     */
    void cancelAgreement(Long id);

    /**
     * 管理员强制解约
     * @param id 合同ID
     * @param dto 解约参数
     */
    void terminateAgreement(Long id, TerminateDTO dto);

    /**
     * 幂等作废：仅当仍处于流程中(0/1/2) 且 sign_deadline <= now 才会作废成功
     */
    boolean voidExpiredAgreement(Long agreementId, String reason);

    /**
     * XXL-Job 批处理兜底：返回本轮作废数量
     */
    int voidExpiredAgreementsBatch(int limit, String reason);

    /**
     * 作废合同下未支付的账单（不含押金）
     * 用于合同到期或解约时清理后续账单
     * 作废合同下未支付账单（不含押金）
     *
     * @param agreementId 合同ID
     */
    void voidUnpaidBills(Long agreementId);

    /**
     * 导出单条合同
     * @param id 合同ID
     * @return Excel 文件字节数组
     */
    byte[] exportAgreement(Long id);
}
