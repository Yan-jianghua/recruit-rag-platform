// 包名：和被测的 auth 包同名（测试代码放在 src/test/java 下的同名包里）
package com.recruitrag.core.auth;

// AssertJ 的 assertThat，第 5 天学过
import static org.assertj.core.api.Assertions.assertThat;
// MockMvc 造请求的方法：get("/路径")
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// MockMvc 检查响应的方法：status() 状态码、header() 响应头、content() 响应体、jsonPath() 取 JSON 里的字段
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// JDK 自带：写文件
import java.nio.file.Files;
import java.nio.file.Path;

// JUnit：@Test 测试方法；@ExtendWith 给测试类加扩展；@TempDir 临时文件夹（测试完自动删掉）
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
// Spring：@Autowired 让 Spring 把容器里的对象塞进这个字段
import org.springframework.beans.factory.annotation.Autowired;
// Spring Boot 测试：@SpringBootTest 启动完整的 Spring 容器
import org.springframework.boot.test.context.SpringBootTest;
// Spring Boot 测试：抓住测试期间打印到控制台的所有输出（检查日志里有没有令牌）
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
// Spring Boot 测试：@AutoConfigureMockMvc 准备好 MockMvc（Spring Boot 4 里它挪到了 webmvc.test 包）
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
// Spring 测试：在容器启动前动态设置配置项
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
// Spring 测试：MockMvc = 不开真端口、直接在内存里模拟 HTTP 请求的工具
import org.springframework.test.web.servlet.MockMvc;

// @SpringBootTest：像真正启动一样，建好整个 Spring 容器（所有 Controller、过滤器、配置都在）
@SpringBootTest
// 准备好 MockMvc，请求会走完整的安全过滤器链
@AutoConfigureMockMvc
// 打开「抓输出」功能，测试方法可以拿到 CapturedOutput 参数
@ExtendWith(OutputCaptureExtension.class)
// 测试类不用 public（JUnit 5 允许），只在本包里用
class DemoTokenAuthenticationTest {

    // 测试专用的假令牌，只存在于测试里，和你 local 文件夹里的真令牌无关。长度都超过 32
    static final String HR_TOKEN = "test-hr-token-0123456789abcdef0123456789";
    static final String MANAGER_TOKEN = "test-manager-token-0123456789abcdef012345";
    // 格式对、但文件里没有的令牌
    static final String UNKNOWN_TOKEN = "test-unknown-token-0123456789abcdef01234";

    // @TempDir：JUnit 在测试开始前建一个临时文件夹，把路径放进这个字段；测试结束自动删掉。
    // 必须是 static：下面的 @DynamicPropertySource 是 static 方法，只能用 static 字段
    @TempDir
    static Path tempDir;

    // 容器启动前，Spring 先调用这个方法：我们在临时文件夹里写一个令牌文件，
    // 再把 rda.demo-tokens-file 设成它的路径。这样测试不需要真的环境变量，也不碰你的 local 文件夹
    @DynamicPropertySource
    static void demoTokensFile(DynamicPropertyRegistry registry) throws Exception {
        // resolve：在临时文件夹下拼出文件路径
        Path file = tempDir.resolve("demo-tokens.json");
        // """ … """ 是「文本块」：多行字符串原样写，里面的双引号不用加反斜杠。
        // formatted(…) 把 %s 依次换成后面的参数
        String json = """
                {
                  "tokens": [
                    {"token": "%s", "tenant_id": "tenant-1", "user_id": "user-a",
                     "role": "RECRUITER", "job_ids": ["job-1"]},
                    {"token": "%s", "tenant_id": "tenant-1", "user_id": "manager-1",
                     "role": "HIRING_MANAGER", "job_ids": ["job-1"]}
                  ]
                }
                """.formatted(HR_TOKEN, MANAGER_TOKEN);
        // 把字符串写进文件（默认 UTF-8）
        Files.writeString(file, json);
        // 设置配置项。第二个参数是无参 lambda：Spring 需要值的时候才调用它
        registry.add("rda.demo-tokens-file", () -> file.toString());
    }

