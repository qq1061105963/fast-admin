package cc.oofo.biz.member.entity;

import java.util.List;

import lombok.Data;

/** 本单位用户新增/编辑参数。 */
@Data
public class MemberSaveDto {

    private String id;

    private String username;

    private String password;

    private String nickname;

    private String phone;

    private String email;

    private Integer status;

    private String deptId;

    private List<String> roleIds;
}
