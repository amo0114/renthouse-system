package com.snowvictor.renthousebackend.modules.ai.tools.result;

import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import com.snowvictor.renthousebackend.modules.bill.vo.RentBillPageVO;

import java.math.BigDecimal;
import java.util.List;

/**
 * 账单列表结果（精简版）
 */
public record BillListResult(
        Integer pageNo,
        Integer pageSize,
        Long total,
        Boolean hasMore,
        List<BillItem> list
) {
    public record BillItem(
            Long id,
            String billNo,
            Long houseId,
            String houseTitle,
            String billMonth,
            Integer billType,
            BigDecimal totalAmount,
            String dueDate,
            Integer status,
            String statusName
    ) {}

    public static BillItem from(RentBillPageVO vo) {
        return new BillItem(
                vo.getId(),
                vo.getBillNo(),
                vo.getHouseId(),
                vo.getHouseTitle(),
                vo.getBillMonth(),
                vo.getBillType() != null ? vo.getBillType().intValue() : null,
                vo.getTotalAmount(),
                vo.getDueDate() != null ? vo.getDueDate().toString() : null,
                vo.getStatus() != null ? vo.getStatus().getCode() : null,
                statusName(vo.getStatus())
        );
    }

    private static String statusName(BillStatusEnum status) {
        return status != null ? status.getName() : "未知";
    }
}
