package com.snowvictor.renthousebackend.common.task;

import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 数据清洗任务
 * 定期清理过期/无用的业务数据，保持数据库整洁
 *
 * <p>清洗规则：
 * <table border="1">
 *   <tr><th>数据类型</th><th>清洗条件</th><th>保留天数</th></tr>
 *   <tr><td>已取消预约</td><td>status=2</td><td>30天</td></tr>
 *   <tr><td>已爽约预约</td><td>status=4</td><td>30天</td></tr>
 *   <tr><td>已结束合同</td><td>status IN (4,5,6)</td><td>90天</td></tr>
 *   <tr><td>浏览历史</td><td>-</td><td>180天</td></tr>
 *   <tr><td>已读系统消息</td><td>is_read=1</td><td>90天</td></tr>
 *   <tr><td>已删除聊天消息</td><td>is_deleted=1</td><td>30天</td></tr>
 * </table>
 *
 * <p>建议 cron：0 0 4 * * ?（每日凌晨4点执行）
 *
 * @author MoYuan
 * @date 2026/02/21
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataCleanupTask {

    private final JdbcTemplate jdbcTemplate;

    /**
     * 数据清洗任务入口
     * 按顺序执行各类数据的清理
     */
    @XxlJob("dataCleanupTask")
    public void cleanup() {
        long startTime = System.currentTimeMillis();
        int totalDeleted = 0;

        XxlJobHelper.log("========== 数据清洗任务开始 ==========");

        // 1. 清理已取消/爽约的预约（30天前）
        totalDeleted += cleanupCancelledAppointments();

        // 2. 清理作废合同（90天前）
        totalDeleted += cleanupVoidedAgreements();

        // 3. 清理浏览历史（180天前）
        totalDeleted += cleanupBrowsingHistory();

        // 4. 清理已读系统消息（90天前）
        totalDeleted += cleanupReadMessages();

        // 5. 清理已删除聊天消息（30天前）
        totalDeleted += cleanupDeletedChatMessages();

        long cost = System.currentTimeMillis() - startTime;
        XxlJobHelper.log("========== 数据清洗任务完成，共删除 {} 条，耗时 {} ms ==========", totalDeleted, cost);
        log.info("[DATA-CLEANUP] done, totalDeleted={}, cost={}ms", totalDeleted, cost);
    }

    /**
     * 清理已取消/爽约的预约
     * 条件：status IN (2,4) AND update_time < 30天前
     *
     * @return 删除条数
     */
    private int cleanupCancelledAppointments() {
        String cutoffDate = getDateStr(30);
        String sql = "DELETE FROM appointment WHERE status IN (2, 4) AND update_time < ?";
        int deleted = jdbcTemplate.update(sql, cutoffDate);
        XxlJobHelper.log("[预约清理] 已取消/爽约预约删除 {} 条, 截止日期: {}", deleted, cutoffDate);
        log.info("[DATA-CLEANUP] cancelled appointments deleted: {}", deleted);
        return deleted;
    }

    /**
     * 清理已结束合同（已到期/已解约/已作废）
     * 条件：status IN (4, 5, 6) AND update_time < 90天前
     *
     * @return 删除条数
     */
    private int cleanupVoidedAgreements() {
        String cutoffDate = getDateStr(90);
        String sql = "DELETE FROM agreement WHERE status IN (4, 5, 6) AND update_time < ?";
        int deleted = jdbcTemplate.update(sql, cutoffDate);
        XxlJobHelper.log("[合同清理] 已结束合同删除 {} 条, 截止日期: {}", deleted, cutoffDate);
        log.info("[DATA-CLEANUP] ended agreements deleted: {}", deleted);
        return deleted;
    }

    /**
     * 清理浏览历史
     * 条件：create_time < 180天前
     *
     * @return 删除条数
     */
    private int cleanupBrowsingHistory() {
        String cutoffDate = getDateStr(180);
        String sql = "DELETE FROM browsing_history WHERE create_time < ?";
        int deleted = jdbcTemplate.update(sql, cutoffDate);
        XxlJobHelper.log("[浏览历史清理] 删除 {} 条, 截止日期: {}", deleted, cutoffDate);
        log.info("[DATA-CLEANUP] browsing history deleted: {}", deleted);
        return deleted;
    }

    /**
     * 清理已读系统消息
     * 条件：is_read = 1 AND create_time < 90天前
     *
     * @return 删除条数
     */
    private int cleanupReadMessages() {
        String cutoffDate = getDateStr(90);
        String sql = "DELETE FROM sys_message WHERE is_read = 1 AND create_time < ?";
        int deleted = jdbcTemplate.update(sql, cutoffDate);
        XxlJobHelper.log("[系统消息清理] 已读消息删除 {} 条, 截止日期: {}", deleted, cutoffDate);
        log.info("[DATA-CLEANUP] read messages deleted: {}", deleted);
        return deleted;
    }

    /**
     * 清理已删除聊天消息
     * 条件：is_deleted = 1 AND update_time < 30天前
     *
     * @return 删除条数
     */
    private int cleanupDeletedChatMessages() {
        String cutoffDate = getDateStr(30);
        String sql = "DELETE FROM chat_message WHERE is_deleted = 1 AND create_time < ?";
        int deleted = jdbcTemplate.update(sql, cutoffDate);
        XxlJobHelper.log("[聊天消息清理] 已删除消息物理删除 {} 条, 截止日期: {}", deleted, cutoffDate);
        log.info("[DATA-CLEANUP] deleted chat messages purged: {}", deleted);
        return deleted;
    }

    /**
     * 计算截止日期字符串
     *
     * @param daysAgo 保留天数
     * @return 格式化的日期字符串（yyyy-MM-dd HH:mm:ss）
     */
    private String getDateStr(int daysAgo) {
        LocalDate date = LocalDate.now().minusDays(daysAgo);
        return date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) + " 00:00:00";
    }
}
