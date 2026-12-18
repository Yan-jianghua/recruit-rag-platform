package com.recruitrag.core.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

// 安全配置：规定哪些地址要登录、用什么方式认证、没认证时怎么回应。
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, DemoTokenStore tokenStore) throws Exception {
        // 下面是一长串「链式调用」：每个方法都返回 http 自己，所以可以一直点下去
        http
                // 关掉 CSRF 防护。它防的是「浏览器自动带 Cookie」被别的网站利用；
                .csrf(c -> c.disable())
                // 关掉「浏览器弹窗输用户名密码」的认证方式（HTTP Basic）
                .httpBasic(b -> b.disable())
                // 关掉默认的登录网页
                .formLogin(f -> f.disable())
                // 不建会话：每个请求都要自己带令牌，服务器不记「谁登录过」。
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 访问规则，从上往下匹配，先匹配上的算数：
                .authorizeHttpRequests(a -> a
                        // /health 谁都能访问，不用令牌
                        .requestMatchers("/health").permitAll()
                        // 其他所有地址都要先认证。anyRequest 必须写在最后：
                        // 写到 requestMatchers 前面，启动直接失败，报 Can't configure requestMatchers after anyRequest
                        .anyRequest().authenticated())
                // 没认证的请求访问受保护地址时，用我们自己的 401 回应
                .exceptionHandling(e -> e.authenticationEntryPoint(new JsonAuthenticationEntryPoint()))
                // 把我们的令牌过滤器插进链里，排在「匿名」过滤器前面：
                // 先认令牌；认出来了，匿名过滤器就不会再贴「匿名」标签
                .addFilterBefore(new DemoTokenAuthenticationFilter(tokenStore), AnonymousAuthenticationFilter.class);
        // 按上面的规则搭出过滤器链，交给 Spring
        return http.build();
    }
}