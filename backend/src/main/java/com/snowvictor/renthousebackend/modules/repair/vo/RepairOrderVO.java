package com.snowvictor.renthousebackend.modules.repair.vo;

import com.snowvictor.renthousebackend.modules.repair.entity.RepairOrder;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class RepairOrderVO extends RepairOrder {
    /**
     * 房源标题
     */
    private String houseTitle;

    /**
     * 房源名称（兼容 admin 新页面）
     */
    private String houseName;

    /**
     * 房源地址
     */
    private String houseAddress;

    /**
     * 房间数
     */
    private Integer roomNum;
    
    /**
     * 房东姓名
     */
    private String landlordName;

    /**
     * 租客姓名
     */
    private String tenantName;

    /**
     * 报修人姓名（优先真实姓名）
     */
    private String userName;

    /**
     * 报修人账号
     */
    private String userUsername;

    /**
     * 报修类型名称（字典翻译）
     */
    private String typeName;
}
