package cc.oofo.biz.member.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 当前单位的可选部门。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MemberDeptVo {

    private String id;

    private String name;
}
