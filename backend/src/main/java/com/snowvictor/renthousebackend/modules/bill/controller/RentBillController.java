package com.snowvictor.renthousebackend.modules.bill.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.bill.dto.BillPayDTO;
import com.snowvictor.renthousebackend.modules.bill.dto.DepositRefundDTO;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillQueryService;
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
    private final RentBillQueryService rentBillQueryService;

    /**
     * 获取租客视角下的账单分页列表
     * @param pageQuery 分页参数（页码、大小）
     * @param status 账单状态过滤（可选，如：0-待支付, 1-已支付）
     * @return 分页后的账单VO列表
     */
    @Operation(summary = "我的账单列表")
    @GetMapping("/myPage")
    public Result<IPage<RentBillPageVO>> myPage(PageQuery pageQuery,
                                               @RequestParam(required = false) Integer status,
                                               @RequestParam(required = false) Long agreementId,
                                               @RequestParam(required = false) Long houseId) {
        return Result.success(rentBillQueryService.queryBillPage(pageQuery, status, agreementId, houseId));
    }

    /**
     * 获取房东视角下的收租账单列表
     * 房东可以通过此接口查看与其出租房源关联的所有账单状态
     * @param pageQuery 分页参数
     * @param status 账单状态过滤
     * @return 分页后的账单VO列表
     */
    @Operation(summary = "房东账单列表")
    @GetMapping("/landlordPage")
    public Result<IPage<RentBillPageVO>> landlordPage(PageQuery pageQuery,
                                                      @RequestParam(required = false) Integer status,
                                                      @RequestParam(required = false) Long agreementId,
                                                      @RequestParam(required = false) Long houseId) {
        return Result.success(rentBillQueryService.queryLandlordBillPage(pageQuery, status, agreementId, houseId));
    }

    /**
     * 支付指定的账单
     * 目前为模拟支付，调用后会将账单状态标记为已支付并生成流水记录
     * @param id 账单唯一ID
     * @param dto 支付相关参数（支付金额、支付方式等）
     * @return 成功标识
     */
    @Operation(summary = "支付账单(模拟)")
    @PostMapping("/{id}/pay")
    @OperLog(module = "账单管理", operation = "支付账单", saveResult = false)
    public Result<Void> pay(@PathVariable Long id, @Validated @RequestBody BillPayDTO dto) {
        rentBillService.payBill(id, dto);
        return Result.success();
    }

    /**
     * 房东退还押金
     * 仅房东可操作，支持全额或部分退款
     * @param id 押金账单ID
     * @param dto 退款参数
     * @return 成功标识
     */
    @Operation(summary = "退还押金")
    @PostMapping("/{id}/refund")
    @OperLog(module = "账单管理", operation = "退还押金")
    public Result<Void> refundDeposit(@PathVariable Long id, @Validated @RequestBody DepositRefundDTO dto) {
        rentBillService.refundDeposit(id, dto);
        return Result.success();
    }
}
