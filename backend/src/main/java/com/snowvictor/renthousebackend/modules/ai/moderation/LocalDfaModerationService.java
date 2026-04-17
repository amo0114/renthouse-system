package com.snowvictor.renthousebackend.modules.ai.moderation;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 本地 DFA（确定有限自动机）敏感词审核实现。
 * <p>
 * 词库来源：{@code classpath:moderation/sensitive-words.txt}（每行一个词，# 开头为注释）。
 * 启动时构建字典树；订阅 Redis channel {@code rent:ai:moderation:reload} 实现运行时热更新。
 * </p>
 * <p>
 * 注意：默认词库仅包含示例占位符，生产环境必须替换为合规词库。
 * </p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "ai.moderation.provider", havingValue = "local", matchIfMissing = true)
public class LocalDfaModerationService implements ContentModerationService {

    private static final String DICT_PATH = "classpath:moderation/sensitive-words.txt";
    private static final String RELOAD_CHANNEL = "rent:ai:moderation:reload";
    private static final String MASKED_TIP = "您的内容中包含不合规信息，请调整后再试。";

    private final ResourceLoader resourceLoader;
    private final RedisMessageListenerContainer redisMessageListenerContainer;
    private final PromptInjectionDetector injectionDetector;

    /** DFA 根节点，AtomicReference 保证热更新时读取无锁一致 */
    private final AtomicReference<TrieNode> rootRef = new AtomicReference<>(new TrieNode());

    @Value("${ai.moderation.enabled:true}")
    private boolean enabled;

    public LocalDfaModerationService(ResourceLoader resourceLoader,
                                     RedisMessageListenerContainer redisMessageListenerContainer,
                                     PromptInjectionDetector injectionDetector) {
        this.resourceLoader = resourceLoader;
        this.redisMessageListenerContainer = redisMessageListenerContainer;
        this.injectionDetector = injectionDetector;
    }

    @PostConstruct
    public void init() {
        reload();
        redisMessageListenerContainer.addMessageListener(new ReloadListener(), new ChannelTopic(RELOAD_CHANNEL));
        log.info("LocalDfaModerationService initialized, subscribed to channel={}", RELOAD_CHANNEL);
    }

    @Override
    public ModerationResult check(String text, CheckScene scene) {
        if (!enabled || text == null || text.isEmpty()) {
            return ModerationResult.pass();
        }
        // 1. Prompt 注入检测（仅入参）
        if (scene == CheckScene.INPUT) {
            List<String> injectionHits = injectionDetector.detect(text);
            if (!injectionHits.isEmpty()) {
                return ModerationResult.builder()
                        .blocked(true)
                        .ruleType("PROMPT_INJECTION")
                        .hitWords(injectionHits)
                        .userMessage("系统检测到可能的指令注入，请换种表达方式。")
                        .build();
            }
        }
        // 2. 敏感词 DFA 匹配
        List<String> hits = matchAll(text);
        if (hits.isEmpty()) {
            return ModerationResult.pass();
        }
        return ModerationResult.builder()
                .blocked(true)
                .ruleType("SENSITIVE_WORD")
                .hitWords(hits)
                .userMessage(MASKED_TIP)
                .build();
    }

    /** 从词库重建 DFA。线程安全，可在热更新时调用。 */
    public synchronized void reload() {
        Resource resource = resourceLoader.getResource(DICT_PATH);
        if (!resource.exists()) {
            log.warn("Sensitive-words dict not found: {}", DICT_PATH);
            return;
        }
        TrieNode newRoot = new TrieNode();
        int count = 0;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String word = line.trim();
                if (word.isEmpty() || word.startsWith("#")) continue;
                addWord(newRoot, word.toLowerCase(Locale.ROOT));
                count++;
            }
        } catch (Exception e) {
            log.error("Reload sensitive-words failed", e);
            return;
        }
        rootRef.set(newRoot);
        log.info("Sensitive-words dict reloaded, count={}", count);
    }

    private void addWord(TrieNode root, String word) {
        TrieNode node = root;
        for (int i = 0; i < word.length(); i++) {
            node = node.children.computeIfAbsent(word.charAt(i), c -> new TrieNode());
        }
        node.end = true;
        node.word = word;
    }

    private List<String> matchAll(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        TrieNode root = rootRef.get();
        List<String> hits = new ArrayList<>();
        for (int i = 0; i < lower.length(); i++) {
            TrieNode node = root;
            for (int j = i; j < lower.length(); j++) {
                TrieNode next = node.children.get(lower.charAt(j));
                if (next == null) break;
                if (next.end) {
                    hits.add(next.word);
                    i = j; // 跳过已匹配段
                    break;
                }
                node = next;
            }
        }
        return hits;
    }

    private static class TrieNode {
        final Map<Character, TrieNode> children = new HashMap<>();
        boolean end;
        String word;
    }

    private class ReloadListener implements MessageListener {
        @Override
        public void onMessage(Message message, byte[] pattern) {
            log.info("Received moderation dict reload signal");
            reload();
        }
    }
}
