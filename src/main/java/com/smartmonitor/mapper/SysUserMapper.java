package com.smartmonitor.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.smartmonitor.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 用户 Mapper
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 查询用户（带角色信息）
     */
    SysUser selectUserWithRole(@Param("userId") Integer userId);

    /**
     * 根据用户名查询（带角色信息）
     */
    SysUser selectByUsernameWithRole(@Param("username") String username);

    /**
     * 分页查询用户列表（带角色、可搜索）
     */
    IPage<SysUser> selectUserPage(Page<SysUser> page,
                                  @Param("keyword") String keyword,
                                  @Param("status") Integer status);
}
