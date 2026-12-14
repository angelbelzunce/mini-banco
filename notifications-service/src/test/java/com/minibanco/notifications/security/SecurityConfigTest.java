package com.minibanco.notifications.security;


import com.minibanco.notifications.notification.NotificationController;
import com.minibanco.notifications.notification.NotificationService;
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

@WebMvcTest(NotificationController.class)
@Import(SecurityConfig.class)
public class SecurityConfigTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    NotificationService notificationService;

    @MockitoBean
    JwtValidator jwtValidator;

    @Test
    void  request_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void request_withInvalidToken_returns401() throws Exception{

        when(jwtValidator.getUsername("XXX"))
                .thenThrow(new JwtException("Invalid token"));

        mockMvc.perform(get("/api/notifications")
                .header("Authorization", "Bearer XXX"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void request_withValidToken_returns200() throws Exception{

        when(jwtValidator.getUsername("XXX"))
                .thenReturn("Ana");

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer XXX"))
                .andExpect(status().isOk());
    }
}
