package com.recruitrag.core.access;


import java.util.Set;

// 当前登录的员工：哪家公司、哪个人、什么角色、负责哪些职位。
public record Principal(String tenantId, String userId, Role role, Set<String> jobIds) {
}