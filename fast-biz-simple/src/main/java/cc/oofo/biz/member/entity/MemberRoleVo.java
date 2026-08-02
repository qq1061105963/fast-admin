package cc.oofo.biz.member.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 当前管理员可以授予的角色。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MemberRoleVo {

    private String id;

    private String name;
}
