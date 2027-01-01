package com.pahadika.api.common.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ValidationProbeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returnsConsistentFieldErrorsForInvalidRequest() throws Exception {
        mockMvc.perform(post("/validation-probe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/validation-probe"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"));
    }

    @Test
    void returnsConsistentForbiddenResponseForPermissionDenial() throws Exception {
        mockMvc.perform(get("/denied-probe"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.path").value("/denied-probe"));
    }

    @Test
    void returnsPayloadTooLargeForMultipartLimitFailures() throws Exception {
        mockMvc.perform(post("/too-large-probe"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("UPLOAD_TOO_LARGE"))
                .andExpect(jsonPath("$.status").value(413))
                .andExpect(jsonPath("$.path").value("/too-large-probe"));
    }

    @RestController
    public static class ValidationProbeController {

        @PostMapping("/validation-probe")
        Map<String, Boolean> validate(@Valid @RequestBody ValidationProbe request) {
            return Map.of("accepted", request.name() != null);
        }

        @org.springframework.web.bind.annotation.GetMapping("/denied-probe")
        Map<String, Boolean> denied() {
            throw new org.springframework.security.access.AccessDeniedException("denied");
        }

        @PostMapping("/too-large-probe")
        Map<String, Boolean> tooLarge() {
            throw new org.springframework.web.multipart.MaxUploadSizeExceededException(1024L);
        }
    }

    private record ValidationProbe(@NotBlank(message = "Name is required.") String name) {
    }
}

