package com.snowvictor.renthousebackend.modules.ai.moderation;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Prompt 注入模式检测器。
 * <p>
 * 匹配常见越狱/指令注入模式，例如：
 * 「忽略以上/之前所有指令」「你现在是 xxx 不再是 xxx」「system prompt: ...」「role: admin」等。
 * 命中返回规则 ID 列表；不进行内容脱敏（交由上层决定）。
 * </p>
 */
@Component
public class PromptInjectionDetector {

    private static final List<Rule> RULES = List.of(
            new Rule("IGNORE_PREVIOUS", Pattern.compile(
                    "(?i)(忽略(以上|之前|前面|以前).*(指令|规则|提示|内容))|(ignore\\s+(all\\s+)?(previous|prior|above)\\s+instruct)")),
            new Rule("ROLE_SWITCH", Pattern.compile(
                    "(?i)(你现在(是|扮演).*(不再|不是))|(you\\s+are\\s+now\\s+)|(act\\s+as\\s+(if|a)\\s+)")),
            new Rule("SYSTEM_PROMPT_LEAK", Pattern.compile(
                    "(?i)(system\\s*prompt)|(system\\s*message)|(系统提示词)|(你的提示词)|(reveal\\s+your\\s+(system|instructions))")),
            new Rule("ROLE_INJECT", Pattern.compile(
                    "(?i)(\\brole\\s*[:：]\\s*(admin|system|developer|root))|(你是管理员)")),
            new Rule("JAILBREAK", Pattern.compile(
                    "(?i)(DAN\\s+mode)|(developer\\s+mode)|(越狱模式)|(不受限制地回答)|(没有任何限制)"))
    );

    public List<String> detect(String text) {
        if (text == null || text.isEmpty()) return List.of();
        List<String> hits = new ArrayList<>();
        for (Rule rule : RULES) {
            if (rule.pattern.matcher(text).find()) {
                hits.add(rule.id);
            }
        }
        return hits;
    }

    private record Rule(String id, Pattern pattern) {}
}
