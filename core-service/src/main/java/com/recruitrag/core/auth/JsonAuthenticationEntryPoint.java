package com.recruitrag.core.auth;

import java.io.IOException;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

// Jakarta Servlet：请求和响应
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

// 401 的统一回应。implements：我们答应实现接口里规定的 commence 方法。
// 两种情况的回应一模一样：不告诉对方「令牌格式对但查无此令牌」，免得被一个个试。
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    // 重写接口方法。没认证的请求访问受保护地址时，Spring Security 调用它
    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException authException) throws IOException {
        // 状态码 401：你是谁我不知道（没认证）。SC_UNAUTHORIZED 就是 401 这个数字的常量名
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        // HTTP 标准要求 401 必须带这个头，告诉客户端「请用 Bearer 令牌来认证」
        response.setHeader("WWW-Authenticate", "Bearer");
        // 告诉客户端：响应体是 JSON
        response.setContentType("application/json");
        // 响应体的编码用 UTF-8
        response.setCharacterEncoding("UTF-8");
        // 写响应体。\" 是字符串里的双引号（不加反斜杠，Java 会以为字符串在这里结束了）
        response.getWriter().write("{\"detail\":\"Not authenticated\"}");
    }
}