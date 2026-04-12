package com.snowvictor.renthousebackend.modules.agreement.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementApplyDTO;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementPageQueryDTO;
import com.snowvictor.renthousebackend.modules.agreement.dto.SignDTO;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementQueryService;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementDetailVO;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementPageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 租赁合同表 前端控制器
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@RestController
@RequestMapping("/agreement")
@RequiredArgsConstructor
@Tag(name = "合同管理")
public class AgreementController {

    private final AgreementService agreementService;
    private final AgreementQueryService agreementQueryService;

    @Operation(summary = "租客创建合同申请")
    @PostMapping("/create")
    @OperLog(module = "合同管理", operation = "创建合同申请")
    public Result<Void> create(@Validated @RequestBody AgreementApplyDTO dto) {
        agreementService.createAgreement(dto);
        return Result.success();
    }

    @Operation(summary = "我的合同列表(租客)")
    @GetMapping("/myPage")
    public Result<IPage<AgreementPageVO>> myPage(AgreementPageQueryDTO dto) {
        return Result.success(agreementQueryService.getTenantAgreementPage(dto));
    }

    @Operation(summary = "房东/管理员合同列表")
    @GetMapping("/landlordPage")
    public Result<IPage<AgreementPageVO>> landlordPage(AgreementPageQueryDTO dto) {
        return Result.success(agreementQueryService.getLandlordAgreementPage(dto));
    }

    @Operation(summary = "合同详情")
    @GetMapping("/detail/{id}")
    public Result<AgreementDetailVO> detail(@PathVariable Long id) {
        return Result.success(agreementQueryService.getAgreementDetail(id));
    }

    @Operation(summary = "租客签署")
    @PostMapping("/tenantSign/{id}")
    @OperLog(module = "合同管理", operation = "租客签署合同")
    public Result<Void> tenantSign(@PathVariable Long id, @Valid @RequestBody SignDTO dto) {
        agreementService.tenantSign(id, dto.getSignUrl());
        return Result.success();
    }

    @Operation(summary = "房东签署")
    @PostMapping("/landlordSign/{id}")
    @OperLog(module = "合同管理", operation = "房东签署合同")
    public Result<Void> landlordSign(@PathVariable Long id, @Valid @RequestBody SignDTO dto) {
        agreementService.landlordSign(id, dto.getSignUrl());
        return Result.success();
    }

    @Operation(summary = "房东审批通过")
    @PostMapping("/approve/{id}")
    @OperLog(module = "合同管理", operation = "审批通过合同")
    public Result<Void> approve(@PathVariable Long id) {
        agreementService.approveAgreement(id);
        return Result.success();
    }

    @Operation(summary = "房东拒绝")
    @PostMapping("/reject/{id}")
    @OperLog(module = "合同管理", operation = "拒绝合同申请")
    public Result<Void> reject(@PathVariable Long id) {
        agreementService.rejectAgreement(id);
        return Result.success();
    }

    @Operation(summary = "租客取消申请")
    @PostMapping("/cancel/{id}")
    @OperLog(module = "合同管理", operation = "取消合同申请")
    public Result<Void> cancel(@PathVariable Long id) {
        agreementService.cancelAgreement(id);
        return Result.success();
    }
}
