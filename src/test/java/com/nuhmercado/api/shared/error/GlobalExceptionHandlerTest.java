package com.nuhmercado.api.shared.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nuhmercado.api.shared.security.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(GlobalExceptionHandlerTest.DummyErrorController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, GlobalExceptionHandlerTest.DummyErrorController.class})
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @Test
    void shouldFormatNotFoundError() throws Exception {
        mockMvc.perform(get("/__test__/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Recurso não encontrado"))
                .andExpect(jsonPath("$.path").value("/__test__/not-found"))
                .andExpect(jsonPath("$.fieldErrors").isArray());
    }

    @Test
    void shouldFormatConflictError() throws Exception {
        mockMvc.perform(get("/__test__/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Registro já existe"))
                .andExpect(jsonPath("$.path").value("/__test__/conflict"));
    }

    @Test
    void shouldFormatValidationError() throws Exception {
        mockMvc.perform(post("/__test__/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("Nome é obrigatório"));
    }

    @RestController
    @RequestMapping("/__test__")
    static class DummyErrorController {

        @GetMapping("/not-found")
        public void notFound() {
            throw new ResourceNotFoundException("Recurso não encontrado");
        }

        @GetMapping("/conflict")
        public void conflict() {
            throw new ConflictException("Registro já existe");
        }

        @PostMapping("/validate")
        public void validate(@Valid @RequestBody DummyRequest request) {
        }

        record DummyRequest(@NotBlank(message = "Nome é obrigatório") String name) {
        }
    }
}
