package com.snowvictor.renthousebackend.modules.bill.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.bill.service.PaymentRecordService;
import com.snowvictor.renthousebackend.modules.bill.vo.PaymentRecordPageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * <p>
 * 支付记录表 前端控制器
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@RestController
@RequestMapping("/bill/paymentRecord")
@Tag(name = "支付记录管理")
@RequiredArgsConstructor
public class PaymentRecordController {

    private final PaymentRecordService paymentRecordService;

    @Operation(summary = "房东收款记录列表")
    @GetMapping("/landlordPage")
    public Result<IPage<PaymentRecordPageVO>> landlordPage(PageQuery pageQuery,
                                                           @RequestParam(required = false) Integer status) {
        return Result.success(paymentRecordService.queryLandlordPage(pageQuery, status));
    }
}
