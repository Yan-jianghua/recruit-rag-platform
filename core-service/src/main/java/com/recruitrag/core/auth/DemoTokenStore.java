package com.recruitrag.core.auth;


import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.recruitrag.core.access.Principal;
import com.recruitrag.core.access.Role;

import tools.jackson.databind.json.JsonMapper;


@Component
public class DemoTokenStore {
    //日志对象
    private static final Logger log = LoggerFactory.getLogger(DemoTokenStore.class);

    //设置令牌的字符数
    private static final int MIN_TOKEN_LENGTH = 32;

    //令牌 -> 员工 的对照表
    private final Map<String,Principal> principalsByToken;
    
    // 构造方法。Spring 创建这个对象时会自动准备好两个参数：
    //   ① @Value("${rda.demo-tokens-file}")：从配置里取 rda.demo-tokens-file 的值（它又来自环境变量 RDA_DEMO_TOKENS_FILE）
    //   ② JsonMapper：Spring Boot 已经造好的 JSON 工具，直接「注入」进来，我们不用自己 new
    // 这就是「依赖注入」：我需要什么，写在构造方法参数里，Spring 负责递给我。
    public DemoTokenStore(@Value("${rda.demo-tokens-file}")String tokenFile, JsonMapper jsonMapper){
        // 把字符串转成 Path 对象，后面读文件要用
        Path path = Path.of(tokenFile);
        // 文件不存在就直接让启动失败
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException("找不到演示令牌文件"+path.getFileName()+"请检查环境变量RDA_DEMO_TOKENS_FILE");

        }
        // 读文件并按 TokenFile 的结构转成对象。
        TokenFile file = jsonMapper.readValue(path.toFile(),TokenFile.class);
        Map<String,Principal> map = new HashMap<>();

        for (TokenEntry entry : file.tokens()){
            // 令牌为空或太短 → 拒绝启动
            if (entry.token() == null ||entry.token().length() < MIN_TOKEN_LENGTH){
                throw new IllegalStateException("有一个演示令牌太短至少要"+MIN_TOKEN_LENGTH+"个字符组成");
            }
            Principal principal = new Principal(entry.tenantId, entry.userId, entry.role, Set.copyOf(entry.jobIds()));
            // put 返回「这个键原来对应的值」；不是 null 说明令牌重复了，两个人共用一个令牌是配置错误
            if(map.put(entry.token,principal)!= null){
                throw new IllegalStateException("演示令牌文件有重复的令牌");
            }
        }
        // Map.copyOf 复制成只读 Map，之后谁也改不了
        this.principalsByToken = Map.copyOf(map);

        log.info("已加载{}个演示令牌",principalsByToken.size());
    }
    public Optional<Principal> findByToken(String token) {
        return Optional.ofNullable(principalsByToken.get(token));
    }
    record TokenFile(List<TokenEntry> tokens){

    }
    record TokenEntry(String token, String tenantId, String userId, Role role, List<String> jobIds){

    }
}
