package com.minibanco.accounts.security;

import com.minibanco.accounts.account.AccountController;
import com.minibanco.accounts.account.AccountService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountController.class)
@Import(SecurityConfig.class)
public class SecurityConfigTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    AccountService accountService;

    @MockitoBean
    JwtValidator jwtValidator;

    @Test
    void  request_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/accounts/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void request_withInvalidToken_returns401() throws Exception{

        when(jwtValidator.getUsername("XXX"))
                .thenThrow(new JwtException("Invalid token"));

        mockMvc.perform(get("/api/accounts/1")
                .header("Authorization", "Bearer XXX"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void request_withValidToken_returns200() throws Exception{

        when(jwtValidator.getUsername("XXX"))
                .thenReturn("Ana");

        mockMvc.perform(get("/api/accounts/1")
                        .header("Authorization", "Bearer XXX"))
                .andExpect(status().isOk());
    }
}
