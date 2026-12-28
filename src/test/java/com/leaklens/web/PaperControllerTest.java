package com.leaklens.web;

import com.leaklens.service.LeakLensService;
import com.leaklens.service.PaperNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    @Test
    void listReturnsMetadataOnly() throws Exception {
        when(service.papers("neet-demo")).thenReturn(List.of(
                new Dtos.PaperSummary("p-1", "NEET-DEMO", "Mock paper", 8, 2, Instant.EPOCH)));
        mvc.perform(get("/api/papers").param("examBody", "neet-demo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].paperId").value("p-1"))
                .andExpect(jsonPath("$[0].questionCount").value(8))
                .andExpect(jsonPath("$[0].fingerprints").doesNotExist());
    }

    @Test
    void getReturnsPaperOr404() throws Exception {
        when(service.paper("p-1")).thenReturn(new Dtos.PaperSummary("p-1", "NEET-DEMO", "Mock paper", 8, 2, Instant.EPOCH));
        when(service.paper("missing")).thenThrow(new PaperNotFoundException("missing"));
        mvc.perform(get("/api/papers/p-1")).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Mock paper"));
        mvc.perform(get("/api/papers/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Paper not found"));
    }

    @Test
    void validationDetailNamesEachBadField() throws Exception {
        mvc.perform(post("/api/papers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examBody\":\"demo\",\"title\":\"\",\"questions\":[\"q 1\"],\"minMatches\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("minMatches")))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("title")));
        verify(service, never()).register(any());
    }

    @Test
    void blankQuestionInListIsRejected() throws Exception {
        mvc.perform(post("/api/papers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examBody\":\"demo\",\"title\":\"t\",\"questions\":[\"q 1\",\"  \"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("questions[1]")));
    }

    @Test
    void serviceRejectionBecomes400WithItsMessage() throws Exception {
        when(service.register(any())).thenThrow(
                new IllegalArgumentException("question 2 duplicates question 1 after normalisation; register each question once"));
        mvc.perform(post("/api/papers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"examBody\":\"demo\",\"title\":\"t\",\"questions\":[\"q 1\",\"Q 1\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid request"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("question 2 duplicates question 1")));
    }
}
