package com.snowvictor.renthousebackend.modules.admin.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.repair.service.RepairOrderService;
import com.snowvictor.renthousebackend.modules.repair.vo.RepairOrderVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端报修模块
 * @Author: MoYuan
 * @Date: 2026/1/5
 */
@Tag(name = "管理端报修模块", description = "管理员查看报修工单")
@RestController
@RequestMapping("/admin/repair")
@RequiredArgsConstructor
public class AdminRepairController {

    private final RepairOrderService repairOrderService;

    @Operation(summary = "报修工单分页查询")
    @GetMapping("/page")
    public Result<IPage<RepairOrderVO>> getPage(PageQuery pageQuery,
                                                 @RequestParam(required = false) Integer status,
                                                 @RequestParam(required = false) Byte type,
                                                 @RequestParam(required = false) String orderNo) {
        return Result.success(repairOrderService.queryAdminPage(pageQuery, status, type, orderNo));
    }
}
