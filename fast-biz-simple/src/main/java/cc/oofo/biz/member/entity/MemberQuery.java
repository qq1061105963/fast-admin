package cc.oofo.biz.member.entity;

import lombok.Data;

/**
 * 本单位用户查询参数。
 *
 * @author jlqj 重构
 */
@Data
public class MemberQuery {

    private String username;

    private String nickname;

    private Integer status;

    private long page = 1;

    private long pageSize = 20;

    public long safePage() {
        return Math.max(page, 1);
    }

    public long safePageSize() {
        return Math.min(Math.max(pageSize, 1), 100);
    }

    public long offset() {
        return (safePage() - 1) * safePageSize();
    }
}
