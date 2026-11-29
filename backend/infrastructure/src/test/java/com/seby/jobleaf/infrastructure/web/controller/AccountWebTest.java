package com.seby.jobleaf.infrastructure.web.controller;

import com.seby.jobleaf.domain.port.in.user.DeleteMyAccountUseCase;
import com.seby.jobleaf.infrastructure.web.security.AccessTokenCookies;
import com.seby.jobleaf.infrastructure.web.security.JobLeafEmailPwdAuthenticationProvider;
import com.seby.jobleaf.infrastructure.web.security.JobLeafSecurityConfig;
import com.seby.jobleaf.infrastructure.web.security.PathsConfig;
import com.seby.jobleaf.infrastructure.web.security.ProblemDetailSecurityHandler;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Deleting the own account through the real security chain.
 */
@WebMvcTest(AccountController.class)
@Import({JobLeafSecurityConfig.class, PathsConfig.class, ProblemDetailSecurityHandler.class, AccessTokenCookies.class})
class AccountWebTest {

    private static final String API = "application/vnd.jobleaf+json;v=1.0";
    private static final UUID USER_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SecretKey jwtSigningKey;

    @MockitoBean
    private JobLeafEmailPwdAuthenticationProvider authenticationProvider;

    @MockitoBean
    private DeleteMyAccountUseCase deleteMyAccountUseCase;

    private String bearer(String role) {
        return "Bearer " + Jwts.builder().issuer("jobleaf").subject(USER_ID.toString())
                .claim("email", "jane@example.com").claim("roles", role)
                .expiration(Date.from(Instant.now().plusSeconds(600))).signWith(jwtSigningKey).compact();
    }

    private RequestPostProcessor as(String role) {
        return request -> {
            request.addHeader("Authorization", bearer(role));
            request.setCookies(new Cookie("XSRF-TOKEN", "test-csrf-token"));
            request.addHeader("X-XSRF-TOKEN", "test-csrf-token");
            return request;
        };
    }

    @Test
    @DisplayName("Should delete the logged-in job seeker and clear the access token cookie")
    void delete_200() throws Exception {
        mockMvc.perform(delete("/jobleaf/account/jobseeker").accept(API).with(as("ROLE_JOB_SEEKER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(AccountController.DELETED_MESSAGE))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
        verify(deleteMyAccountUseCase).deleteMyAccount(USER_ID);
    }

    @Test
    @DisplayName("Should only let job seekers in, and never without the CSRF token")
    void rejected() throws Exception {
        // Not logged in (with a valid CSRF token, otherwise the CSRF check answers 403 first)
        mockMvc.perform(delete("/jobleaf/account/jobseeker").accept(API)
                        .cookie(new Cookie("XSRF-TOKEN", "test-csrf-token")).header("X-XSRF-TOKEN", "test-csrf-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/jobleaf/account/jobseeker").accept(API).with(as("ROLE_EMPLOYER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/jobleaf/account/jobseeker").accept(API)
                        .header("Authorization", bearer("ROLE_JOB_SEEKER")))
                .andExpect(status().isForbidden());
        verify(deleteMyAccountUseCase, never()).deleteMyAccount(any());
    }
}
