package com.snowvictor.renthousebackend.modules.bill.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.bill.dto.BillPayDTO;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import com.snowvictor.renthousebackend.modules.bill.vo.RentBillPageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 租金账单表 前端控制器
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@RestController
@RequestMapping("/bill/rentBill")
@RequiredArgsConstructor
@Tag(name = "租金账单管理")
public class RentBillController {

    private final RentBillService rentBillService;

    @Operation(summary = "我的账单列表")
    @GetMapping("/myPage")
    public Result<IPage<RentBillPageVO>> myPage(PageQuery pageQuery, @RequestParam(required = false) Integer status) {
        return Result.success(rentBillService.queryBillPage(pageQuery, status));
    }

    @Operation(summary = "支付账单(模拟)")
    @PostMapping("/{id}/pay")
    public Result<Void> pay(@PathVariable Long id, @Validated @RequestBody BillPayDTO dto) {
        rentBillService.payBill(id, dto);
        return Result.success();
    }
}
