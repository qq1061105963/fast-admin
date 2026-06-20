package cc.oofo.system.permission.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import cc.oofo.framework.core.mapper.BaseMapper;
import cc.oofo.system.permission.entity.SysUsersRoles;

/**
 * 用户和角色关联 Mapper 接口
 *
 * @author Sir丶雨轩
 * @since 2025/11/17
 */
@Mapper
public interface SysUsersRolesMapper extends BaseMapper<SysUsersRoles> {

    /**
     * 批量插入用户角色关联
     *
     * @param list 用户角色关联列表
     * @return 插入条数
     */
    int batchInsert(@Param("list") List<SysUsersRoles> list);

    /**
     * 删除指定用户的所有角色关联
     *
     * @param userId 用户ID
     */
    void deleteByUserId(@Param("userId") String userId);

    /**
     * 查询用户的角色名称列表(供首页按角色定制面板等)
     *
     * @param userId 用户ID
     * @return 角色名称列表
     */
    @Select("SELECT r.name FROM sys_users_roles ur JOIN sys_role r ON r.id = ur.role_id "
            + "WHERE ur.user_id = #{userId} AND r.is_deleted = 0")
    List<String> selectRoleNamesByUserId(@Param("userId") String userId);

}
