package com.snowvictor.renthousebackend.common.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.system.entity.SysLog;
import com.snowvictor.renthousebackend.modules.system.service.SysLogService;
import jakarta.servlet.http.HttpServletRequest;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * 操作日志AOP切面
 * 拦截标注了 @OperLog 注解的Controller方法，自动记录操作日志
 *
 * @author MoYuan
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperLogAspect {

    private final SysLogService sysLogService;
    private final ObjectMapper objectMapper;
    @Qualifier("bizAsyncExecutor")
    private final Executor bizAsyncExecutor;

    private static final String MASK = "******";
    private static final Set<String> SENSITIVE_KEYS = new HashSet<>(Arrays.asList(
            "password", "pwd", "pass", "secret", "token", "access_token", "refresh_token", "authorization"
    ));

    @Around("@annotation(operLog)")
    public Object around(ProceedingJoinPoint joinPoint, OperLog operLog) throws Throwable {
        // 获取请求信息（必须在主线程获取）
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        HttpServletRequest request = attributes != null ? attributes.getRequest() : null;

        String method = "";
        String ip = "";
        String userAgent = "";
        if (request != null) {
            method = request.getMethod() + " " + request.getRequestURI();
            ip = getClientIp(request);
            userAgent = request.getHeader("User-Agent");
        }

        // 获取当前用户信息
        Long userId = UserContext.getUserId();
        String username = UserContext.getUsername();

        // 获取请求参数
        String params = null;
        if (operLog.saveParams()) {
            params = getParams(joinPoint);
        }

        long startTime = System.currentTimeMillis();
        Object result = null;
        Throwable error = null;

        try {
            result = joinPoint.proceed();
            return result;
        } catch (Throwable e) {
            error = e;
            throw e;
        } finally {
            long costTime = System.currentTimeMillis() - startTime;
            saveSysLog(operLog, userId, username, method, params, result, error, costTime, ip, userAgent);
        }
    }

    /**
     * 保存日志到数据库
     */
    private void saveSysLog(OperLog operLog, Long userId, String username, String method,
                            String params, Object result, Throwable error, long costTime,
                            String ip, String userAgent) {
        try {
            String finalUsername = normalizeUsername(username, params);
            SysLog sysLog = new SysLog();
            sysLog.setUserId(userId);
            sysLog.setUsername(finalUsername);
            sysLog.setModule(operLog.module());
            sysLog.setOperation(operLog.operation());
            sysLog.setMethod(method);
            sysLog.setParams(maskAndTruncate(params));
            sysLog.setTime(costTime);
            sysLog.setIp(ip);
            sysLog.setUserAgent(userAgent != null && userAgent.length() > 500 ? userAgent.substring(0, 500) : userAgent);

            if (error != null) {
                sysLog.setStatus((byte) 0);
                String errorMsg = error.getMessage();
                sysLog.setErrorMsg(errorMsg != null && errorMsg.length() > 2000 ? errorMsg.substring(0, 2000) : errorMsg);
            } else {
                sysLog.setStatus((byte) 1);
                if (operLog.saveResult() && result != null) {
                    String resultStr = objectMapper.writeValueAsString(result);
                    sysLog.setResult(maskAndTruncate(resultStr));
                }
            }
            saveSysLogAsync(sysLog);
        } catch (Exception e) {
            log.error("保存操作日志失败", e);
        }
    }

    private void saveSysLogAsync(SysLog sysLog) {
        try {
            bizAsyncExecutor.execute(() -> {
                try {
                    sysLogService.save(sysLog);
                } catch (Exception e) {
                    log.error("异步保存操作日志失败", e);
                }
            });
        } catch (Exception e) {
            log.error("提交操作日志异步任务失败，降级为同步保存", e);
            try {
                sysLogService.save(sysLog);
            } catch (Exception ex) {
                log.error("降级同步保存操作日志失败", ex);
            }
        }
    }

    private String normalizeUsername(String username, String params) {
        if (username != null && !username.isBlank()) {
            return username;
        }
        String fromParams = extractUsernameFromParams(params);
        if (fromParams != null && !fromParams.isBlank()) {
            return fromParams;
        }
        return "未登录用户";
    }

    private String extractUsernameFromParams(String params) {
        if (params == null || params.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(params);
            JsonNode usernameNode = root.get("username");
            if (usernameNode != null && !usernameNode.isNull()) {
                return usernameNode.asText();
            }
            JsonNode loginDTO = root.get("loginDTO");
            if (loginDTO != null && loginDTO.has("username")) {
                return loginDTO.get("username").asText();
            }
            JsonNode registerDTO = root.get("registerDTO");
            if (registerDTO != null && registerDTO.has("username")) {
                return registerDTO.get("username").asText();
            }
        } catch (Exception e) {
            log.debug("从请求参数提取用户名失败", e);
        }
        return null;
    }

    /**
     * 获取请求参数
     */
    private String getParams(ProceedingJoinPoint joinPoint) {
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            String[] paramNames = signature.getParameterNames();
            Object[] args = joinPoint.getArgs();

            if (paramNames == null || paramNames.length == 0) {
                return null;
            }

            Map<String, Object> paramMap = new HashMap<>();
            for (int i = 0; i < paramNames.length; i++) {
                Object arg = args[i];
                // 过滤掉不可序列化的参数
                if (arg instanceof HttpServletRequest || arg instanceof HttpServletResponse
                        || arg instanceof MultipartFile) {
                    continue;
                }
                paramMap.put(paramNames[i], arg);
            }

            if (paramMap.isEmpty()) {
                return null;
            }

            return objectMapper.writeValueAsString(paramMap);
        } catch (Exception e) {
            log.warn("获取请求参数失败", e);
            return null;
        }
    }

    private String maskAndTruncate(String jsonText) {
        if (jsonText == null || jsonText.isBlank()) {
            return jsonText;
        }
        try {
            JsonNode root = objectMapper.readTree(jsonText);
            maskSensitive(root);
            String masked = objectMapper.writeValueAsString(root);
            return masked.length() > 2000 ? masked.substring(0, 2000) : masked;
        } catch (Exception e) {
            log.debug("日志字段脱敏失败，使用截断兜底", e);
            return jsonText.length() > 2000 ? jsonText.substring(0, 2000) : jsonText;
        }
    }

    private void maskSensitive(JsonNode node) {
        if (node == null || node.isNull()) {
            return;
        }
        if (node.isObject()) {
            ObjectNode objectNode = (ObjectNode) node;
            objectNode.fieldNames().forEachRemaining(field -> {
                JsonNode child = objectNode.get(field);
                if (isSensitiveKey(field)) {
                    objectNode.put(field, MASK);
                    return;
                }
                maskSensitive(child);
            });
            return;
        }
        if (node.isArray()) {
            ArrayNode arrayNode = (ArrayNode) node;
            for (JsonNode child : arrayNode) {
                maskSensitive(child);
            }
        }
    }

    private boolean isSensitiveKey(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        String lower = key.toLowerCase();
        return SENSITIVE_KEYS.stream().anyMatch(lower::contains);
    }

    /**
     * 获取客户端真实IP
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 多级代理时取第一个
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
