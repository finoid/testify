package io.github.finoid.testify.spring.autoconfigure;

import io.github.finoid.testify.spring.http.HttpAsserter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

// Must run after the auto-configurations providing the beans, otherwise @ConditionalOnBean evaluates before they exist
@AutoConfiguration(afterName = {
    "org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration",
    "org.springframework.boot.webmvc.test.autoconfigure.MockMvcAutoConfiguration"
})
public class TestifyAutoConfiguration {
    @Bean
    @ConditionalOnBean({ObjectMapper.class, MockMvc.class})
    @ConditionalOnMissingBean(HttpAsserter.class)
    public HttpAsserter httpAsserter(final ObjectMapper objectMapper, final MockMvc mockMvc) {
        return HttpAsserter.ofMockMvcAndObjectMapper(mockMvc, objectMapper);
    }
}
