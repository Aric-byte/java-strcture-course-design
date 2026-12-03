package com.cms.util;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cms.entity.CmsSensitiveWord;
import com.cms.mapper.CmsSensitiveWordMapper;
import org.apache.log4j.Logger;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * DFA/Trie 敏感词过滤器。
 *
 * <p>启动时从 cms_sensitive_word 加载启用词条，构建前缀树；提供
 * {@link #findMatchedWords(String)} 检测与 {@link #filter(String)} 最长匹配替换。
 * {@link #reload()} 重建整棵树后原子替换 volatile 根节点，读请求无需加锁。</p>
 */
@Component
public class SensitiveWordFilter implements InitializingBean {

    private static final Logger log = Logger.getLogger(SensitiveWordFilter.class);
    private static final String DEFAULT_REPLACEMENT = "***";

    private final CmsSensitiveWordMapper sensitiveWordMapper;

    private volatile TrieNode root = new TrieNode();

    public SensitiveWordFilter(CmsSensitiveWordMapper sensitiveWordMapper) {
        this.sensitiveWordMapper = sensitiveWordMapper;
    }

    @Override
    public void afterPropertiesSet() {
        reload();
    }

    /**
     * 重建 Trie 树并热替换根节点。
     *
     * @return 本次加载的启用词条数
     */
    public synchronized int reload() {
        try {
            List<CmsSensitiveWord> words = sensitiveWordMapper.selectList(
                    new LambdaQueryWrapper<CmsSensitiveWord>()
                            .eq(CmsSensitiveWord::getStatus, 1));
            TrieNode newRoot = new TrieNode();
            int count = 0;
            for (CmsSensitiveWord item : words) {
                if (item == null || item.getWord() == null || item.getWord().trim().isEmpty()) {
                    continue;
                }
                String word = item.getWord().trim();
                String replacement = item.getReplaceWord() == null || item.getReplaceWord().isEmpty()
                        ? DEFAULT_REPLACEMENT : item.getReplaceWord();
                insert(newRoot, word, replacement);
                count++;
            }
            this.root = newRoot;
            log.info("敏感词库加载完成，启用词条数：" + count);
            return count;
        } catch (Exception e) {
            // 迁移脚本未执行时不应拖垮整个应用；保持空树并告警
            this.root = new TrieNode();
            log.error("敏感词库加载失败，已降级为空词库：" + e.getMessage(), e);
            return 0;
        }
    }

    /** 返回文本中命中的敏感词（去重，保留原词） */
    public Set<String> findMatchedWords(String text) {
        if (text == null || text.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> matched = new HashSet<>();
        for (int i = 0; i < text.length(); i++) {
            Match match = matchAt(text, i);
            if (match != null) {
                matched.add(match.word);
            }
        }
        return matched;
    }

    /** 最长匹配优先替换；未命中时原样返回 */
    public String filter(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            Match match = matchAt(text, i);
            if (match != null) {
                out.append(match.replacement);
                i = match.end;
            } else {
                out.append(text.charAt(i));
                i++;
            }
        }
        return out.toString();
    }

    private Match matchAt(String text, int start) {
        TrieNode node = root;
        Match last = null;
        for (int i = start; i < text.length(); i++) {
            node = node.children.get(text.charAt(i));
            if (node == null) {
                break;
            }
            if (node.word != null) {
                last = new Match(i + 1, node.word, node.replacement);
            }
        }
        return last;
    }

    private void insert(TrieNode root, String word, String replacement) {
        TrieNode node = root;
        for (int i = 0; i < word.length(); i++) {
            node = node.children.computeIfAbsent(word.charAt(i), c -> new TrieNode());
        }
        node.word = word;
        node.replacement = replacement;
    }

    private static final class TrieNode {
        private final Map<Character, TrieNode> children = new HashMap<>();
        private String word;
        private String replacement;
    }

    private static final class Match {
        private final int end;
        private final String word;
        private final String replacement;

        private Match(int end, String word, String replacement) {
            this.end = end;
            this.word = word;
            this.replacement = replacement;
        }
    }
}
