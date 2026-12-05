package com.leaklens.web;

import com.leaklens.service.LeakLensService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaperController.class)
class PaperControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LeakLensService service;

    @Test
    void registerReturns201WithPaperId() throws Exception {
        when(service.register(any())).thenReturn(new Dtos.RegisterPaperResponse("p-1", "NEET-DEMO", 2, 2, "keyed fingerprints only"));
        mvc.perform(post("/api/papers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examBody\":\"neet-demo\",\"title\":\"t\",\"questions\":[\"q one 1\",\"q two 2\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paperId").value("p-1"))
                .andExpect(jsonPath("$.questions").doesNotExist());
    }

    @Test
    void registerValidatesInput() throws Exception {
        mvc.perform(post("/api/papers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examBody\":\"\",\"title\":\"t\",\"questions\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"));
        verify(service, never()).register(any());
    }
}
