package com.minibanco.notifications.notification;

import com.minibanco.notifications.security.JwtValidator;
import com.minibanco.notifications.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
        when(notificationService.findAll()).thenReturn(List.of(new NotificationResponse(1L, 1L, "Transfer completed", LocalDateTime.now())));

        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].transferId").value(1))
                .andExpect(jsonPath("$[0].message").value("Transfer completed"));
    }

    @Test
    void create_returns201() throws Exception {
        when(notificationService.save(any(), any())).thenReturn(new NotificationResponse(1L, 1L, "Transfer completed", LocalDateTime.now()));

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"transferId\":1,\"message\":\"Transfer completed\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.transferId").value(1));
    }

    @Test
    void create_whenTransferIdIsMissing_returns400() throws Exception {
        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Transfer completed\"}"))
                .andExpect(status().isBadRequest());
    }
}
