package com.leaklens.web;

import com.leaklens.service.LeakLensService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MonitorController.class)
class MonitorControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LeakLensService service;

    @Test
    void scanReturnsMatchesAndVerdicts() throws Exception {
        var match = new Dtos.QuestionMatch("p-1", "Q3", 0.98, 0.7, 0.9, 1.0, List.of("minhash_jaccard=0.70"));
        var verdict = new Dtos.PaperVerdict("p-1", "DEMO", "t", 1, 8, 2, "WATCH", false);
        when(service.scan(any())).thenReturn(new Dtos.ScanResponse("s-1", 1, "lsh", List.of(match), List.of(verdict), "1 question(s) matched.", 7, 0.5));
        mvc.perform(post("/api/scan").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"some forwarded text\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches[0].questionLabel").value("Q3"))
                .andExpect(jsonPath("$.matches[0].probability").value(0.98))
                .andExpect(jsonPath("$.papers[0].severity").value("WATCH"))
                .andExpect(jsonPath("$.tookMs").value(7));
    }

    @Test
    void scanRejectsBlankText() throws Exception {
        mvc.perform(post("/api/scan").contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void alertsAndStatsAreServed() throws Exception {
        when(service.alerts(50, 0, null)).thenReturn(List.of(new Dtos.AlertView(1, "p-1", "DEMO", "CRITICAL", 5, 8, 0.99, "tg", Instant.EPOCH)));
        when(service.stats()).thenReturn(new Dtos.StatsResponse(1, 8, 3, 1, Map.of("trainingData", "synthetic"), Map.of("bands", 32), "fingerprints only"));
        mvc.perform(get("/api/alerts")).andExpect(status().isOk()).andExpect(jsonPath("$[0].severity").value("CRITICAL"));
        mvc.perform(get("/api/stats")).andExpect(status().isOk())
                .andExpect(jsonPath("$.questions").value(8))
                .andExpect(jsonPath("$.model.trainingData").value("synthetic"));
    }

    @Test
    void alertsPassSeverityFilterThrough() throws Exception {
        when(service.alerts(10, 0, "high")).thenReturn(List.of());
        mvc.perform(get("/api/alerts").param("limit", "10").param("minSeverity", "high"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        when(service.alerts(50, 0, "bogus")).thenThrow(new IllegalArgumentException("unknown severity 'bogus'"));
        mvc.perform(get("/api/alerts").param("minSeverity", "bogus")).andExpect(status().isBadRequest());
    }

    @Test
    void malformedJsonIsA400ProblemDetail() throws Exception {
        mvc.perform(post("/api/scan").contentType(MediaType.APPLICATION_JSON).content("{\"text\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request body"));
    }

    @Test
    void nonNumericLimitNamesTheParameter() throws Exception {
        mvc.perform(get("/api/alerts").param("limit", "ten"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("limit: 'ten' is not a valid int"));
    }

    @Test
    void alertsPassOffsetThroughAndRejectNegativeOffset() throws Exception {
        when(service.alerts(20, 40, null)).thenReturn(List.of(new Dtos.AlertView(3, "p-1", "DEMO", "HIGH", 3, 8, 0.9, "tg", Instant.EPOCH)));
        mvc.perform(get("/api/alerts").param("limit", "20").param("offset", "40"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3));
        when(service.alerts(50, -1, null)).thenThrow(new IllegalArgumentException("offset must not be negative (got -1)"));
        mvc.perform(get("/api/alerts").param("offset", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("offset must not be negative (got -1)"));
    }

    @Test
    void scanRejectsThresholdOutsideOpenUnitInterval() throws Exception {
        for (String t : new String[]{"0", "1", "1.5", "-0.2"}) {
            mvc.perform(post("/api/scan").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"some text\",\"threshold\":" + t + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("threshold")));
        }
    }
}
