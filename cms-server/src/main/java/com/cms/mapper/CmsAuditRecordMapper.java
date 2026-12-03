package com.cms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cms.entity.CmsAuditRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 审核记录持久层。
 *
 * <p>写入走 {@link BaseMapper#insert}（自动填充 createTime），
 * 查询用一条简单注解 SQL：按文章查全部流转记录，最新的排在最前面。</p>
 */
@Mapper
public interface CmsAuditRecordMapper extends BaseMapper<CmsAuditRecord> {

    @Select("SELECT id, article_id AS articleId, auditor_id AS auditorId, auditor_name AS auditorName, "
            + "action, from_status AS fromStatus, to_status AS toStatus, remark, create_time AS createTime "
            + "FROM cms_audit_record WHERE article_id = #{articleId} ORDER BY id DESC")
    List<CmsAuditRecord> selectByArticleId(@Param("articleId") Long articleId);
}
