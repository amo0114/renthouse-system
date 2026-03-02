package com.snowvictor.renthousebackend.modules.repair.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.repair.dto.RepairCompleteDTO;
import com.snowvictor.renthousebackend.modules.repair.dto.RepairOrderDTO;
import com.snowvictor.renthousebackend.modules.repair.dto.RepairRejectDTO;
import com.snowvictor.renthousebackend.modules.repair.service.RepairOrderService;
import com.snowvictor.renthousebackend.modules.repair.vo.RepairOrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 报修工单表 前端控制器
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@RestController
@RequestMapping("/repair/repairOrder")
@RequiredArgsConstructor
@Tag(name = "报修工单管理")
public class RepairOrderController {

    private final RepairOrderService repairOrderService;

    @Operation(summary = "提交报修申请")
    @PostMapping("/submit")
    @OperLog(module = "报修管理", operation = "提交报修申请")
    public Result<Void> submit(@Validated @RequestBody RepairOrderDTO dto) {
        repairOrderService.submit(dto);
        return Result.success();
    }

    @Operation(summary = "我的报修列表(租客)")
    @GetMapping("/myPage")
    public Result<IPage<RepairOrderVO>> myPage(PageQuery pageQuery, @RequestParam(required = false) Integer status) {
        return Result.success(repairOrderService.queryMyPage(pageQuery, status));
    }

    @Operation(summary = "房东报修列表(房东)")
    @GetMapping("/landlordPage")
    public Result<IPage<RepairOrderVO>> landlordPage(PageQuery pageQuery, @RequestParam(required = false) Integer status) {
        return Result.success(repairOrderService.queryLandlordPage(pageQuery, status));
    }

    @Operation(summary = "房东受理报修")
    @PutMapping("/handle/{id}")
    @OperLog(module = "报修管理", operation = "受理报修")
    public Result<Void> handle(@PathVariable Long id) {
        repairOrderService.handleOrder(id);
        return Result.success();
    }

    @Operation(summary = "房东完成报修并结算")
    @PutMapping("/complete/{id}")
    @OperLog(module = "报修管理", operation = "完成报修")
    public Result<Void> complete(@PathVariable Long id, @Validated @RequestBody RepairCompleteDTO dto) {
        repairOrderService.completeOrder(id, dto);
        return Result.success();
    }

    @Operation(summary = "房东拒绝报修")
    @PutMapping("/reject/{id}")
    @OperLog(module = "报修管理", operation = "拒绝报修")
    public Result<Void> reject(@PathVariable Long id, @Validated @RequestBody RepairRejectDTO dto) {
        repairOrderService.rejectOrder(id, dto);
        return Result.success();
    }

    @Operation(summary = "取消报修(租客)")
    @PutMapping("/cancel/{id}")
    @OperLog(module = "报修管理", operation = "取消报修")
    public Result<Void> cancel(@PathVariable Long id) {
        repairOrderService.cancelOrder(id);
        return Result.success();
    }

    @Operation(summary = "评价工单(租客)")
    @PutMapping("/score/{id}")
    @OperLog(module = "报修管理", operation = "评价报修工单")
    public Result<Void> score(@PathVariable Long id, @RequestParam Byte score) {
        repairOrderService.rateOrder(id, score);
        return Result.success();
    }
}
