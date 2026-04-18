package com.snowvictor.renthousebackend.modules.ai.tools;

/**
 * AI Tool 执行异常。
 * <p>
 * 用于写操作路径：参数校验失败、访问拒绝、并发冲突、token 失效等业务错误。
 * 上层 Advisor / ToolCallback 装饰可捕获后转换为 {@code event:tool_error}，
 * {@link #userMessage} 为对终端用户可见的简短提示。
 */
public class ToolExecutionException extends RuntimeException {

    private final String errorType;
    private final String userMessage;

    public ToolExecutionException(String errorType, String userMessage) {
        super(userMessage);
        this.errorType = errorType;
        this.userMessage = userMessage;
    }

    public ToolExecutionException(String errorType, String userMessage, Throwable cause) {
        super(userMessage, cause);
        this.errorType = errorType;
        this.userMessage = userMessage;
    }

    public String getErrorType() {
        return errorType;
    }

    public String getUserMessage() {
        return userMessage;
    }
}
