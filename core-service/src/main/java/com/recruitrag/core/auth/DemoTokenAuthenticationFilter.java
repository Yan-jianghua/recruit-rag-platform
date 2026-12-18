package com.recruitrag.core.auth;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import com.recruitrag.core.access.Principal;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

  
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;

//继承父类，父类保证一个请求只调用我们一次；我们只需要写doFilterInternal
public class DemoTokenAuthenticationFilter extends OncePerRequestFilter{

    //请求头里令牌前面的固定字样
    private static final String BEARER_PREFIX = "Bearer ";

    //查令牌用的仓库，由构造方法传进来
    private final DemoTokenStore tokenStore;

    //构造方法：SecurityConfig 创建过滤器时把仓库递进来
    public DemoTokenAuthenticationFilter(DemoTokenStore tokenStore){
        this.tokenStore = tokenStore;
    }
    
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null &&header.startsWith(BEARER_PREFIX)){
            String token = header.substring(BEARER_PREFIX.length()).strip();
            Optional<Principal> found = tokenStore.findByToken(token);
            if (found.isPresent()){
            Principal principal = found.get();
            UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of(new SimpleGrantedAuthority("ROLE_"+ principal.role().name())));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }
        filterChain.doFilter(request,response);
    }
}