package com.snowvictor.renthousebackend.modules.admin.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.agreement.dto.AgreementPageQueryDTO;
import com.snowvictor.renthousebackend.modules.agreement.dto.TerminateDTO;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementQueryService;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementDetailVO;
import com.snowvictor.renthousebackend.modules.agreement.vo.AgreementPageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/admin/agreement")
@RequiredArgsConstructor
@Tag(name = "管理端-合同管理")
@SaCheckRole("ADMIN")
public class AdminAgreementController {

    private final AgreementService agreementService;
    private final AgreementQueryService agreementQueryService;

    @Operation(summary = "合同分页列表")
    @GetMapping("/page")
    public Result<IPage<AgreementPageVO>> page(AgreementPageQueryDTO dto) {
        return Result.success(agreementQueryService.getAdminAgreementPage(dto));
    }

    @Operation(summary = "合同详情")
    @GetMapping("/{id}")
    public Result<AgreementDetailVO> detail(@PathVariable Long id) {
        return Result.success(agreementQueryService.getAgreementDetail(id));
    }

    @Operation(summary = "强制解约")
    @PutMapping("/{id}/terminate")
    @OperLog(module = "合同管理", operation = "强制解约")
    public Result<Void> terminate(@PathVariable Long id, @Validated @RequestBody TerminateDTO dto) {
        agreementService.terminateAgreement(id, dto);
        return Result.success();
    }

    @Operation(summary = "导出单条合同")
    @GetMapping("/{id}/export")
    @OperLog(module = "合同管理", operation = "导出合同")
    public void export(@PathVariable Long id, HttpServletResponse response) throws IOException {
        byte[] data = agreementQueryService.exportAgreement(id);

        String fileName = "合同_" + id + ".xlsx";
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment;filename=" +
                URLEncoder.encode(fileName, StandardCharsets.UTF_8));
        response.getOutputStream().write(data);
        response.getOutputStream().flush();
    }
}