    // @Autowired：Spring 把容器里的 MockMvc 对象塞进这个字段（测试类里常用字段注入）
    @Autowired
    MockMvc mockMvc;

    // 1. 健康检查不需要令牌
    @Test
    void healthNeedsNoToken() throws Exception {
        // perform 发请求；andExpect 一条条检查结果，有一条不对测试就失败
        mockMvc.perform(get("/health"))
                // 状态码是 200
                .andExpect(status().isOk())
                // JSON 里 status 字段是 "ok"。$ 表示整个 JSON，$.status 表示它的 status 字段
                .andExpect(jsonPath("$.status").value("ok"));
    }

    // 2. 没带令牌 → 401，带 WWW-Authenticate，响应体是约定的 JSON
    @Test
    void missingTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().json("{\"detail\":\"Not authenticated\"}"));
    }

    // 3. 带了错误的令牌 → 和没带完全一样的 401
    @Test
    void unknownTokenReturns401() throws Exception {
        // header(名字, 值)：给模拟请求加请求头
        mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + UNKNOWN_TOKEN))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().json("{\"detail\":\"Not authenticated\"}"));
    }

    // 4. 令牌对，但不是 Bearer 格式（比如 Basic）→ 也是 401
    @Test
    void nonBearerSchemeReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/me").header("Authorization", "Basic " + HR_TOKEN))
                .andExpect(status().isUnauthorized());
    }

    // 5. HR 员工甲的令牌 → 返回 HR 员工甲
    @Test
    void hrTokenReturnsHrUser() throws Exception {
        mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + HR_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenant_id").value("tenant-1"))
                .andExpect(jsonPath("$.user_id").value("user-a"))
                .andExpect(jsonPath("$.role").value("RECRUITER"))
                // $.job_ids[0]：job_ids 数组的第 1 个元素（下标从 0 开始）
                .andExpect(jsonPath("$.job_ids[0]").value("job-1"));
    }

    // 6. 用人经理的令牌 → 返回用人经理（证明不是「谁来都返回员工甲」）
    @Test
    void managerTokenReturnsManager() throws Exception {
        mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + MANAGER_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user_id").value("manager-1"))
                .andExpect(jsonPath("$.role").value("HIRING_MANAGER"));
    }

    // 7. RDA-007：在网址和请求头里伪造别家公司、别的用户，返回的仍是 HR 员工甲
    @Test
    void forgedTenantAndUserAreIgnored() throws Exception {
        mockMvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + HR_TOKEN)
                        // param：加到网址后面，等于 /api/v1/me?tenant_id=tenant-2&user_id=user-x
                        .param("tenant_id", "tenant-2")
                        .param("user_id", "user-x")
                        // 再在请求头里伪造一次
                        .header("X-Tenant-Id", "tenant-2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tenant_id").value("tenant-1"))
                .andExpect(jsonPath("$.user_id").value("user-a"));
    }

    // 8. 日志里看不到令牌。参数 output 由 OutputCaptureExtension 递进来，装着到目前为止打印过的全部输出
    @Test
    void tokensNeverAppearInLogs(CapturedOutput output) throws Exception {
        // 先记下「到现在为止」一共输出了多少个字符。
        // 为什么：别的测试失败时，MockMvc 会把那次请求的请求头（含测试令牌）打印出来，
        // 不跳过这部分，这条测试会被别人的失败连带变红，误以为是程序在日志里写了令牌
        int start = output.length();
        // 用正确和错误的令牌各请求一次
        mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + HR_TOKEN));
        mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + UNKNOWN_TOKEN));
        // 只取这两次请求期间新打印的部分。substring(start)：从第 start 个字符截到末尾
        String printedDuringThisTest = output.toString().substring(start);
        // 这部分里不能出现任何一个令牌。doesNotContain 可以一次查好几个
        assertThat(printedDuringThisTest).doesNotContain(HR_TOKEN, MANAGER_TOKEN, UNKNOWN_TOKEN);
    }
}