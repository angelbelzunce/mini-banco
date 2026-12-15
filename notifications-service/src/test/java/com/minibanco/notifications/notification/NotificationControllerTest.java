package com.minibanco.notifications.notification;

import com.minibanco.notifications.security.JwtValidator;
import com.minibanco.notifications.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@WebMvcTest(NotificationController.class)
@Import(SecurityConfig.class)
@WithMockUser
public class NotificationControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    NotificationService notificationService;

    @MockitoBean
    JwtValidator jwtValidator;

    @Test
    void findAll_returnsNotifications() throws Exception {
        when(notificationService.findAll("user")).thenReturn(List.of(new NotificationResponse(1L, 1L, "Transfer completed", LocalDateTime.now())));

        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].transferId").value(1))
                .andExpect(jsonPath("$[0].message").value("Transfer completed"));
    }
}
