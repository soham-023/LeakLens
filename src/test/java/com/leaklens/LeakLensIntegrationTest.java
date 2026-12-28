package com.leaklens;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leaklens.persistence.FingerprintRepository;
import com.leaklens.service.LeakLensService;
import com.leaklens.web.Dtos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LeakLensIntegrationTest {

    @Autowired
    LeakLensService service;
    @Autowired
    FingerprintRepository repository;
    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper mapper;

    private JsonNode variants() throws Exception {
        return mapper.readTree(getClass().getResourceAsStream("/synthetic/leak-variants.json"));
    }

    @Test
    void forwardedLeakOfSeveralQuestionsRaisesCriticalAlertWithoutEchoingText() throws Exception {
        List<String> parts = new ArrayList<>();
        for (JsonNode v : variants().get("variants")) {
            parts.add(v.get("text").asText());
        }
        String message = "URGENT kal ka paper\n\n" + String.join("\n\n", parts);
        String body = mapper.writeValueAsString(new Dtos.ScanRequest(message, "synthetic-telegram-test"));
        String json = mvc.perform(post("/api/scan").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Dtos.ScanResponse res = mapper.readValue(json, Dtos.ScanResponse.class);
        assertThat(res.tookMs()).isNotNegative();

        assertThat(res.matches()).extracting(Dtos.QuestionMatch::questionLabel)
                .contains("Q1", "Q2", "Q3", "Q4", "Q5", "Q6", "Q7", "Q8");
        assertThat(res.papers()).anySatisfy(p -> {
            assertThat(p.severity()).isEqualTo("CRITICAL");
            assertThat(p.alertRaised()).isTrue();
        });
        assertThat(json).doesNotContain("convex").doesNotContain("dihybrid").doesNotContain("methane");
        assertThat(service.alerts(10)).isNotEmpty();
        assertThat(service.alerts(10, "critical")).isNotEmpty()
                .allSatisfy(a -> assertThat(a.severity()).isEqualTo("CRITICAL"));
    }

    @Test
    void negativesDoNotAlert() throws Exception {
        for (JsonNode n : variants().get("negatives")) {
            Dtos.ScanResponse res = service.scan(new Dtos.ScanRequest(n.asText(), "neg"));
            assertThat(res.matches()).isEmpty();
        }
    }

    @Test
    void registeringStoresFingerprintsOnlyAndIsScannable() {
        String q1 = "Which noble gas glows orange red in discharge tubes used for advertising signs? (a) argon (b) xenon (c) neon (d) krypton";
        String q2 = "A pendulum of length 2.45 m swings on the moon. What is its period if g there is 1.62 m/s2? (a) 3.9 s (b) 7.7 s (c) 12.2 s (d) 1.5 s";
        Dtos.RegisterPaperResponse r = service.register(new Dtos.RegisterPaperRequest("state-board-demo", "SYNTHETIC test paper", List.of(q1, q2), 2));
        assertThat(r.paperId()).isNotBlank();
        assertThat(r.examBody()).isEqualTo("STATE-BOARD-DEMO");

        String stored = String.join(" ", repository.dumpAllStoredText()).toLowerCase();
        for (String w : new String[]{"noble", "pendulum", "advertising", "krypton", "moon"}) {
            assertThat(stored).doesNotContain(w);
        }

        Dtos.ScanResponse res = service.scan(new Dtos.ScanRequest(q2.replace("o", "0"), "ocr"));
        assertThat(res.matches()).anySatisfy(m -> {
            assertThat(m.paperId()).isEqualTo(r.paperId());
            assertThat(m.questionLabel()).isEqualTo("Q2");
        });
        assertThat(service.stats().papers()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void healthAndLivenessProbesAreUp() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/info")).andExpect(status().isOk()).andExpect(jsonPath("$.app.name").value("LeakLens"));
    }

    @Test
    void alertPagesDoNotOverlap() throws Exception {
        List<String> parts = new ArrayList<>();
        for (JsonNode v : variants().get("variants")) {
            parts.add(v.get("text").asText());
        }
        String message = String.join("\n\n", parts);
        service.scan(new Dtos.ScanRequest(message, "paging-1"));
        service.scan(new Dtos.ScanRequest(message, "paging-2"));

        List<Dtos.AlertView> first = service.alerts(1, 0, null);
        List<Dtos.AlertView> second = service.alerts(1, 1, null);
        assertThat(first).hasSize(1);
        assertThat(second).hasSize(1);
        assertThat(first.get(0).id()).isGreaterThan(second.get(0).id());
        mvc.perform(get("/api/alerts").param("limit", "1").param("offset", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(second.get(0).id()));
    }
}
