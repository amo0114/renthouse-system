package com.snowvictor.renthousebackend.modules.admin.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.bill.dto.AdminBillPageQueryDTO;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillQueryService;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import com.snowvictor.renthousebackend.modules.bill.vo.AdminBillPageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/bill")
@RequiredArgsConstructor
@Tag(name = "管理端-账单管理")
@SaCheckRole("ADMIN")
public class AdminBillController {

    private final RentBillService rentBillService;
    private final RentBillQueryService rentBillQueryService;

    @Operation(summary = "账单分页")
    @GetMapping("/page")
    public Result<IPage<AdminBillPageVO>> page(AdminBillPageQueryDTO dto) {
        return Result.success(rentBillQueryService.adminPage(dto));
    }

    @Operation(summary = "账单详情")
    @GetMapping("/{id}")
    public Result<AdminBillPageVO> detail(@PathVariable Long id) {
        return Result.success(rentBillQueryService.adminDetail(id));
    }

    @Operation(summary = "核销账单")
    @PutMapping("/{id}/confirm")
    @OperLog(module = "账单管理", operation = "核销账单")
    public Result<Void> confirm(@PathVariable Long id) {
        rentBillService.adminConfirmPaid(id);
        return Result.success();
    }

    @Operation(summary = "作废账单")
    @PutMapping("/{id}/void")
    @OperLog(module = "账单管理", operation = "作废账单")
    public Result<Void> voidBill(@PathVariable Long id) {
        rentBillService.adminVoidBill(id);
        return Result.success();
    }
}
