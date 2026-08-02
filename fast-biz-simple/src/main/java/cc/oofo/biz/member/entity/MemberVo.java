package cc.oofo.biz.member.entity;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;

/** 本单位用户列表行。 */
@Data
public class MemberVo {

    private String id;

    private String username;

    private String nickname;

    private String phone;

    private String email;

    private Integer status;

    private String deptId;

    private String deptName;

    private List<String> roleIds = new ArrayList<>();

    private List<String> roleNames = new ArrayList<>();

    private Timestamp createdAt;

    private Boolean currentUser;
}
