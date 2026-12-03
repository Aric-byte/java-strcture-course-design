package com.cms.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.cms.common.ArticleStatus;
import com.cms.common.SecurityContext;
import com.cms.entity.CmsCategory;
import com.cms.entity.CmsMedia;
import com.cms.entity.CmsTag;
import com.cms.mapper.CmsCategoryMapper;
import com.cms.mapper.CmsMediaMapper;
import com.cms.mapper.CmsTagMapper;
import com.cms.mapper.StatsMapper;
import com.cms.service.StatsService;
import com.cms.vo.LoginUserVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 分角色工作台统计业务实现 */
@Service
public class StatsServiceImpl implements StatsService {

    @Autowired
    private StatsMapper statsMapper;

    @Autowired
    private CmsCategoryMapper categoryMapper;

    @Autowired
    private CmsTagMapper tagMapper;

    @Autowired
    private CmsMediaMapper mediaMapper;

    @Override
    public Map<String, Object> getDashboardStats() {
        LoginUserVO current = SecurityContext.get();
        Map<Integer, Long> globalCounts = toStatusMap(statsMapper.countByStatus(null));

        long draft = globalCounts.getOrDefault(ArticleStatus.DRAFT, 0L);
        long pending = globalCounts.getOrDefault(ArticleStatus.PENDING, 0L);
        long published = globalCounts.getOrDefault(ArticleStatus.PUBLISHED, 0L);
        long rejected = globalCounts.getOrDefault(ArticleStatus.REJECTED, 0L);
        long offline = globalCounts.getOrDefault(ArticleStatus.OFFLINE, 0L);
        long total = draft + pending + published + rejected + offline;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("roles", current != null && current.getRoles() != null ? current.getRoles() : List.of());
        result.put("totalArticles", total);
        result.put("draftCount", draft);
        result.put("pendingCount", pending);
        result.put("publishedCount", published);
        result.put("rejectedCount", rejected);
        result.put("offlineCount", offline);
        result.put("totalViews", statsMapper.sumTotalViews());
        result.put("totalCategories", categoryMapper.selectCount(new LambdaQueryWrapper<CmsCategory>()));
        result.put("totalTags", tagMapper.selectCount(new LambdaQueryWrapper<CmsTag>()));
        result.put("totalMedia", mediaMapper.selectCount(new LambdaQueryWrapper<CmsMedia>()));

        if (current != null && current.getId() != null) {
            Map<Integer, Long> myCounts = toStatusMap(statsMapper.countByStatus(current.getId()));
            result.put("myDraftCount", myCounts.getOrDefault(ArticleStatus.DRAFT, 0L));
            result.put("myPendingCount", myCounts.getOrDefault(ArticleStatus.PENDING, 0L));
            result.put("myPublishedCount", myCounts.getOrDefault(ArticleStatus.PUBLISHED, 0L));
            result.put("myRejectedCount", myCounts.getOrDefault(ArticleStatus.REJECTED, 0L));
        }

        result.put("categoryDistribution", statsMapper.selectCategoryDistribution());
        result.put("topArticles", statsMapper.selectTopPublishedArticles(5));
        return result;
    }

    private Map<Integer, Long> toStatusMap(List<Map<String, Object>> rows) {
        Map<Integer, Long> map = new HashMap<>();
        if (rows == null) {
            return map;
        }
        for (Map<String, Object> row : rows) {
            Object stObj = row.get("status");
            Object cntObj = row.get("cnt");
            if (stObj instanceof Number && cntObj instanceof Number) {
                map.put(((Number) stObj).intValue(), ((Number) cntObj).longValue());
            }
        }
        return map;
    }
}
