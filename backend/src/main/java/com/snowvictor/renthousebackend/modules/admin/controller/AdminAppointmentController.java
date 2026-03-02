package com.snowvictor.renthousebackend.modules.admin.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.admin.dto.AdminAppointmentPageQueryDTO;
import com.snowvictor.renthousebackend.modules.appointment.service.AppointmentService;
import com.snowvictor.renthousebackend.modules.appointment.vo.AppointmentDetailVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "管理端-预约模块")
@RestController
@RequestMapping("/admin/appointment")
@RequiredArgsConstructor
public class AdminAppointmentController {

    private final AppointmentService appointmentService;

    /**
     * 管理端预约分页查询
     */
    @Operation(summary = "管理端预约分页查询")
    @GetMapping("/page")
    public Result<Page<AppointmentDetailVO>> page(AdminAppointmentPageQueryDTO queryDTO) {
        Page<AppointmentDetailVO> page = appointmentService.adminPage(queryDTO);
        return Result.success(page);
    }

    /**
     * 管理端预约详情
     */
    @Operation(summary = "管理端预约详情")
    @GetMapping("/{id}")
    public Result<AppointmentDetailVO> detail(@PathVariable Long id) {
        AppointmentDetailVO vo = appointmentService.getDetailForAdmin(id);
        return Result.success(vo);
    }
}
