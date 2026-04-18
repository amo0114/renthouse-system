package com.snowvictor.renthousebackend.modules.admin.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.ai.billing.AiTokenUsage;
import com.snowvictor.renthousebackend.modules.ai.billing.AiTokenUsageMapper;
import com.snowvictor.renthousebackend.modules.ai.moderation.AiModerationLog;
import com.snowvictor.renthousebackend.modules.ai.moderation.AiModerationLogMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Tag(name = "管理端-AI数据模块")
@RestController
@RequestMapping("/admin/ai")
@RequiredArgsConstructor
public class AdminAiController {

    private final AiTokenUsageMapper aiTokenUsageMapper;
    private final AiModerationLogMapper aiModerationLogMapper;

    @Operation(summary = "分页查询 Token 账单")
    @SaCheckPermission("admin:ai:usage:list")
    @GetMapping("/usage/page")
    public Result<IPage<AiTokenUsage>> getUsagePage(
            @RequestParam(defaultValue = "1") Long current,
            @RequestParam(defaultValue = "10") Long size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String model,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate) {
        
        LambdaQueryWrapper<AiTokenUsage> query = new LambdaQueryWrapper<>();
        if (userId != null) {
            query.eq(AiTokenUsage::getUserId, userId);
        }
        if (StringUtils.hasText(model)) {
            query.eq(AiTokenUsage::getModel, model);
        }
        if (startDate != null) {
            query.ge(AiTokenUsage::getCreateTime, LocalDateTime.of(startDate, LocalTime.MIN));
        }
        if (endDate != null) {
            query.le(AiTokenUsage::getCreateTime, LocalDateTime.of(endDate, LocalTime.MAX));
        }
        query.orderByDesc(AiTokenUsage::getCreateTime);

        Page<AiTokenUsage> page = new Page<>(current, size);
        return Result.success(aiTokenUsageMapper.selectPage(page, query));
    }

    @Operation(summary = "分页查询 AI 审核日志")
    @SaCheckPermission("admin:ai:moderation:list")
    @GetMapping("/moderation/page")
    public Result<IPage<AiModerationLog>> getModerationPage(
            @RequestParam(defaultValue = "1") Long current,
            @RequestParam(defaultValue = "10") Long size,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String scene,
            @RequestParam(required = false) String ruleType,
            @RequestParam(required = false) String action) {
            
        LambdaQueryWrapper<AiModerationLog> query = new LambdaQueryWrapper<>();
        if (userId != null) {
            query.eq(AiModerationLog::getUserId, userId);
        }
        if (StringUtils.hasText(scene)) {
            query.eq(AiModerationLog::getScene, scene);
        }
        if (StringUtils.hasText(ruleType)) {
            query.eq(AiModerationLog::getRuleType, ruleType);
        }
        if (StringUtils.hasText(action)) {
            query.eq(AiModerationLog::getAction, action);
        }
        query.orderByDesc(AiModerationLog::getCreateTime);

        Page<AiModerationLog> page = new Page<>(current, size);
        return Result.success(aiModerationLogMapper.selectPage(page, query));
    }
}