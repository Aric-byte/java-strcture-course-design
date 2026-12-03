package com.cms.util;

import java.util.regex.Pattern;

/**
 * 基础 XSS 清洗工具：过滤富文本与标题中的脚本标签、事件属性与 javascript: 协议，
 * 保留安全排版标签（如 p / ul / li / code / pre）。
 */
public final class XssUtil {

    private static final Pattern SCRIPT_TAG = Pattern.compile(
            "(?is)<\\s*(script|iframe|object|embed|style)[^>]*>.*?<\\s*/\\s*\\1\\s*>");
    private static final Pattern SINGLE_DANGEROUS_TAG = Pattern.compile(
            "(?is)<\\s*/?\\s*(script|iframe|object|embed|link|meta)[^>]*>");
    private static final Pattern EVENT_HANDLER = Pattern.compile(
            "(?i)\\s+on[a-z]+\\s*=\\s*(\"[^\"]*\"|'[^']*'|[^\\s>]+)");
    private static final Pattern JS_PROTOCOL = Pattern.compile(
            "(?i)(href|src)\\s*=\\s*([\"']?)\\s*javascript:[^\"'\\s>]*\\2");

    private XssUtil() {
    }

    public static String clean(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        String result = SCRIPT_TAG.matcher(input).replaceAll("");
        result = SINGLE_DANGEROUS_TAG.matcher(result).replaceAll("");
        result = EVENT_HANDLER.matcher(result).replaceAll("");
        result = JS_PROTOCOL.matcher(result).replaceAll("$1=\"#\"");
        return result.trim();
    }
}
