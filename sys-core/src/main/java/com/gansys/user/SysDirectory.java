package com.gansys.user;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 用户目录查询。业务后端不直连 gansys 用户库，只通过 sys-server 的内部目录接口取展示信息。
 */
public interface SysDirectory {

    Optional<SysUser> findById(Long id);

    Optional<SysUser> findByUsername(String username);

    List<SysUser> findByIds(Collection<Long> ids);
}
