package com.wallet.demo.trip;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ApiAuthenticationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void sharedTripEndpointsRequireLoginAndAreAvailableToEverySignedInUser() throws Exception {
        mockMvc.perform(get("/api/trips"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        registerAndGetCookie("first@example.com");
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "first@example.com",
                                "password", "strong-trip-password"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("first@example.com"))
                .andReturn();
        String firstCookie = loginResult.getResponse().getHeader("Set-Cookie");
        MvcResult tripResult = mockMvc.perform(post("/api/trips")
                        .cookie(new jakarta.servlet.http.Cookie("kerala_auth", cookieValue(firstCookie)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Friends in Kerala",
                                "originCity", "Bengaluru",
                                "startDate", "2026-12-20",
                                "days", 5,
                                "participants", new String[]{"Asha", "Rahul"}))))
                .andExpect(status().isCreated())
                .andReturn();
        long tripId = objectMapper.readTree(tripResult.getResponse().getContentAsString()).get("id").asLong();

        String secondCookie = registerAndGetCookie("second@example.com");
        mockMvc.perform(get("/api/auth/me")
                        .cookie(new jakarta.servlet.http.Cookie("kerala_auth", cookieValue(secondCookie))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("second@example.com"));
        mockMvc.perform(get("/api/trips")
                        .cookie(new jakarta.servlet.http.Cookie("kerala_auth", cookieValue(secondCookie))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Friends in Kerala"));
        mockMvc.perform(post("/api/trips/" + tripId + "/expenses")
                        .cookie(new jakarta.servlet.http.Cookie("kerala_auth", cookieValue(secondCookie)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "category", "FOOD",
                                "description", "Shared lunch",
                                "paidBy", "Asha",
                                "amount", 1200))))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
    }

    private String registerAndGetCookie(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Trip Friend",
                                "email", email,
                                "password", "strong-trip-password"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andReturn();
        return result.getResponse().getHeader("Set-Cookie");
    }

    private static String cookieValue(String setCookieHeader) {
        return setCookieHeader.substring("kerala_auth=".length(), setCookieHeader.indexOf(';'));
    }
}
