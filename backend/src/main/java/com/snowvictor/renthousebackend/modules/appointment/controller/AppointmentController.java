package com.snowvictor.renthousebackend.modules.appointment.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentCancelDTO;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentCreateDTO;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentQueryDTO;
import com.snowvictor.renthousebackend.modules.appointment.service.AppointmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import com.snowvictor.renthousebackend.modules.appointment.vo.AppointmentDetailVO;

/**
 * <p>
 * 预约看房表 前端控制器
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Tag(name = "预约模块")
@RestController
@RequestMapping("/appointment")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;
    @Operation(summary = "创建预约",description = "h5端预约看房")
    @PostMapping("/create")
    @OperLog(module = "预约管理", operation = "创建预约")
    public Result<Long> createAppointment(@RequestBody @Valid AppointmentCreateDTO appointmentCreateDTO){
        Long appointmentId = appointmentService.create(appointmentCreateDTO);
        return Result.success(appointmentId);
    }

    @Operation(summary = "我的预约分页查询")
    @GetMapping("/myPage")
    public Result<Page<AppointmentDetailVO>> myPage(AppointmentQueryDTO queryDTO) {
        Page<AppointmentDetailVO> page = appointmentService.myPage(queryDTO);
        return Result.success(page);
    }

    /**
     * 房东预约分页查询
     */
    @Operation(summary = "房东预约分页查询")
    @GetMapping("/landlordPage")
    public Result<Page<AppointmentDetailVO>> landlordPage(AppointmentQueryDTO queryDTO) {
        Page<AppointmentDetailVO> page = appointmentService.landlordPage(queryDTO);
        return Result.success(page);
    }

    /**
     * 预约详情（租客或房东可查看）
     */
    @Operation(summary = "预约详情")
    @GetMapping("/detail/{id}")
    public Result<AppointmentDetailVO> getDetail(@PathVariable Long id) {
        AppointmentDetailVO vo = appointmentService.getDetail(id);
        return Result.success(vo);
    }

    /**
     * 租客取消预约（受2小时限制）
     */
    @Operation(summary = "租客取消预约")
    @PostMapping("/cancel/{id}")
    @OperLog(module = "预约管理", operation = "租客取消预约")
    public Result<Void> cancel(@PathVariable Long id, @RequestBody(required = false) AppointmentCancelDTO cancelDTO) {
        String reason = cancelDTO == null ? null : cancelDTO.getReason();
        appointmentService.cancelByTenant(id, reason);
        return Result.success();
    }

    /**
     * 房东取消预约
     */
    @Operation(summary = "房东取消预约")
    @PostMapping("/landlordCancel/{id}")
    @OperLog(module = "预约管理", operation = "房东取消预约")
    public Result<Void> landlordCancel(@PathVariable Long id, @RequestBody(required = false) AppointmentCancelDTO cancelDTO) {
        String reason = cancelDTO == null ? null : cancelDTO.getReason();
        appointmentService.cancelByLandlord(id, reason);
        return Result.success();
    }

    /**
     * 房东确认预约
     */
    @Operation(summary = "房东确认预约")
    @PostMapping("/confirm/{id}")
    @OperLog(module = "预约管理", operation = "确认预约")
    public Result<Void> confirm(@PathVariable Long id) {
        appointmentService.confirm(id);
        return Result.success();
    }

    /**
     * 房东完成预约
     */
    @Operation(summary = "房东完成预约")
    @PostMapping("/complete/{id}")
    @OperLog(module = "预约管理", operation = "完成预约")
    public Result<Void> complete(@PathVariable Long id) {
        appointmentService.complete(id);
        return Result.success();
    }
}
