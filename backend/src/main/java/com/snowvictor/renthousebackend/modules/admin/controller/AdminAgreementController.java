package com.snowvictor.renthousebackend.modules.admin.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementPageQueryDTO;
import com.snowvictor.renthousebackend.modules.agreement.dto.TerminateDTO;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementDetailVO;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementPageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/agreement")
@RequiredArgsConstructor
@Tag(name = "管理端-合同管理")
@SaCheckRole("ADMIN")
public class AdminAgreementController {

    private final AgreementService agreementService;

    @Operation(summary = "合同分页列表")
    @GetMapping("/page")
    public Result<IPage<AgreementPageVO>> page(AgreementPageQueryDTO dto) {
        return Result.success(agreementService.getAdminAgreementPage(dto));
    }

    @Operation(summary = "合同详情")
    @GetMapping("/{id}")
    public Result<AgreementDetailVO> detail(@PathVariable Long id) {
        return Result.success(agreementService.getAgreementDetail(id));
    }

    @Operation(summary = "强制解约")
    @PutMapping("/{id}/terminate")
    public Result<Void> terminate(@PathVariable Long id, @Validated @RequestBody TerminateDTO dto) {
        agreementService.terminateAgreement(id, dto);
        return Result.success();
    }
}
