package com.cms;

import com.cms.config.SpringConfig;
import com.cms.util.SensitiveWordFilter;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit4.SpringRunner;

import javax.sql.DataSource;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** DFA 敏感词过滤器：最长匹配、命中检测与热刷新测试（JUnit 4） */
@RunWith(SpringRunner.class)
@ContextConfiguration(classes = SpringConfig.class)
public class SensitiveWordFilterTest {

    private static final String WORD_ALPHA = "UT_SW_ALPHA";
    private static final String WORD_BETA = "UT_SW_BETA";
    private static final String WORD_LONG = "UT_SW_LONG";
    private static final String WORD_LONGER = "UT_SW_LONGER";

    @Autowired
    private SensitiveWordFilter filter;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbc;

    @Before
    public void setUp() {
        jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM cms_sensitive_word WHERE word LIKE 'UT_SW_%'");
        insertWord(WORD_ALPHA, 1);
        insertWord(WORD_BETA, 1);
        insertWord(WORD_LONG, 1);
        insertWord(WORD_LONGER, 1);
        int loaded = filter.reload();
        assertTrue("至少应加载 4 个测试词，实际：" + loaded, loaded >= 4);
    }

    @After
    public void tearDown() {
        jdbc.update("DELETE FROM cms_sensitive_word WHERE word LIKE 'UT_SW_%'");
        filter.reload();
    }

    @Test
    public void filterShouldReplaceAllMatchesAndFindMatchedWords() {
        String text = "前缀 " + WORD_ALPHA + " 中间 " + WORD_BETA + " 结尾";
        String filtered = filter.filter(text);
        assertEquals("前缀 *** 中间 *** 结尾", filtered);

        Set<String> matched = filter.findMatchedWords(text);
        assertTrue(matched.contains(WORD_ALPHA));
        assertTrue(matched.contains(WORD_BETA));
    }

    @Test
    public void filterShouldPreferLongestMatch() {
        // WORD_LONG 是 WORD_LONGER 的前缀，必须整体替换为一次 ***，不能留下 ER
        assertEquals("***", filter.filter(WORD_LONGER));
        assertFalse("最长匹配后不应残留短词替换尾巴", filter.filter(WORD_LONGER).contains("ER"));
    }

    @Test
    public void reloadShouldTakeEffectAfterStatusChange() {
        // 停用 ALPHA 后热刷新：ALPHA 原样保留，BETA 仍被替换
        jdbc.update("UPDATE cms_sensitive_word SET status = 0 WHERE word = ?", WORD_ALPHA);
        filter.reload();

        String text = WORD_ALPHA + " " + WORD_BETA;
        assertEquals(WORD_ALPHA + " ***", filter.filter(text));
        assertFalse(filter.findMatchedWords(text).contains(WORD_ALPHA));

        // 重新启用并 reload，ALPHA 恢复替换
        jdbc.update("UPDATE cms_sensitive_word SET status = 1 WHERE word = ?", WORD_ALPHA);
        filter.reload();
        assertEquals("*** ***", filter.filter(text));
    }

    private void insertWord(String word, int status) {
        jdbc.update("INSERT INTO cms_sensitive_word " +
                        "(word, replace_word, status, deleted, create_by, update_by) " +
                        "VALUES (?, '***', ?, 0, 'junit', 'junit')",
                word, status);
    }
}
