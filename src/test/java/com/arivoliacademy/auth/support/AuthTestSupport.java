package com.arivoliacademy.auth.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class AuthTestSupport {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;

    public AuthTestSupport(MockMvc mockMvc, ObjectMapper objectMapper) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
    }

    public JsonNode signup(String username, String email) throws Exception {
        return signup(username, email, "Password123!", username);
    }

    public JsonNode signup(String username, String email, String password, String displayName) throws Exception {
        String body = """
                {
                  "username": "%s",
                  "email": "%s",
                  "password": "%s",
                  "displayName": "%s"
                }
                """.formatted(username, email, password, displayName);

        MvcResult result = mockMvc.perform(post("/v1/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    public JsonNode signin(String usernameOrEmail, String password) throws Exception {
        String body = """
                {
                  "usernameOrEmail": "%s",
                  "password": "%s"
                }
                """.formatted(usernameOrEmail, password);

        MvcResult result = mockMvc.perform(post("/v1/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    public JsonNode setupSuperAdmin(String username, String email) throws Exception {
        String body = """
                {
                  "username": "%s",
                  "email": "%s",
                  "password": "Password123!",
                  "displayName": "%s"
                }
                """.formatted(username, email, username);

        MvcResult result = mockMvc.perform(post("/v1/setup-superadmin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }

    public JsonNode setupRequired() throws Exception {
        MvcResult result = mockMvc.perform(get("/v1/setup-required"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }
}
