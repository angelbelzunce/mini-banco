package com.minibanco.accounts.account;

import com.minibanco.accounts.TestcontainersConfiguration;
import com.minibanco.accounts.event.TransferEventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
public class AccountIntegrationTest {

    @MockitoBean
    TransferEventPublisher transferEventPublisher;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    AccountService accountService;

    @Autowired
    MockMvc mockMvc;

    @BeforeEach
    void cleanDatabase(){
        accountRepository.deleteAll();
    }

    @Test
    void findAll_returnsOnlyOwnAccounts(){
        accountRepository.save(new Account("Ana", new BigDecimal("100.00"), "ana"));
        accountRepository.save(new Account("Ana", new BigDecimal("100.00"), "ana"));
        accountRepository.save(new Account("Luis", new BigDecimal("50.00"), "luis"));

        Page<AccountResponse> result = accountService.findAll(PageRequest.of(0, 10), "ana");

        assertEquals(2, result.getTotalElements());
    }

    @Test
    @WithMockUser
    void findAll_whenSortPropertyDoesNotExist_returns400() throws Exception {

        mockMvc.perform(get("/api/accounts").param("sort", "foo"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid sort parameter"));
    }

    @Test
    @WithMockUser
    void findAll_whenSortExpressionIsInvalid_returns400() throws Exception {

        mockMvc.perform(get("/api/accounts").param("sort", "holder;drop"))
                .andExpect(status().isBadRequest());
    }
}
