package com.snowvictor.renthousebackend.modules.agreement.dto;

import com.snowvictor.renthousebackend.common.entity.PageQuery;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "合同分页查询参数")
public class AgreementPageQueryDTO extends PageQuery {

    @Schema(description = "合同编号")
    private String contractNo;

    @Schema(description = "合同状态")
    private Integer status;

    @Schema(description = "合同状态列表")
    private List<Integer> statusList;

    @Schema(description = "房源ID")
    private Long houseId;

    @Schema(description = "租客/房东姓名(模糊查询)")
    private String name;
}
