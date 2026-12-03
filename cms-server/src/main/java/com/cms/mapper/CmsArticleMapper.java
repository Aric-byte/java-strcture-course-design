package com.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cms.annotation.DataScope;
import com.cms.dto.ArticleQueryDTO;
import com.cms.entity.CmsArticle;
import com.cms.vo.ArticleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 文章持久层：单表 CRUD 走 BaseMapper，分页列表与详情走 XML LEFT JOIN 避免 N+1。
 *
 * <p>两条需要重点关注的方法：</p>
 * <ul>
 *   <li>{@link #selectArticlePage} 标了 {@link DataScope}：编辑角色查询时由
 *       MP 数据权限拦截器自动追加 author_id 过滤，见 {@code CmsDataPermissionHandler}；</li>
 *   <li>{@link #updateStatusWithCas}：状态变更用 CAS（compare-and-set）写法，
 *       避免两个审核员同时点「通过」把流程改乱。</li>
 * </ul>
 */
@Mapper
public interface CmsArticleMapper extends BaseMapper<CmsArticle> {

    /** 文章分页检索（LEFT JOIN 分类/作者/审核人），编辑角色只看自己 */
    @DataScope(tableAlias = "a", userColumn = "author_id")
    IPage<ArticleVO> selectArticlePage(Page<ArticleVO> page, @Param("q") ArticleQueryDTO query);

    ArticleVO selectArticleDetail(@Param("id") Long id);

    /**
     * 带前置状态校验的状态更新（CAS）。
     *
     * @param articleId   文章ID
     * @param fromStatus  期望的当前状态，SQL 里作为 WHERE 条件
     * @param toStatus    目标状态
     * @param auditorId   操作人ID（提交审核时可为空）
     * @param auditRemark 审核意见，可为空
     * @param publishTime 发布时间，仅终审通过/批量发布时传入，其余传 null 会清空
     * @return 受影响行数：1 表示抢到了这次流转，0 表示状态已被别人改过
     */
    int updateStatusWithCas(@Param("articleId") Long articleId,
                            @Param("fromStatus") Integer fromStatus,
                            @Param("toStatus") Integer toStatus,
                            @Param("auditorId") Long auditorId,
                            @Param("auditRemark") String auditRemark,
                            @Param("publishTime") LocalDateTime publishTime);
}
